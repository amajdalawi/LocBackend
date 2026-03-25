package com.example.demo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class TokeiService {

    private final ObjectMapper objectMapper;

    public TokeiService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Map<String, Map<String, Integer>> countLoc(Path repoDir) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(
                "tokei",
                "--output", "json",
                repoDir.toAbsolutePath().toString()
        );

        pb.redirectErrorStream(true);

        Process process = pb.start();

        StringBuilder output = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append('\n');
            }
        }

        boolean finished = process.waitFor(2, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            throw new IllegalStateException("tokei timed out");
        }

        int exitCode = process.exitValue();
        if (exitCode != 0) {
            throw new IllegalStateException("tokei failed. Exit code=" + exitCode + ", output=" + output);
        }

        return parseLanguageTotals(output.toString());
    }

    public Map<String, Map<String, Integer>> parseLanguageTotals(String json) throws Exception {
        JsonNode root = objectMapper.readTree(json);

        Map<String, Map<String, Integer>> result = new LinkedHashMap<>();

        Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode stats = entry.getValue();

            Map<String, Integer> totals = new LinkedHashMap<>();
            totals.put("code", stats.path("code").asInt());
            totals.put("comments", stats.path("comments").asInt());
            totals.put("blanks", stats.path("blanks").asInt());

            result.put(entry.getKey(), totals);
        }

        return result;
    }
}