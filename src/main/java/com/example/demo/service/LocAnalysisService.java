package com.example.demo.service;

import com.example.demo.dto.LanguageTotalsDto;
import com.example.demo.dto.LocResponse;
import com.example.demo.entity.LanguageStat;
import com.example.demo.entity.RepoAnalysis;
import com.example.demo.repository.RepoAnalysisRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@Slf4j
public class LocAnalysisService {

    private final GitHubArchiveService gitHubArchiveService;
    private final TokeiService tokeiService;
    private final RepoAnalysisRepository repoAnalysisRepository;

    public LocAnalysisService(GitHubArchiveService gitHubArchiveService,
                              TokeiService tokeiService,
                              RepoAnalysisRepository repoAnalysisRepository) {
        this.gitHubArchiveService = gitHubArchiveService;
        this.tokeiService = tokeiService;
        this.repoAnalysisRepository = repoAnalysisRepository;
    }

    public LocResponse analyzePublicRepo(String owner, String repo, String ref) throws Exception {
        String resolvedSha = gitHubArchiveService.resolveCommitSha(owner, repo, ref);

        var cached = repoAnalysisRepository.findByProviderAndOwnerAndRepoNameAndCommitSha(
                "github", owner, repo, resolvedSha
        );

        if (cached.isPresent()) {
            log.info("Cache hit for {}/{}@{}", owner, repo, resolvedSha);
            return toResponse(cached.get(), true);
        }

        log.info("Cache miss for {}/{}@{}", owner, repo, resolvedSha);

        Path zipFile = null;
        Path extractedRoot = null;

        try {
            zipFile = gitHubArchiveService.downloadArchiveZip(owner, repo, resolvedSha);
            extractedRoot = gitHubArchiveService.unzipArchive(zipFile);

            String rawJson = tokeiService.runRawJson(extractedRoot);
            Map<String, Map<String, Integer>> totals = tokeiService.parseLanguageTotals(rawJson);

            RepoAnalysis analysis = new RepoAnalysis();
            analysis.setProvider("github");
            analysis.setOwner(owner);
            analysis.setRepoName(repo);
            analysis.setRequestedRef(ref);
            analysis.setCommitSha(resolvedSha);
            analysis.setRawTokeiJson(rawJson);

            totals.forEach((language, stats) -> {
                LanguageStat stat = new LanguageStat();
                stat.setLanguageName(language);
                stat.setCode(stats.getOrDefault("code", 0));
                stat.setComments(stats.getOrDefault("comments", 0));
                stat.setBlanks(stats.getOrDefault("blanks", 0));
                analysis.addLanguageStat(stat);
            });

            RepoAnalysis saved = repoAnalysisRepository.save(analysis);
            return toResponse(saved, false);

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