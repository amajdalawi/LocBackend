package com.example.demo.dto;

public record LocRequest(
        String owner,
        String repo,
        String ref
) {
}