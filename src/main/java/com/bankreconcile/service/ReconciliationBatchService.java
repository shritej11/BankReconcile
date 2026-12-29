package com.bankreconcile.service;

import com.bankreconcile.audit.Auditable;
import com.bankreconcile.enums.AuditAction;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bankreconcile.dto.ReconciliationRequestDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.exception.ImportNotFoundException;
import com.bankreconcile.exception.InvalidReconciliationException;
import com.bankreconcile.exception.ReconciliationNotFoundException;
import com.bankreconcile.model.ReconciliationBatch;
import com.bankreconcile.repository.ImportHistoryRepository;
import com.bankreconcile.repository.ReconciliationBatchRepository;

@Service
public class ReconciliationBatchService {
    private final ReconciliationBatchRepository batches;
    private final ImportHistoryRepository imports;
    private final ReconciliationService reconciliation;

    public ReconciliationBatchService(ReconciliationBatchRepository batches,
            ImportHistoryRepository imports, ReconciliationService reconciliation) {
        this.batches = batches;
        this.imports = imports;
        this.reconciliation = reconciliation;
    }

    @Transactional
    @Auditable(AuditAction.BATCH_SUBMISSION)
    public ReconciliationBatch enqueue(ReconciliationRequestDTO request) {
        validateSource(request.bankImportId(), TransactionSource.BANK);
        validateSource(request.gatewayImportId(), TransactionSource.GATEWAY);
        batches.enqueue(request.bankImportId(), request.gatewayImportId());
        return batches.findByBankImportIdAndGatewayImportId(
                request.bankImportId(), request.gatewayImportId());
    }

    private void validateSource(Long id, TransactionSource source) {
        var file = imports.findById(id).orElseThrow(() ->
                new ImportNotFoundException("Import not found with ID: " + id));
        if (file.getSource() != source) {
            throw new InvalidReconciliationException("Expected " + source + " import for ID " + id);
        }
    }

    public ReconciliationBatch get(Long id) {
        return batches.findById(id).orElseThrow(() ->
                new ReconciliationNotFoundException("Batch not found: " + id));
    }

    @Transactional
    @Auditable(AuditAction.BATCH_EXECUTION)
    public void process(Long id) {
        var batch = batches.findLockedById(id).orElseThrow();
        if (batch.getStatus() == ReconciliationBatch.Status.QUEUED) {
            var result = reconciliation.reconcile(new ReconciliationRequestDTO(
                    batch.getBankImportId(), batch.getGatewayImportId()));
            batch.complete(result.runId());
        }
    }
}
