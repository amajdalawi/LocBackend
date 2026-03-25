package com.example.demo.repository;

import com.example.demo.entity.RepoAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RepoAnalysisRepository extends JpaRepository<RepoAnalysis, Long> {

    Optional<RepoAnalysis> findByProviderAndOwnerAndRepoNameAndCommitSha(
            String provider,
            String owner,
            String repoName,
            String commitSha
    );
}