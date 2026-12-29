package com.bankreconcile;

import static com.bankreconcile.enums.DisputeStatus.*;
import static com.bankreconcile.enums.TransactionStatus.*;
import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import com.bankreconcile.dto.*;
import com.bankreconcile.enums.DisputeStatus;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.exception.*;
import com.bankreconcile.repository.ReconciliationResultRepository;
import com.bankreconcile.service.DisputeService;

class DisputeTests extends PostgresTestSupport {
    @Autowired DisputeService disputes;
    @Autowired ReconciliationResultRepository results;
    private final PageRequest page = PageRequest.of(0, 10);

    private CreateDisputeRequestDTO request(TransactionStatus status) {
        var row = results.findByReconciliationRun_IdAndStatus(reconcile().runId(), status, page)
                .getContent().getFirst();
        return new CreateDisputeRequestDTO(row.getId(), "Check amount");
    }

    private Long open() {
        return disputes.createDispute(request(AMOUNT_MISMATCH), "maker").id();
    }

    @Test void matchedTransactionCannotBeDisputed() {
        var input = request(MATCHED);
        assertThatThrownBy(() -> disputes.createDispute(input, "maker")).isInstanceOf(InvalidDisputeException.class);
    }

    @Test void sameResultCannotBeDisputedTwice() {
        var input = request(MISSING_IN_BANK);
        assertThat(disputes.createDispute(input, "maker").disputeStatus()).isEqualTo(OPEN);
        assertThatThrownBy(() -> disputes.createDispute(input, "other")).isInstanceOf(DisputeConflictException.class);
        assertThat(disputes.getDisputes(null, page)).hasSize(1);
    }

    @Test void cannotSkipInvestigation() {
        Long id = open();
        assertThatThrownBy(() -> disputes.resolveDispute(id, new ResolveDisputeRequestDTO(RESOLVED, "ok"), "manager"))
                .isInstanceOf(DisputeConflictException.class);
        assertThat(disputes.getDisputeById(id).disputeStatus()).isEqualTo(OPEN);
    }

    @Test void investigationCanOnlyStartOnce() {
        Long id = open();
        assertThat(disputes.startInvestigation(id).disputeStatus()).isEqualTo(IN_PROGRESS);
        assertThatThrownBy(() -> disputes.startInvestigation(id)).isInstanceOf(DisputeConflictException.class);
        assertThat(disputes.getDisputes(OPEN, page)).isEmpty();
    }

    @Test void makerCannotApproveOwnDispute() {
        Long id = open();
        disputes.startInvestigation(id);
        assertThatThrownBy(() -> disputes.resolveDispute(id, new ResolveDisputeRequestDTO(RESOLVED, "ok"), "maker"))
                .isInstanceOf(DisputeConflictException.class).hasMessageContaining("own");
    }

    @Test void resolutionRequiresTerminalStatus() {
        Long id = open();
        disputes.startInvestigation(id);
        assertThatThrownBy(() -> disputes.resolveDispute(id, new ResolveDisputeRequestDTO(OPEN, "retry"), "manager"))
                .isInstanceOf(InvalidDisputeException.class);
    }

    @ParameterizedTest
    @EnumSource(value = DisputeStatus.class, names = {"RESOLVED", "REJECTED"})
    void recordsCheckerAndOutcome(DisputeStatus decision) {
        Long id = open();
        disputes.startInvestigation(id);
        disputes.resolveDispute(id, new ResolveDisputeRequestDTO(decision, "checked"), "manager");
        var saved = disputes.getDisputeById(id);
        assertThat(saved.disputeStatus()).isEqualTo(decision);
        assertThat(saved.resolvedBy()).isEqualTo("manager");
        assertThat(saved.resolvedAt()).isNotNull();
    }
}
