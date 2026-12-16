package com.bankreconcile.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bankreconcile.dto.ImportHistoryResponseDTO;
import com.bankreconcile.dto.TransactionResponseDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.service.ImportHistoryService;

@RestController
@RequestMapping("/api/imports")
public class ImportHistoryController {

    private final ImportHistoryService importHistoryService;

    public ImportHistoryController(
            ImportHistoryService importHistoryService) {

        this.importHistoryService = importHistoryService;
    }

    @GetMapping
    public ResponseEntity<List<ImportHistoryResponseDTO>> getAllImports() {

        return ResponseEntity.ok(
                importHistoryService.getAllImports());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ImportHistoryResponseDTO> getImportById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                importHistoryService.getImportById(id));
    }

    @GetMapping("/{id}/transactions")
    public ResponseEntity<List<TransactionResponseDTO>>
            getImportTransactions(@PathVariable Long id) {

        return ResponseEntity.ok(
                importHistoryService.getImportTransactions(id));
    }

    @GetMapping("/search")
    public ResponseEntity<List<ImportHistoryResponseDTO>>
            getImportsBySource(
                @RequestParam TransactionSource source) {

        return ResponseEntity.ok(
                importHistoryService.getImportsBySource(source));
    }
}