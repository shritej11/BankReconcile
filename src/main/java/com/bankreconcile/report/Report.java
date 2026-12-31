package com.bankreconcile.report;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import com.bankreconcile.enums.TransactionSource;

public record Report(Kind kind, String filters, List<String> columns, List<Integer> money,
                     List<List<String>> rows, int count, Map<String, String> totals) {
    public enum Kind { TRANSACTIONS, RECONCILIATION, DISPUTES, AUDIT }

    public record Filter(LocalDate from, LocalDate to, TransactionSource source,
                         String status, Long runId) {}

    public Report preview() {
        return new Report(kind, filters, columns, money, rows.subList(0, Math.min(20, count)), count, totals);
    }
}
