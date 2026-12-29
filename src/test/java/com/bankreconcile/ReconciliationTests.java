package com.bankreconcile;

import static com.bankreconcile.enums.TransactionSource.*;
import static com.bankreconcile.enums.TransactionStatus.*;
import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import com.bankreconcile.dto.*;
import com.bankreconcile.exception.*;
import com.bankreconcile.service.ImportHistoryService;
import com.bankreconcile.service.TransactionService;

class ReconciliationTests extends PostgresTestSupport {
    @Autowired ImportHistoryService history;
    @Autowired TransactionService transactions;
    private final PageRequest page = PageRequest.of(0, 10);

    @Test void reconcilesByUniqueReferenceAcrossBothSources() {
        var run = reconcile();
        assertThat(run.totalReferences()).isEqualTo(4);
        assertThat(run.results()).extracting(ReconciliationResultDTO::referenceId)
                .containsExactlyInAnyOrder("same", "diff", "gateway", "bank");
        assertThat(run.results()).extracting(ReconciliationResultDTO::status)
                .containsExactlyInAnyOrder(MATCHED, AMOUNT_MISMATCH, MISSING_IN_BANK, MISSING_IN_GATEWAY);
        assertThat(run.matchRate()).isEqualByComparingTo("25.00");
    }

    @Test void missingAmountsStayNullButSignedDifferencesUseZero() {
        var run = reconcile();
        var bankOnly = reconciliation.getResults(run.runId(), MISSING_IN_GATEWAY, page).getContent().getFirst();
        var gatewayOnly = reconciliation.getResults(run.runId(), MISSING_IN_BANK, page).getContent().getFirst();
        assertThat(bankOnly.gatewayAmount()).isNull();
        assertThat(bankOnly.id()).isPositive();
        assertThat(run.results()).contains(bankOnly);
        assertThat(bankOnly.difference()).isEqualByComparingTo("30");
        assertThat(gatewayOnly.bankAmount()).isNull();
        assertThat(gatewayOnly.difference()).isEqualByComparingTo("-40");
    }

    @Test void matchRateRoundsHalfUp() {
        var run = reconciliation.reconcile(new ReconciliationRequestDTO(
                upload(BANK, "a,1\nb,2\nc,3"), upload(GATEWAY, "a,1\nb,2")));
        assertThat(run.matchRate()).isEqualByComparingTo("66.67");
    }

    @Test void persistsStatusesOnBothSides() {
        reconcile();
        assertThat(transactions.getByStatus(MATCHED)).hasSize(2);
        assertThat(transactions.getByStatus(AMOUNT_MISMATCH)).hasSize(2);
        assertThat(transactions.getByStatus(PENDING)).isEmpty();
    }

    @Test void manualRerunKeepsIndependentHistoryAndPagedResults() {
        var request = pair();
        var first = reconciliation.reconcile(request);
        var second = reconciliation.reconcile(request);
        assertThat(first.runId()).isNotEqualTo(second.runId());
        assertThat(reconciliation.getRunById(first.runId()).netDifference()).isEqualByComparingTo("-5");
        assertThat(reconciliation.getHistory(page)).hasSize(2);
        var results = reconciliation.getResults(first.runId(), null, PageRequest.of(0, 2));
        assertThat(results.getTotalElements()).isEqualTo(4);
        assertThat(results.getTotalPages()).isEqualTo(2);
    }

    @Test void missingRunHasNoResults() {
        assertThatThrownBy(() -> reconciliation.getResults(0L, null, page))
                .isInstanceOf(ReconciliationNotFoundException.class);
    }

    @Test void missingImportCannotCreateHistory() {
        assertThatThrownBy(() -> reconciliation.reconcile(new ReconciliationRequestDTO(0L, 1L)))
                .isInstanceOf(ImportNotFoundException.class);
        assertThat(reconciliation.getHistory(page)).isEmpty();
    }

    @Test void rejectsGatewayInBankSlot() {
        var request = pair();
        assertThatThrownBy(() -> reconciliation.reconcile(new ReconciliationRequestDTO(
                request.gatewayImportId(), request.gatewayImportId())))
                .isInstanceOf(InvalidReconciliationException.class).hasMessageContaining("BANK");
    }

    @Test void rejectsBankInGatewaySlot() {
        var request = pair();
        assertThatThrownBy(() -> reconciliation.reconcile(new ReconciliationRequestDTO(
                request.bankImportId(), request.bankImportId())))
                .isInstanceOf(InvalidReconciliationException.class).hasMessageContaining("GATEWAY");
    }

    @Test void rejectsImportWhoseOnlyTransactionWasDeleted() {
        Long bank = upload(BANK, "a,1");
        transactions.deleteTransaction(history.getImportTransactions(bank).getFirst().getId());
        var request = new ReconciliationRequestDTO(bank, upload(GATEWAY, "a,1"));
        assertThatThrownBy(() -> reconciliation.reconcile(request))
                .isInstanceOf(InvalidReconciliationException.class).hasMessageContaining("linked");
    }
}
