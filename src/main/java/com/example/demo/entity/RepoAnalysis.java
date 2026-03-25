package com.example.demo.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "repo_analysis",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_repo_analysis_repo_sha",
                columnNames = {"provider", "owner", "repo_name", "commit_sha"}
        )
)
@Getter
@Setter
public class RepoAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String provider;

    @Column(nullable = false)
    private String owner;

    @Column(name = "repo_name", nullable = false)
    private String repoName;

    @Column(name = "requested_ref", nullable = false)
    private String requestedRef;

    @Column(name = "commit_sha", nullable = false, length = 100)
    private String commitSha;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "raw_tokei_json", columnDefinition = "TEXT")
    private String rawTokeiJson;

    @OneToMany(mappedBy = "repoAnalysis", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LanguageStat> languageStats = new ArrayList<>();

    public void addLanguageStat(LanguageStat stat) {
        languageStats.add(stat);
        stat.setRepoAnalysis(this);
    }
}