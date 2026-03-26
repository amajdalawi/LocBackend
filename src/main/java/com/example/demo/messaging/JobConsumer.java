package com.example.demo.messaging;

import com.example.demo.config.RabbitConfig;
import com.example.demo.entity.JobStatus;
import com.example.demo.entity.ScanJob;
import com.example.demo.repository.ScanJobRepository;
import com.example.demo.service.LocAnalysisService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class JobConsumer {

    private final ScanJobRepository scanJobRepository;
    private final LocAnalysisService locAnalysisService;

    public JobConsumer(ScanJobRepository scanJobRepository,
                       LocAnalysisService locAnalysisService) {
        this.scanJobRepository = scanJobRepository;
        this.locAnalysisService = locAnalysisService;
    }

    @RabbitListener(queues = RabbitConfig.LOC_JOB_QUEUE)
    public void consume(Long jobId) {
        ScanJob job = scanJobRepository.findById(jobId).orElseThrow();

        try {
            job.setStatus(JobStatus.RUNNING);
            scanJobRepository.save(job);

            locAnalysisService.processJob(job);

            job.setStatus(JobStatus.DONE);
            job.setErrorMessage(null);
        } catch (Exception e) {
            job.setStatus(JobStatus.FAILED);
            job.setErrorMessage(e.getMessage());
        }

        scanJobRepository.save(job);
    }
}