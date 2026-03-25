package com.example.demo.service;

import com.example.demo.dto.LocResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.Map;

@Service
@Slf4j
public class LocAnalysisService {

    private final GitHubArchiveService gitHubArchiveService;
    private final TokeiService tokeiService;

    public LocAnalysisService(GitHubArchiveService gitHubArchiveService,
                              TokeiService tokeiService) {
        this.gitHubArchiveService = gitHubArchiveService;
        this.tokeiService = tokeiService;
    }

    public LocResponse analyzePublicRepo(String owner, String repo, String ref) throws Exception {
        Path zipFile = null;
        Path extractedRoot = null;

        try {
            String resolvedSha = gitHubArchiveService.resolveCommitSha(owner, repo, ref);
            log.info("Resolved {}/{}@{} -> {}", owner, repo, ref, resolvedSha);

            // later: check cache here using owner/repo/resolvedSha

            zipFile = gitHubArchiveService.downloadArchiveZip(owner, repo, resolvedSha);
            extractedRoot = gitHubArchiveService.unzipArchive(zipFile);

            Map<String, Map<String, Integer>> totals = tokeiService.countLoc(extractedRoot);

            return new LocResponse(owner, repo, ref, resolvedSha, totals);

        } finally {
            if (zipFile != null) {
                try {
                    java.nio.file.Files.deleteIfExists(zipFile);
                } catch (Exception e) {
                    log.warn("Failed to delete zip {}", zipFile, e);
                }
            }

            if (extractedRoot != null) {
                // extractedRoot may be child of temp directory, so delete parent if needed
                Path rootToDelete = extractedRoot.getParent() != null &&
                        extractedRoot.getParent().getFileName().toString().startsWith("repo-unzipped-")
                        ? extractedRoot.getParent()
                        : extractedRoot;

                gitHubArchiveService.deleteRecursively(rootToDelete);
            }
        }
    }
}