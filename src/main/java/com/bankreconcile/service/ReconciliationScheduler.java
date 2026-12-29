package com.bankreconcile.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.bankreconcile.model.ReconciliationBatch.Status;
import com.bankreconcile.repository.ReconciliationBatchRepository;

@Component
public class ReconciliationScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReconciliationScheduler.class);
    private final ReconciliationBatchRepository batches;
    private final JobOperator operator;
    private final Job job;

    public ReconciliationScheduler(ReconciliationBatchRepository batches,
            JobOperator operator, Job reconciliationJob) {
        this.batches = batches;
        this.operator = operator;
        this.job = reconciliationJob;
    }

    @Scheduled(cron = "${app.reconciliation.cron}")
    public void poll() {
        for (var batch : batches.findTop10ByStatusOrderByQueuedAtAscIdAsc(Status.QUEUED)) {
            launch(batch.getId());
        }
    }

    private void launch(Long id) {
        var parameters = new JobParametersBuilder().addLong("batchId", id).toJobParameters();
        try {
            var execution = operator.start(job, parameters);
            if (execution.getStatus() == BatchStatus.FAILED) {
                batches.markFailed(id);
                log.error("Reconciliation batch {} failed, execution {}", id, execution.getId());
            }
        } catch (JobExecutionAlreadyRunningException | JobInstanceAlreadyCompleteException ex) {
            log.debug("Another worker already handled batch {}", id);
        } catch (Exception ex) {
            log.error("Unable to launch batch {}, will retry on next poll", id, ex);
        }
    }
}
