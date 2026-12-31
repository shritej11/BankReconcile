package com.bankreconcile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.bankreconcile.dto.*;
import com.bankreconcile.enums.*;
import com.bankreconcile.service.DisputeService;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class ReportTests extends PostgresTestSupport {
    @Autowired MockMvc mvc;
    @Autowired DisputeService disputes;

    private String bearer(String name) {
        return "Bearer " + auth.login(new LoginRequestDTO(name, "passwordForTests")).token();
    }

    @Test void previewMatchesRunAndDateWithExactTotals() throws Exception {
        var run = reconcile();
        var date = LocalDate.now(ZoneOffset.UTC);
        String admin = bearer("testadmin");
        String url = "/api/reports/RECONCILIATION/preview?runId=" + run.runId();
        mvc.perform(get(url + "&from=" + date + "&to=" + date + "&status=AMOUNT_MISMATCH")
                .header(AUTHORIZATION,admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1)).andExpect(jsonPath("$.totals.Bank").value("20.00"))
                .andExpect(jsonPath("$.totals.Difference").value("5.00"));
        mvc.perform(get(url + "&from=" + date.plusDays(1)).header(AUTHORIZATION,admin))
                .andExpect(jsonPath("$.count").value(0));
        mvc.perform(get(url + "&from=2025-05-06&to=2025-05-05").header(AUTHORIZATION,admin))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url + "&status=OPEN").header(AUTHORIZATION,admin)).andExpect(status().isBadRequest());
    }

    @Test void spreadsheetHasSummaryAndEveryFilteredRecord() throws Exception {
        StringBuilder csv = new StringBuilder();
        for (int i=0;i<25;i++) csv.append("row").append(i).append(",12.30\n");
        upload(TransactionSource.BANK, csv.toString());
        String admin = bearer("testadmin");
        String base = "/api/reports/TRANSACTIONS/";
        mvc.perform(get(base+"preview?source=BANK").header(AUTHORIZATION,admin))
                .andExpect(jsonPath("$.count").value(25)).andExpect(jsonPath("$.rows.length()").value(20));
        byte[] bytes = mvc.perform(get(base+"download/XLSX?source=BANK").header(AUTHORIZATION,admin))
                .andExpect(status().isOk()).andExpect(header().exists(CONTENT_DISPOSITION))
                .andReturn().getResponse().getContentAsByteArray();
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(book.getSheet("Records").getLastRowNum()).isEqualTo(25);
            assertThat(book.getSheet("Summary").getRow(4).getCell(1).getNumericCellValue()).isEqualTo(307.5);
            assertThat(book.getSheet("Records").getRow(1).getCell(3).getNumericCellValue()).isEqualTo(12.3);
        }
    }

    @Test void disputeCsvEscapesFormulasAndLogsOnlyFilters() throws Exception {
        var run = reconcile();
        var result = run.results().stream().filter(r->r.status()==TransactionStatus.AMOUNT_MISMATCH).findFirst().orElseThrow();
        disputes.createDispute(new CreateDisputeRequestDTO(result.id(),"=SUM(1+2)"), "reviewer");
        String admin = bearer("testadmin");
        var response = mvc.perform(get("/api/reports/DISPUTES/download/CSV?status=OPEN&runId="+run.runId())
                .header(AUTHORIZATION,admin)).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(response.getContentAsString()).contains("'=SUM(1+2)", "reviewer");
        mvc.perform(get("/api/audit-logs?action=EXPORT_REPORT").header(AUTHORIZATION,admin))
                .andExpect(jsonPath("$.content[0].username").value("testadmin"))
                .andExpect(jsonPath("$.content[0].resourceId").value(run.runId()))
                .andExpect(jsonPath("$.content[0].report").value(org.hamcrest.Matchers.containsString("disputes-")));
    }

    @Test void analystCanReadPdfButCannotDownloadAuditData() throws Exception {
        auth.register(new RegisterRequestDTO("analyst","passwordForTests"));
        String analyst = bearer("analyst");
        reconcile();
        mvc.perform(get("/api/reports/TRANSACTIONS/download/CSV")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/reports/AUDIT/preview").header(AUTHORIZATION,analyst)).andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/AUDIT/download/CSV").header(AUTHORIZATION,analyst)).andExpect(status().isForbidden());
        byte[] bytes = mvc.perform(get("/api/reports/RECONCILIATION/download/PDF").header(AUTHORIZATION,analyst))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        var reader = new PdfReader(bytes);
        try {
            assertThat(new PdfTextExtractor(reader).getTextFromPage(1)).contains("BankReconcile","4 records","diff","60.00");
        } finally { reader.close(); }
        mvc.perform(get("/api/reports/AUDIT/download/CSV").header(AUTHORIZATION,bearer("testadmin")))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("EXPORT_REPORT")));
    }
}
