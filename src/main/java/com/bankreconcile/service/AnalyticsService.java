package com.bankreconcile.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.bankreconcile.dto.DashboardResponseDTO;
import com.bankreconcile.dto.DisputeAnalyticsDTO;
import com.bankreconcile.dto.FinancialAnalyticsDTO;
import com.bankreconcile.dto.ReconciliationAnalyticsDTO;
import com.bankreconcile.dto.TransactionAnalyticsDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.model.ReconciliationRun;
import com.bankreconcile.projection.DisputeSummaryProjection;
import com.bankreconcile.projection.FinancialSummaryProjection;
import com.bankreconcile.projection.TransactionSummaryProjection;
import com.bankreconcile.repository.DisputeRepository;
import com.bankreconcile.repository.ImportHistoryRepository;
import com.bankreconcile.repository.ReconciliationResultRepository;
import com.bankreconcile.repository.ReconciliationRunRepository;
import com.bankreconcile.repository.TransactionRepository;

@Service
public class AnalyticsService {

    private final TransactionRepository transactionRepository;
    private final ReconciliationRunRepository reconciliationRunRepository;
    private final DisputeRepository disputeRepository;
    private final ReconciliationResultRepository reconciliationResultRepository;
    private final ImportHistoryRepository importHistoryRepository;

public AnalyticsService(
        TransactionRepository transactionRepository,
        ReconciliationRunRepository reconciliationRunRepository,
        DisputeRepository disputeRepository,
        ReconciliationResultRepository reconciliationResultRepository,
        ImportHistoryRepository importHistoryRepository) {

    this.transactionRepository = transactionRepository;
    this.reconciliationRunRepository = reconciliationRunRepository;
    this.disputeRepository = disputeRepository;
    this.reconciliationResultRepository = reconciliationResultRepository;
    this.importHistoryRepository = importHistoryRepository;
}

    @Transactional(readOnly = true)
    public TransactionAnalyticsDTO getTransactionAnalytics() {

        List<TransactionSummaryProjection> summaries =
                transactionRepository.getTransactionSummary();

        long bankTransactions = 0;
        long gatewayTransactions = 0;

        BigDecimal bankAmount = BigDecimal.ZERO;
        BigDecimal gatewayAmount = BigDecimal.ZERO;

        for (TransactionSummaryProjection summary : summaries) {

            if (summary.getSource() == TransactionSource.BANK) {

                bankTransactions = summary.getRecordCount();
                bankAmount = summary.getTotalAmount();

            } else if (summary.getSource() == TransactionSource.GATEWAY) {

                gatewayTransactions = summary.getRecordCount();
                gatewayAmount = summary.getTotalAmount();
            }
        }

        return new TransactionAnalyticsDTO(

                bankTransactions + gatewayTransactions,
                bankTransactions,
                gatewayTransactions,
                bankAmount,
                gatewayAmount,
                bankAmount.subtract(gatewayAmount)
        );
    }

    @Transactional(readOnly = true)
public ReconciliationAnalyticsDTO getReconciliationAnalytics(Long runId) {

    ReconciliationRun run = reconciliationRunRepository.findById(runId)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Reconciliation run not found: " + runId
            ));

    int totalDiscrepancies = run.getAmountMismatch()
            + run.getMissingInBank()
            + run.getMissingInGateway();

    return new ReconciliationAnalyticsDTO(

            run.getId(),
            run.getTotalReferences(),
            run.getMatched(),
            run.getAmountMismatch(),
            run.getMissingInBank(),
            run.getMissingInGateway(),
            totalDiscrepancies,
            run.getTotalBankAmount(),
            run.getTotalGatewayAmount(),
            run.getNetDifference(),
            run.getMatchRate(),
            run.getExecutedAt()
    );
}

@Transactional(readOnly = true)
public DisputeAnalyticsDTO getDisputeAnalytics() {

    List<DisputeSummaryProjection> summaries =
            disputeRepository.getDisputeSummary();

    long total = 0;
    long open = 0;
    long inProgress = 0;
    long resolved = 0;
    long rejected = 0;

    for (DisputeSummaryProjection summary : summaries) {

        long count = summary.getRecordCount();

        total += count;

        switch (summary.getStatus().name()) {

            case "OPEN" -> open = count;

            case "IN_PROGRESS" -> inProgress = count;

            case "RESOLVED" -> resolved = count;

            case "REJECTED" -> rejected = count;
        }
    }

    BigDecimal resolutionRate = total == 0
            ? BigDecimal.ZERO
            : BigDecimal.valueOf(resolved)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(
                            BigDecimal.valueOf(total),
                            2,
                            RoundingMode.HALF_UP
                    );

    return new DisputeAnalyticsDTO(
            total,
            open,
            inProgress,
            resolved,
            rejected,
            resolutionRate
    );
}

@Transactional(readOnly = true)
public FinancialAnalyticsDTO getFinancialAnalytics(Long runId) {

    ReconciliationRun run = reconciliationRunRepository.findById(runId)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Reconciliation run not found: " + runId
            ));

    FinancialSummaryProjection summary =
            reconciliationResultRepository.getFinancialSummary(runId);

    BigDecimal grossAmount =
            summary.getGrossDiscrepancyAmount();

    BigDecimal resolvedAmount =
            summary.getResolvedDiscrepancyAmount();

    BigDecimal outstandingAmount =
            grossAmount.subtract(resolvedAmount);

    return new FinancialAnalyticsDTO(
            runId,
            run.getNetDifference(),
            grossAmount,
            resolvedAmount,
            outstandingAmount
    );
}

@Transactional(readOnly = true)
public DashboardResponseDTO getDashboard(Long runId) {

    if (runId == null) {

        runId = reconciliationRunRepository
                .findFirstByOrderByExecutedAtDescIdDesc()
                .map(ReconciliationRun::getId)
                .orElse(null);
    }

    TransactionAnalyticsDTO transactions =
            getTransactionAnalytics();

    DisputeAnalyticsDTO disputes =
            getDisputeAnalytics();

    ReconciliationAnalyticsDTO reconciliation =
            runId == null
                    ? null
                    : getReconciliationAnalytics(runId);

    FinancialAnalyticsDTO financial =
            runId == null
                    ? null
                    : getFinancialAnalytics(runId);

    return new DashboardResponseDTO(

            transactions,
            reconciliation,
            disputes,
            financial,
            importHistoryRepository.count(),
            reconciliationRunRepository.count()
    );
}

}