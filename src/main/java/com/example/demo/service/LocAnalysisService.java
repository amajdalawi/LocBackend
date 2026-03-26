package com.example.demo.service;

import com.example.demo.dto.JobStatusResponse;
import com.example.demo.dto.JobSubmissionResponse;
import com.example.demo.dto.LanguageTotalsDto;
import com.example.demo.dto.LocResponse;
import com.example.demo.entity.JobStatus;
import com.example.demo.entity.LanguageStat;
import com.example.demo.entity.RepoAnalysis;
import com.example.demo.entity.ScanJob;
import com.example.demo.messaging.JobPublisher;
import com.example.demo.repository.RepoAnalysisRepository;
import com.example.demo.repository.ScanJobRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class LocAnalysisService {

    private final GitHubArchiveService gitHubArchiveService;
    private final TokeiService tokeiService;
    private final RepoAnalysisRepository repoAnalysisRepository;
    private final ScanJobRepository scanJobRepository;
    private final JobPublisher jobPublisher;

    public LocAnalysisService(GitHubArchiveService gitHubArchiveService,
                              TokeiService tokeiService,
                              RepoAnalysisRepository repoAnalysisRepository,
                              ScanJobRepository scanJobRepository,
                              JobPublisher jobPublisher) {
        this.gitHubArchiveService = gitHubArchiveService;
        this.tokeiService = tokeiService;
        this.repoAnalysisRepository = repoAnalysisRepository;
        this.scanJobRepository = scanJobRepository;
        this.jobPublisher = jobPublisher;
    }

    public JobSubmissionResponse submitJob(String owner, String repo, String ref) throws Exception {
        String effectiveRef = ref;

        if (effectiveRef == null || effectiveRef.isBlank()) {
            effectiveRef = gitHubArchiveService.getDefaultBranch(owner, repo);
            log.info("No ref provided, using default branch {}", effectiveRef);
        }

        String resolvedSha = gitHubArchiveService.resolveCommitSha(owner, repo, effectiveRef);

        var cached = repoAnalysisRepository.findByProviderAndOwnerAndRepoNameAndCommitSha(
                "github", owner, repo, resolvedSha
        );

        if (cached.isPresent()) {
            log.info("Cache hit for {}/{}@{}", owner, repo, resolvedSha);
            return new JobSubmissionResponse(
                    "done",
                    true,
                    null,
                    resolvedSha,
                    toResponse(cached.get(), true)
            );
        }

        var existingJob = scanJobRepository.findByCommitShaAndStatusIn(
                resolvedSha,
                List.of(JobStatus.QUEUED, JobStatus.RUNNING)
        );

        if (existingJob.isPresent()) {
            log.info("Existing job found for SHA {} -> jobId={}", resolvedSha, existingJob.get().getId());
            return new JobSubmissionResponse(
                    existingJob.get().getStatus().name().toLowerCase(),
                    false,
                    existingJob.get().getId(),
                    resolvedSha,
                    null
            );
        }

        ScanJob job = new ScanJob();
        job.setProvider("github");
        job.setOwner(owner);
        job.setRepoName(repo);
        job.setRequestedRef(effectiveRef);
        job.setCommitSha(resolvedSha);
        job.setStatus(JobStatus.QUEUED);

        ScanJob savedJob = scanJobRepository.save(job);

        jobPublisher.publish(savedJob.getId());

        log.info("Queued job {} for {}/{}@{}", savedJob.getId(), owner, repo, resolvedSha);

        return new JobSubmissionResponse(
                "queued",
                false,
                savedJob.getId(),
                resolvedSha,
                null
        );
    }

    public JobStatusResponse getJobStatus(Long jobId) {
        ScanJob job = scanJobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        return new JobStatusResponse(
                job.getId(),
                job.getStatus().name(),
                job.getErrorMessage()
        );
    }

    public LocResponse getJobResult(Long jobId) {
        ScanJob job = scanJobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        if (job.getStatus() != JobStatus.DONE) {
            throw new IllegalStateException("Job is not done yet: " + job.getStatus());
        }

        RepoAnalysis analysis = repoAnalysisRepository
                .findByProviderAndOwnerAndRepoNameAndCommitSha(
                        job.getProvider(),
                        job.getOwner(),
                        job.getRepoName(),
                        job.getCommitSha()
                )
                .orElseThrow(() -> new IllegalStateException("No analysis found for completed job " + jobId));

        return toResponse(analysis, true);
    }

    public void processJob(ScanJob job) throws Exception {
        var existing = repoAnalysisRepository.findByProviderAndOwnerAndRepoNameAndCommitSha(
                job.getProvider(),
                job.getOwner(),
                job.getRepoName(),
                job.getCommitSha()
        );

        if (existing.isPresent()) {
            log.info("Analysis already exists for job {}, skipping heavy work", job.getId());
            return;
        }

        Path zipFile = null;
        Path extractedRoot = null;

        try {
            zipFile = gitHubArchiveService.downloadArchiveZip(
                    job.getOwner(),
                    job.getRepoName(),
                    job.getCommitSha()
            );

            extractedRoot = gitHubArchiveService.unzipArchive(zipFile);

            String rawJson = tokeiService.runRawJson(extractedRoot);
            Map<String, Map<String, Integer>> totals = tokeiService.parseLanguageTotals(rawJson);

            RepoAnalysis analysis = new RepoAnalysis();
            analysis.setProvider(job.getProvider());
            analysis.setOwner(job.getOwner());
            analysis.setRepoName(job.getRepoName());
            analysis.setRequestedRef(job.getRequestedRef());
            analysis.setCommitSha(job.getCommitSha());
            analysis.setRawTokeiJson(rawJson);

            totals.forEach((language, stats) -> {
                LanguageStat stat = new LanguageStat();
                stat.setLanguageName(language);
                stat.setCode(stats.getOrDefault("code", 0));
                stat.setComments(stats.getOrDefault("comments", 0));
                stat.setBlanks(stats.getOrDefault("blanks", 0));
                analysis.addLanguageStat(stat);
            });

            repoAnalysisRepository.save(analysis);
            log.info("Saved analysis for job {}", job.getId());

        } finally {
            if (zipFile != null) {
                Files.deleteIfExists(zipFile);
            }

            if (extractedRoot != null) {
                Path rootToDelete = extractedRoot.getParent() != null &&
                        extractedRoot.getParent().getFileName().toString().startsWith("repo-unzipped-")
                        ? extractedRoot.getParent()
                        : extractedRoot;

                gitHubArchiveService.deleteRecursively(rootToDelete);
            }
        }
    }

    private LocResponse toResponse(RepoAnalysis analysis, boolean cached) {
        Map<String, LanguageTotalsDto> totals = new LinkedHashMap<>();

        analysis.getLanguageStats().forEach(stat -> totals.put(
                stat.getLanguageName(),
                new LanguageTotalsDto(stat.getCode(), stat.getComments(), stat.getBlanks())
        ));

        return new LocResponse(
                analysis.getOwner(),
                analysis.getRepoName(),
                analysis.getRequestedRef(),
                analysis.getCommitSha(),
                cached,
                totals
        );
    }
}