package com.bankreconcile.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bankreconcile.dto.DashboardResponseDTO;
import com.bankreconcile.dto.DisputeAnalyticsDTO;
import com.bankreconcile.dto.FinancialAnalyticsDTO;
import com.bankreconcile.dto.ReconciliationAnalyticsDTO;
import com.bankreconcile.dto.TransactionAnalyticsDTO;
import com.bankreconcile.service.AnalyticsService;
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {

        this.analyticsService = analyticsService;
    }

    @GetMapping("/transactions")
    public ResponseEntity<TransactionAnalyticsDTO> getTransactionAnalytics() {

        return ResponseEntity.ok(
                analyticsService.getTransactionAnalytics()
        );
    }

    @GetMapping("/reconciliation/{runId}")
public ResponseEntity<ReconciliationAnalyticsDTO>
        getReconciliationAnalytics(@PathVariable Long runId) {

    return ResponseEntity.ok(
            analyticsService.getReconciliationAnalytics(runId)
    );
}

@GetMapping("/disputes")
public ResponseEntity<DisputeAnalyticsDTO> getDisputeAnalytics() {

    return ResponseEntity.ok(
            analyticsService.getDisputeAnalytics()
    );
}

@GetMapping("/financial/{runId}")
public ResponseEntity<FinancialAnalyticsDTO>
        getFinancialAnalytics(@PathVariable Long runId) {

    return ResponseEntity.ok( 
            analyticsService.getFinancialAnalytics(runId)
    );
}

@GetMapping("/dashboard")
public ResponseEntity<DashboardResponseDTO> getDashboard(
        @RequestParam(required = false) Long runId) {

    return ResponseEntity.ok(
            analyticsService.getDashboard(runId)
    );
}

}