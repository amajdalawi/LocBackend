package com.example.demo.repository;

import com.example.demo.entity.ScanJob;
import com.example.demo.entity.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ScanJobRepository extends JpaRepository<ScanJob, Long> {
    Optional<ScanJob> findByCommitShaAndStatusIn(String commitSha, java.util.Collection<JobStatus> statuses);
}