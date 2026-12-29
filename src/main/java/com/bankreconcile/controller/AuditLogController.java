package com.bankreconcile.controller;

import java.time.Instant;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.bankreconcile.dto.ErrorResponseDTO;
import com.bankreconcile.enums.AuditAction;
import com.bankreconcile.model.AuditLog;
import com.bankreconcile.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {
    private final AuditLogService logs;

    public AuditLogController(AuditLogService logs) {
        this.logs = logs;
    }

    @GetMapping
    @Operation(summary = "Search audit history (ADMIN or MANAGER)",
            description = "Newest first. Inclusive ISO-8601 timestamps. Page starts at 0, size 1–100.")
    public ResponseEntity<Page<AuditLog>> search(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) AuditLog.Status status,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid page or size (1–100)");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        return ResponseEntity.ok(logs.search(username, action, status, from, to, page, size));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErrorResponseDTO> badFilter(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new ErrorResponseDTO(
                400, "Bad Request", ex.getMessage(), "/api/audit-logs", Map.of()));
    }
}
