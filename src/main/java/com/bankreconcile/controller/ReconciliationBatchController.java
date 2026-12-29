package com.bankreconcile.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.bankreconcile.dto.ReconciliationRequestDTO;
import com.bankreconcile.model.ReconciliationBatch;
import com.bankreconcile.service.ReconciliationBatchService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reconciliation/batches")
public class ReconciliationBatchController {
    private final ReconciliationBatchService service;

    public ReconciliationBatchController(ReconciliationBatchService service) {
        this.service = service;
    }

    public record BatchResponse(Long id, Long bankImportId, Long gatewayImportId,
            ReconciliationBatch.Status status, Instant queuedAt, Long runId) {
        static BatchResponse from(ReconciliationBatch batch) {
            return new BatchResponse(batch.getId(), batch.getBankImportId(),
                    batch.getGatewayImportId(), batch.getStatus(), batch.getQueuedAt(), batch.getRunId());
        }
    }

    @PostMapping
    public ResponseEntity<BatchResponse> enqueue(@Valid @RequestBody ReconciliationRequestDTO request) {
        var response = BatchResponse.from(service.enqueue(request));
        return response.status() == ReconciliationBatch.Status.COMPLETED
                ? ResponseEntity.ok(response) : ResponseEntity.accepted().body(response);
    }

    @GetMapping("/{id}")
    public BatchResponse get(@PathVariable Long id) {
        return BatchResponse.from(service.get(id));
    }
}
