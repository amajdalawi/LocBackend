package com.example.demo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.Comparator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
@Slf4j
public class GitHubArchiveService {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public GitHubArchiveService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public String getDefaultBranch(String owner, String repo) throws IOException, InterruptedException {
        String url = "https://api.github.com/repos/" + owner + "/" + repo;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "loc-counter-app")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IllegalStateException(
                    "Failed to fetch repository metadata. HTTP " +
                            response.statusCode() + ": " + response.body()
            );
        }

        JsonNode root = objectMapper.readTree(response.body());
        String defaultBranch = root.path("default_branch").asText();

        if (defaultBranch == null || defaultBranch.isBlank()) {
            throw new IllegalStateException("GitHub API returned no default_branch");
        }

        return defaultBranch;
    }

    public String resolveCommitSha(String owner, String repo, String ref) throws IOException, InterruptedException {
        String encodedRef = URLEncoder.encode(ref, StandardCharsets.UTF_8);
        String url = "https://api.github.com/repos/" + owner + "/" + repo + "/commits/" + encodedRef;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "loc-counter-app")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IllegalStateException("Failed to resolve ref. HTTP " + response.statusCode() + ": " + response.body());
        }

        JsonNode root = objectMapper.readTree(response.body());
        String sha = root.path("sha").asText();

        if (sha == null || sha.isBlank()) {
            throw new IllegalStateException("GitHub API returned no SHA for ref: " + ref);
        }

        return sha;
    }

    public Path downloadArchiveZip(String owner, String repo, String commitSha) throws IOException, InterruptedException {
        String archiveUrl = "https://github.com/" + owner + "/" + repo + "/archive/" + commitSha + ".zip";

        Path zipFile = Files.createTempFile("repo-archive-", ".zip");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(archiveUrl))
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", "loc-counter-app")
                .GET()
                .build();

        HttpResponse<Path> response = httpClient.send(request, HttpResponse.BodyHandlers.ofFile(zipFile));

        if (response.statusCode() != 200) {
            Files.deleteIfExists(zipFile);
            throw new IllegalStateException("Failed to download archive. HTTP " + response.statusCode());
        }

        return zipFile;
    }

    public Path unzipArchive(Path zipFile) throws IOException {
        Path destinationDir = Files.createTempDirectory("repo-unzipped-");

        try (InputStream fileInput = Files.newInputStream(zipFile);
             BufferedInputStream bufferedInput = new BufferedInputStream(fileInput);
             ZipInputStream zipInputStream = new ZipInputStream(bufferedInput)) {

            ZipEntry entry;

            while ((entry = zipInputStream.getNextEntry()) != null) {
                Path targetPath = destinationDir.resolve(entry.getName()).normalize();

                // zip-slip protection
                if (!targetPath.startsWith(destinationDir)) {
                    throw new IOException("Bad zip entry: " + entry.getName());
                }

                if (entry.isDirectory()) {
                    Files.createDirectories(targetPath);
                } else {
                    Files.createDirectories(targetPath.getParent());
                    Files.copy(zipInputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
                }

                zipInputStream.closeEntry();
            }
        }

        Path repoRoot = findSingleTopLevelDirectory(destinationDir);
        return repoRoot != null ? repoRoot : destinationDir;
    }

    private Path findSingleTopLevelDirectory(Path dir) throws IOException {
        try (var stream = Files.list(dir)) {
            var children = stream.toList();

            if (children.size() == 1 && Files.isDirectory(children.get(0))) {
                return children.get(0);
            }

            return null;
        }
    }

    public void deleteRecursively(Path path) {
        if (path == null || Files.notExists(path)) {
            return;
        }

        try (var walk = Files.walk(path)) {
            walk.sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException e) {
                            log.warn("Failed to delete {}", p, e);
                        }
                    });
        } catch (IOException e) {
            log.warn("Failed to walk/delete {}", path, e);
        }
    }
}