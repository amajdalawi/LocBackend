package com.example.demo.controller;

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

    @PostMapping
    public LocResponse analyze(@RequestBody LocRequest request) throws Exception {
        String ref = (request.ref() == null || request.ref().isBlank()) ? "main" : request.ref();

        return locAnalysisService.analyzePublicRepo(
                request.owner(),
                request.repo(),
                ref
        );
    }


    @GetMapping
    public LocResponse analyzeGet(
            @RequestParam String owner,
            @RequestParam String repo,
            @RequestParam(defaultValue = "main") String ref
    ) throws Exception {
        return locAnalysisService.analyzePublicRepo(owner, repo, ref);
    }
}