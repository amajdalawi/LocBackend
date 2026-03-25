package com.example.demo.dto;

import java.util.Map;

public record LocResponse(
        String owner,
        String repo,
        String requestedRef,
        String resolvedSha,
        Map<String, Map<String, Integer>> totals
) {
}