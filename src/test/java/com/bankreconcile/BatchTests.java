package com.bankreconcile;

import static com.bankreconcile.enums.AuditAction.BATCH_EXECUTION;
import static com.bankreconcile.model.ReconciliationBatch.Status.*;
import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import com.bankreconcile.dto.ReconciliationRequestDTO;
import com.bankreconcile.exception.InvalidReconciliationException;
import com.bankreconcile.model.AuditLog;
import com.bankreconcile.repository.*;
import com.bankreconcile.service.*;

class BatchTests extends PostgresTestSupport {
    @Autowired ReconciliationBatchService batches;
    @Autowired ReconciliationScheduler scheduler;
    @Autowired ReconciliationRunRepository runs;
    @Autowired TransactionRepository transactions;
    @Autowired AuditLogService audit;

    @Test void invalidPairCannotBeQueued() {
        var input = pair();
        var reversed = new ReconciliationRequestDTO(input.gatewayImportId(), input.bankImportId());
        assertThatThrownBy(() -> batches.enqueue(reversed)).isInstanceOf(InvalidReconciliationException.class);
        scheduler.poll();
        assertThat(runs.count()).isZero();
    }

    @Test void duplicateQueuedRequestsShareOneIdentity() {
        var input = pair();
        var first = batches.enqueue(input);
        var second = batches.enqueue(input);
        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(second.getStatus()).isEqualTo(QUEUED);
        assertThat(second.getRunId()).isNull();
    }

    @Test void schedulerCreatesHistoryAndSystemAuditEntry() {
        var batch = batches.enqueue(pair());
        scheduler.poll();
        var done = batches.get(batch.getId());
        assertThat(done.getStatus()).isEqualTo(COMPLETED);
        assertThat(reconciliation.getRunById(done.getRunId()).totalReferences()).isEqualTo(4);
        var entries = audit.search("SYSTEM", BATCH_EXECUTION, AuditLog.Status.SUCCESS, null, null, 0, 10);
        assertThat(entries).extracting(AuditLog::getResourceId).containsExactly(batch.getId());
    }

    @Test void resubmittingCompletedPairDoesNotRepeatTheRun() {
        var input = pair();
        batches.enqueue(input);
        scheduler.poll();
        var completed = batches.enqueue(input);
        scheduler.poll();
        assertThat(completed.getStatus()).isEqualTo(COMPLETED);
        assertThat(runs.count()).isOne();
        assertThat(reconciliation.getHistory(PageRequest.of(0, 1)).getContent().getFirst().runId())
                .isEqualTo(completed.getRunId());
    }

    @Test void failedStepRollsBackAndCanRestartAfterDataRepair() {
        var input = pair();
        var batch = batches.enqueue(input);
        var bank = transactions.findByImportHistory_Id(input.bankImportId());
        transactions.deleteAll(bank);
        scheduler.poll();
        assertThat(batches.get(batch.getId()).getStatus()).isEqualTo(FAILED);
        assertThat(runs.count()).isZero();
        assertThat(audit.search("SYSTEM", BATCH_EXECUTION, AuditLog.Status.FAILED, null, null, 0, 10))
                .extracting(AuditLog::getResourceId).containsExactly(batch.getId());

        bank.forEach(row -> row.setId(null));
        transactions.saveAll(bank);
        assertThat(batches.enqueue(input).getId()).isEqualTo(batch.getId());
        scheduler.poll();
        assertThat(batches.get(batch.getId()).getStatus()).isEqualTo(COMPLETED);
        assertThat(runs.count()).isOne();
    }
}
