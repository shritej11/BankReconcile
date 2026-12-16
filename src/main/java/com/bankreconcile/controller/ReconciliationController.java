package com.bankreconcile.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import com.bankreconcile.dto.ReconciliationRequestDTO;
import com.bankreconcile.dto.ReconciliationResponseDTO;

import com.bankreconcile.service.ReconciliationService;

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
}