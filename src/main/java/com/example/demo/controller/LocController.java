package com.example.demo.controller;

import com.example.demo.dto.JobStatusResponse;
import com.example.demo.dto.JobSubmissionResponse;
import com.example.demo.dto.LocRequest;
import com.example.demo.dto.LocResponse;
import com.example.demo.service.LocAnalysisService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/loc")
public class LocController {

    private final LocAnalysisService locAnalysisService;

    public LocController(LocAnalysisService locAnalysisService) {
        this.locAnalysisService = locAnalysisService;
    }

    @PostMapping("/jobs")
    public JobSubmissionResponse createJob(@RequestBody LocRequest request) throws Exception {
        return locAnalysisService.submitJob(
                request.owner(),
                request.repo(),
                request.ref()
        );
    }

    @GetMapping("/jobs/{id}")
    public JobStatusResponse getJobStatus(@PathVariable Long id) {
        return locAnalysisService.getJobStatus(id);
    }

    @GetMapping("/jobs/{id}/result")
    public LocResponse getJobResult(@PathVariable Long id) {
        return locAnalysisService.getJobResult(id);
    }

    @GetMapping
    public JobSubmissionResponse createJobFromGet(
            @RequestParam String owner,
            @RequestParam String repo,
            @RequestParam(required = false) String ref
    ) throws Exception {
        return locAnalysisService.submitJob(owner, repo, ref);
    }
}