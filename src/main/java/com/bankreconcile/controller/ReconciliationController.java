package com.bankreconcile.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bankreconcile.dto.ReconciliationHistoryDTO;
import com.bankreconcile.dto.ReconciliationRequestDTO;
import com.bankreconcile.dto.ReconciliationResponseDTO;
import com.bankreconcile.dto.ReconciliationResultDTO;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.service.ReconciliationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(
            ReconciliationService reconciliationService) {

        this.reconciliationService = reconciliationService;
    }

    @PostMapping("/run")
    public ResponseEntity<ReconciliationResponseDTO>
            reconcile(
                @Valid @RequestBody ReconciliationRequestDTO dto) {

        return ResponseEntity.ok(
                reconciliationService.reconcile(dto));
    }
    

    // GET ALL RECONCILIATION HISTORY

@GetMapping("/history")
public ResponseEntity<Page<ReconciliationHistoryDTO>>
        getHistory(
            @PageableDefault(
                size = 10,
                sort = "executedAt",
                direction = Sort.Direction.DESC
            )
            Pageable pageable) {

    return ResponseEntity.ok(
            reconciliationService.getHistory(pageable));
}

// GET RECONCILIATION RUN BY ID

@GetMapping("/history/{id}")
public ResponseEntity<ReconciliationHistoryDTO>
        getRunById(@PathVariable Long id) {

    return ResponseEntity.ok(
            reconciliationService.getRunById(id));
}

// GET RECONCILIATION RESULTS

@GetMapping("/history/{id}/results")
public ResponseEntity<Page<ReconciliationResultDTO>>
        getResults(
            @PathVariable Long id,

            @RequestParam(required = false)
            TransactionStatus status,

            @PageableDefault(
                size = 20,
                sort = "id"
            )
            Pageable pageable) {

    return ResponseEntity.ok(
            reconciliationService.getResults(
                id, status, pageable));
}
}