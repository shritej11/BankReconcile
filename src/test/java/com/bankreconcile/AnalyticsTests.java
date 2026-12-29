package com.bankreconcile;

import static com.bankreconcile.enums.DisputeStatus.*;
import static com.bankreconcile.enums.TransactionStatus.*;
import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import com.bankreconcile.dto.*;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.exception.ReconciliationNotFoundException;
import com.bankreconcile.repository.ReconciliationResultRepository;
import com.bankreconcile.service.*;

class AnalyticsTests extends PostgresTestSupport {
    @Autowired AnalyticsService analytics;
    @Autowired DisputeService disputes;
    @Autowired ReconciliationResultRepository results;

    @Test void emptyDashboardHasNoInventedRun() {
        var dashboard = analytics.getDashboard(null);
        assertThat(dashboard.reconciliation()).isNull();
        assertThat(dashboard.financial()).isNull();
        assertThat(dashboard.transactions().totalTransactions()).isZero();
        assertThat(dashboard.disputes().resolutionRate()).isZero();
    }

    @Test void transactionTotalsReflectBothSources() {
        pair();
        var summary = analytics.getTransactionAnalytics();
        assertThat(summary.totalTransactions()).isEqualTo(6);
        assertThat(summary.totalBankAmount()).isEqualByComparingTo("60");
        assertThat(summary.totalGatewayAmount()).isEqualByComparingTo("65");
        assertThat(summary.netDifference()).isEqualByComparingTo("-5");
    }

    @Test void dashboardDistinguishesHistoricalAndLatestRun() {
        var request = pair();
        var first = reconciliation.reconcile(request);
        var last = reconciliation.reconcile(request);
        var latest = analytics.getDashboard(null);
        assertThat(latest.financial().runId()).isEqualTo(last.runId());
        assertThat(latest.totalImports()).isEqualTo(2);
        assertThat(latest.totalReconciliationRuns()).isEqualTo(2);
        var historical = analytics.getDashboard(first.runId());
        assertThat(historical.reconciliation().runId()).isEqualTo(first.runId());
        assertThat(historical.reconciliation().totalDiscrepancies()).isEqualTo(3);
    }

    @Test void missingFinancialRunThrowsDomainException() {
        assertThatThrownBy(() -> analytics.getFinancialAnalytics(0L))
                .isInstanceOf(ReconciliationNotFoundException.class);
    }

    private Long raise(Long run, TransactionStatus status) {
        var result = results.findByReconciliationRun_IdAndStatus(run, status, PageRequest.of(0, 1))
                .getContent().getFirst();
        return disputes.createDispute(new CreateDisputeRequestDTO(result.getId(), "review"), "analyst").id();
    }

    @Test void onlyResolvedAmountsReduceOutstandingExposure() {
        Long run = reconcile().runId();
        Long resolved = raise(run, AMOUNT_MISMATCH);
        Long rejected = raise(run, MISSING_IN_BANK);
        disputes.startInvestigation(resolved);
        disputes.startInvestigation(rejected);
        disputes.resolveDispute(resolved, new ResolveDisputeRequestDTO(RESOLVED, "fixed"), "manager");
        disputes.resolveDispute(rejected, new ResolveDisputeRequestDTO(REJECTED, "invalid"), "manager");
        var summary = analytics.getFinancialAnalytics(run);
        assertThat(summary.grossDiscrepancyAmount()).isEqualByComparingTo("75");
        assertThat(summary.resolvedDiscrepancyAmount()).isEqualByComparingTo("5");
        assertThat(summary.outstandingDiscrepancyAmount()).isEqualByComparingTo("70");
        assertThat(analytics.getDisputeAnalytics().rejectedDisputes()).isOne();
    }

    @Test void resolutionRateUsesAllStatusesAndRoundsToTwoDecimals() {
        Long run = reconcile().runId();
        Long resolved = raise(run, AMOUNT_MISMATCH);
        disputes.startInvestigation(resolved);
        disputes.resolveDispute(resolved, new ResolveDisputeRequestDTO(RESOLVED, "fixed"), "manager");
        disputes.startInvestigation(raise(run, MISSING_IN_BANK));
        raise(run, MISSING_IN_GATEWAY);
        var summary = analytics.getDisputeAnalytics();
        assertThat(summary.openDisputes()).isOne();
        assertThat(summary.inProgressDisputes()).isOne();
        assertThat(summary.resolutionRate()).isEqualByComparingTo("33.33");
    }
}
