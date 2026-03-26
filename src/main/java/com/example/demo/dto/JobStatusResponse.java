package com.example.demo.dto;

public record JobStatusResponse(
        Long jobId,
        String status,
        String errorMessage
) {
}