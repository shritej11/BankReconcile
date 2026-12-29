package com.bankreconcile;

import static com.bankreconcile.enums.TransactionSource.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import com.bankreconcile.exception.*;
import com.bankreconcile.service.ImportHistoryService;

class ImportTests extends PostgresTestSupport {
    @Autowired ImportHistoryService history;

    @Test void csvPreservesDecimalPrecisionAndLinksTransactions() {
        var id = upload(BANK, "A,0.10\nB,0.20");
        assertThat(history.getImportById(id).totalAmount()).isEqualByComparingTo("0.30");
        assertThat(history.getImportTransactions(id)).hasSize(2);
        assertThat(history.getImportsBySource(GATEWAY)).isEmpty();
        assertThat(history.getImportsBySource(BANK)).hasSize(1);
    }

    @Test void sameBytesAllowedOncePerSource() {
        upload(BANK, "a,1");
        assertThatThrownBy(() -> upload(BANK, "a,1")).isInstanceOf(DuplicateFileException.class);
        upload(GATEWAY, "a,1");
        assertThat(history.getAllImports()).hasSize(2);
    }

    @Test void overlapRejectsEntireImport() {
        upload(BANK, "a,1");
        assertThatThrownBy(() -> upload(BANK, "b,2\na,3")).isInstanceOf(DuplicateTransactionException.class);
        assertThat(history.getAllImports()).hasSize(1);
        assertThat(upload(BANK, "b,2")).isPositive();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a,0", "a,xyz", "a,1.234", ",2", "a,1\na,2", "a,1,extra"})
    void rejectsInvalidRowsWithoutPartialImport(String rows) {
        assertThatThrownBy(() -> upload(BANK, rows)).isInstanceOf(InvalidFileException.class);
        assertThat(history.getAllImports()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"wrong.csv", "unsupported.txt", "corrupt.xlsx"})
    void rejectsInvalidFileStructure(String name) {
        var file = new MockMultipartFile("file", name, null, "id,value\na,1".getBytes(UTF_8));
        assertThatThrownBy(() -> files.uploadFile(file, BANK)).isInstanceOf(InvalidFileException.class);
    }

    @Test void importsRealExcelIncludingBlankRowAndNumericCell() throws Exception {
        try (var book = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            var sheet = book.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("referenceId");
            header.createCell(1).setCellValue("amount");
            sheet.createRow(1);
            var row = sheet.createRow(2);
            row.createCell(0).setCellValue("  AB-001 ");
            row.createCell(1).setCellValue(19.95);
            book.write(bytes);
            var file = new MockMultipartFile("file", "ledger.XLSX", null, bytes.toByteArray());
            var result = files.uploadFile(file, GATEWAY);
            assertThat(result.getTotalAmount()).isEqualByComparingTo("19.95");
            assertThat(history.getImportTransactions(result.getImportId()))
                    .extracting(t -> t.getReferenceId()).containsExactly("AB-001");
        }
    }
}
