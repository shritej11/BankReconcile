package com.bankreconcile.report;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.bankreconcile.enums.*;
import com.bankreconcile.model.AuditLog;
import com.bankreconcile.report.Report.*;

@Service
public class ReportQuery {
    private final NamedParameterJdbcTemplate db;
    private static final int LIMIT = 5000;

    public ReportQuery(NamedParameterJdbcTemplate db) { this.db = db; }

    private record Layout(String sql, String date, String status, Class<? extends Enum<?>> states,
                          List<String> columns, List<Integer> money) {}

    private Layout layout(Kind kind) {
        return switch (kind) {
            case TRANSACTIONS -> new Layout("""
                SELECT t.id, t.reference_id, t.source, t.amount, t.status, i.id, i.imported_at
                FROM transactions t LEFT JOIN import_history i ON t.import_id=i.id
                """, "i.imported_at", "t.status", TransactionStatus.class,
                List.of("ID","Reference","Source","Amount","Status","Import","Imported UTC"), List.of(3));
            case RECONCILIATION -> new Layout("""
                SELECT r.run_id, u.executed_at, r.reference_id, r.bank_amount, r.gateway_amount,
                       r.difference, r.status
                FROM reconciliation_results r JOIN reconciliation_runs u ON u.id=r.run_id
                """, "u.executed_at", "r.status", TransactionStatus.class,
                List.of("Run","Executed UTC","Reference","Bank","Gateway","Difference","Status"), List.of(3,4,5));
            case DISPUTES -> new Layout("""
                SELECT d.id, r.run_id, r.reference_id, r.difference, d.status, d.created_at,
                       d.raised_by, d.reason, d.resolved_by, d.resolved_at, d.resolution_remarks
                FROM disputes d JOIN reconciliation_results r ON r.id=d.reconciliation_result_id
                """, "d.created_at", "d.status", DisputeStatus.class,
                List.of("ID","Run","Reference","Difference","Status","Opened UTC","Raised by","Reason",
                        "Closed by","Closed UTC","Remarks"), List.of(3));
            case AUDIT -> new Layout("""
                SELECT a.id, a.occurred_at, a.username, a.action, a.resource_id, a.report, a.status, a.failure_type
                FROM audit_logs a
                """, "a.occurred_at", "a.status", AuditLog.Status.class,
                List.of("ID","Time UTC","Username","Action","Resource","Report","Status","Failure"), List.of());
        };
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER') or (hasRole('ANALYST') and #kind.name() != 'AUDIT')")
    public Report load(Kind kind, Filter f) {
        Layout layout = layout(kind);
        var params = new LinkedHashMap<String,Object>();
        var labels = new ArrayList<String>();
        StringBuilder sql = new StringBuilder(layout.sql()).append(" WHERE true");
        if (f.from()!=null && f.to()!=null && f.from().isAfter(f.to())) throw invalid("Check the date range.");
        if (f.from()!=null) {
            sql.append(" AND ").append(layout.date()).append(" >= :start");
            params.put("start", Timestamp.from(f.from().atStartOfDay(ZoneOffset.UTC).toInstant()));
            labels.add("From " + f.from());
        }
        if (f.to()!=null) {
            sql.append(" AND ").append(layout.date()).append(" < :end");
            params.put("end", Timestamp.from(f.to().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
            labels.add("Through " + f.to());
        }
        if (f.source()!=null) {
            if (kind!=Kind.TRANSACTIONS) throw invalid("Source applies to transactions only.");
            sql.append(" AND t.source = :source");
            params.put("source", f.source().name());
            labels.add("Source " + f.source());
        }
        if (f.runId()!=null) {
            if (f.runId()<1 || (kind!=Kind.RECONCILIATION && kind!=Kind.DISPUTES)) throw invalid("Invalid run.");
            sql.append(" AND r.run_id = :run");
            params.put("run", f.runId());
            labels.add("Run #" + f.runId());
        }
        if (f.status()!=null && !f.status().isBlank()) {
            if (Arrays.stream(layout.states().getEnumConstants()).noneMatch(s -> s.name().equals(f.status())))
                throw invalid("Invalid report status.");
            sql.append(" AND ").append(layout.status()).append(" = :status");
            params.put("status", f.status());
            labels.add("Status " + f.status());
        }
        sql.append(" ORDER BY ").append(layout.date()).append(" DESC NULLS LAST, 1 DESC");
        if (kind==Kind.RECONCILIATION) sql.append(", r.id ASC");
        sql.append(" LIMIT ").append(LIMIT+1);

        var rows = db.query(sql.toString(), params, (rs, index) -> {
            List<String> row = new ArrayList<>();
            for (int i=1; i<=layout.columns().size(); i++) {
                row.add(switch (rs.getObject(i)) {
                    case null -> "";
                    case Timestamp ts -> ts.toInstant().toString();
                    case BigDecimal value -> value.toPlainString();
                    default -> rs.getString(i);
                });
            }
            return row;
        });
        if (rows.size()>LIMIT) throw invalid("More than 5,000 rows. Narrow the filters to export the complete report.");
        Map<String,String> totals = new LinkedHashMap<>();
        for (int i : layout.money()) {
            BigDecimal sum = rows.stream().map(r -> r.get(i)).filter(v -> !v.isEmpty())
                    .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
            totals.put(layout.columns().get(i), sum.setScale(2).toPlainString());
        }
        return new Report(kind, labels.isEmpty() ? "All records" : String.join(" | ", labels),
                layout.columns(), layout.money(), rows, rows.size(), totals);
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
