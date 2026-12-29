package com.bankreconcile.config;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;

import com.bankreconcile.service.ReconciliationBatchService;

@Configuration
@EnableScheduling
public class ReconciliationJobConfig {

    @Bean
    Job reconciliationJob(JobRepository repository, PlatformTransactionManager transactions,
            ReconciliationBatchService service) {
        var step = new StepBuilder("reconcileImportPair", repository)
                .tasklet((contribution, context) -> {
                    Long id = (Long) context.getStepContext().getJobParameters().get("batchId");
                    service.process(id);
                    return RepeatStatus.FINISHED;
                }, transactions)
                .build();

        return new JobBuilder("reconciliationJob", repository).start(step).build();
    }
}
