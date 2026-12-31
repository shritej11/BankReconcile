package com.bankreconcile.report;

import java.io.IOException;
import java.security.Principal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.bankreconcile.model.AuditLog;
import com.bankreconcile.report.Report.*;
import com.bankreconcile.service.AuditLogService;

@RestController
@RequestMapping("/api/reports/{kind}")
public class ReportController {
    public enum Format {
        CSV("text/csv;charset=UTF-8"),
        PDF("application/pdf"),
        XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        final String mime;
        Format(String mime) { this.mime = mime; }
    }

    private final ReportQuery query;
    private final AuditLogService audit;

    public ReportController(ReportQuery query, AuditLogService audit) {
        this.query = query;
        this.audit = audit;
    }

    @GetMapping("/preview")
    public Report preview(@PathVariable Kind kind, @ModelAttribute Filter filter) {
        return query.load(kind, filter).preview();
    }

    @GetMapping("/download/{format}")
    public ResponseEntity<byte[]> download(@PathVariable Kind kind, @PathVariable Format format,
            @ModelAttribute Filter filter, Principal principal) throws IOException {
        String name = "bankreconcile-" + kind.name().toLowerCase(Locale.ROOT) + "-"
                + LocalDate.now(ZoneOffset.UTC) + "." + format.name().toLowerCase(Locale.ROOT);
        Report report;
        byte[] bytes;
        try {
            report = query.load(kind, filter);
            bytes = ReportWriter.write(report, format);
        } catch (RuntimeException | IOException ex) {
            audit.record(AuditLog.export(principal.getName(), filter.runId(), name, ex.getClass().getSimpleName()));
            throw ex;
        }
        audit.record(AuditLog.export(principal.getName(), filter.runId(), name + " | " + report.filters(), null));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(format.mime))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(bytes);
    }
}
