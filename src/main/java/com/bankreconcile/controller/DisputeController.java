package com.bankreconcile.controller;

import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bankreconcile.dto.CreateDisputeRequestDTO;
import com.bankreconcile.dto.DisputeResponseDTO;
import com.bankreconcile.dto.ResolveDisputeRequestDTO;
import com.bankreconcile.enums.DisputeStatus;
import com.bankreconcile.service.DisputeService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/disputes")
public class DisputeController {

    private final DisputeService disputeService;

    public DisputeController(DisputeService disputeService) {

        this.disputeService = disputeService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST')")
    public ResponseEntity<DisputeResponseDTO> createDispute(
            @Valid @RequestBody CreateDisputeRequestDTO dto,
            Principal principal) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(disputeService.createDispute(
                    dto,
                    principal.getName()
                ));
    }

    @PatchMapping("/{id}/investigate")
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST')")
    public ResponseEntity<DisputeResponseDTO> investigate(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                disputeService.startInvestigation(id));
    }

    @PatchMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<DisputeResponseDTO> resolve(
            @PathVariable Long id,
            @Valid @RequestBody ResolveDisputeRequestDTO dto,
            Principal principal) {

        return ResponseEntity.ok(
                disputeService.resolveDispute(
                    id,
                    dto,
                    principal.getName()
                ));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST', 'MANAGER')")
    public ResponseEntity<Page<DisputeResponseDTO>> getDisputes(

            @RequestParam(required = false)
            DisputeStatus status,

            @PageableDefault(
                size = 10,
                sort = "createdAt",
                direction = Sort.Direction.DESC
            )
            Pageable pageable) {

        return ResponseEntity.ok(
                disputeService.getDisputes(status, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST', 'MANAGER')")
    public ResponseEntity<DisputeResponseDTO> getDisputeById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                disputeService.getDisputeById(id));
    }
}