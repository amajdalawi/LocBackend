package com.example.demo.dto;

import java.util.Map;

public record LocResponse(
        String owner,
        String repo,
        String requestedRef,
        String resolvedSha,
        boolean cached,
        Map<String, LanguageTotalsDto> totals
) {
}