package com.bankreconcile.service;

import com.bankreconcile.audit.Auditable;
import com.bankreconcile.enums.AuditAction;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bankreconcile.dto.CreateDisputeRequestDTO;
import com.bankreconcile.dto.DisputeResponseDTO;
import com.bankreconcile.dto.ResolveDisputeRequestDTO;
import com.bankreconcile.enums.DisputeStatus;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.exception.DisputeConflictException;
import com.bankreconcile.exception.DisputeNotFoundException;
import com.bankreconcile.exception.InvalidDisputeException;
import com.bankreconcile.exception.ReconciliationNotFoundException;
import com.bankreconcile.model.Dispute;
import com.bankreconcile.model.ReconciliationResult;
import com.bankreconcile.repository.DisputeRepository;
import com.bankreconcile.repository.ReconciliationResultRepository;

@Service
public class DisputeService {

    private final DisputeRepository disputeRepository;

    private final ReconciliationResultRepository
            reconciliationResultRepository;

    public DisputeService(
            DisputeRepository disputeRepository,
            ReconciliationResultRepository
                    reconciliationResultRepository) {

        this.disputeRepository = disputeRepository;
        this.reconciliationResultRepository =
                reconciliationResultRepository;
    }

    // CREATE DISPUTE

    @Transactional
    @Auditable(AuditAction.CREATE_DISPUTE)
    public DisputeResponseDTO createDispute(
            CreateDisputeRequestDTO dto,
            String username) {

        ReconciliationResult result =
                reconciliationResultRepository
                .findById(dto.reconciliationResultId())
                .orElseThrow(() ->
                    new ReconciliationNotFoundException(
                        "Reconciliation result not found"));

        if (result.getStatus() == TransactionStatus.MATCHED) {

            throw new InvalidDisputeException(
                    "Cannot raise a dispute against a matched transaction");
        }

        if (disputeRepository
                .existsByReconciliationResult_Id(result.getId())) {

            throw new DisputeConflictException(
                    "A dispute already exists for this result");
        }

        Dispute dispute = new Dispute(
                result,
                dto.reason(),
                username
        );

        return toDTO(disputeRepository.save(dispute));
    }

    // START INVESTIGATION

    @Transactional
    @Auditable(AuditAction.INVESTIGATE_DISPUTE)
    public DisputeResponseDTO startInvestigation(Long id) {

        Dispute dispute = findDispute(id);

        if (dispute.getStatus() != DisputeStatus.OPEN) {

            throw new DisputeConflictException(
                    "Only OPEN disputes can be investigated");
        }

        dispute.setStatus(DisputeStatus.IN_PROGRESS);

        return toDTO(dispute);
    }

    // RESOLVE OR REJECT DISPUTE

    @Transactional
    @Auditable(AuditAction.RESOLVE_DISPUTE)
    public DisputeResponseDTO resolveDispute(
            Long id,
            ResolveDisputeRequestDTO dto,
            String username) {

        Dispute dispute = findDispute(id);

        if (dispute.getStatus() != DisputeStatus.IN_PROGRESS) {

            throw new DisputeConflictException(
                    "Dispute must be IN_PROGRESS before resolution");
        }

        if (dto.status() != DisputeStatus.RESOLVED &&
            dto.status() != DisputeStatus.REJECTED) {

            throw new InvalidDisputeException(
                    "Status must be RESOLVED or REJECTED");
        }

        if (dispute.getRaisedBy().equals(username)) {

            throw new DisputeConflictException(
                    "Users cannot approve or reject their own disputes");
        }

        dispute.setStatus(dto.status());

        dispute.setResolvedBy(username);

        dispute.setResolutionRemarks(
                dto.resolutionRemarks());

        dispute.setResolvedAt(Instant.now());

        return toDTO(dispute);
    }

    // GET ALL DISPUTES WITH OPTIONAL FILTER

    @Transactional(readOnly = true)
    public Page<DisputeResponseDTO> getDisputes(
            DisputeStatus status,
            Pageable pageable) {

        if (status == null) {

            return disputeRepository.findAll(pageable)
                    .map(this::toDTO);
        }

        return disputeRepository
                .findByStatus(status, pageable)
                .map(this::toDTO);
    }

    // GET DISPUTE BY ID

    @Transactional(readOnly = true)
    public DisputeResponseDTO getDisputeById(Long id) {

        return toDTO(findDispute(id));
    }

    private Dispute findDispute(Long id) {

        return disputeRepository.findById(id)
                .orElseThrow(() ->
                    new DisputeNotFoundException(
                        "Dispute not found with ID: " + id));
    }

    // ENTITY TO DTO

    private DisputeResponseDTO toDTO(Dispute dispute) {

        ReconciliationResult result =
                dispute.getReconciliationResult();

        return new DisputeResponseDTO(

                dispute.getId(),
                result.getId(),
                result.getReconciliationRun().getId(),

                result.getReferenceId(),
                result.getBankAmount(),
                result.getGatewayAmount(),
                result.getDifference(),

                result.getStatus(),
                dispute.getStatus(),

                dispute.getReason(),
                dispute.getRaisedBy(),
                dispute.getResolvedBy(),
                dispute.getResolutionRemarks(),

                dispute.getCreatedAt(),
                dispute.getUpdatedAt(),
                dispute.getResolvedAt()
        );
    }
}