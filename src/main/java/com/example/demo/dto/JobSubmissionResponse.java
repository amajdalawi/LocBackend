package com.example.demo.dto;

public record JobSubmissionResponse(
        String status,
        boolean cached,
        Long jobId,
        String resolvedSha,
        LocResponse result
) {
}