package com.bankreconcile.report;

import java.awt.Color;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class ReportWriter {
    private ReportWriter() {}

    static byte[] write(Report report, ReportController.Format format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        switch (format) {
            case CSV -> csv(report, out);
            case XLSX -> excel(report, out);
            case PDF -> pdf(report, out);
        }
        return out.toByteArray();
    }

    private static void csv(Report report, OutputStream out) throws IOException {
        try (var csv = new CSVPrinter(new OutputStreamWriter(out, StandardCharsets.UTF_8), CSVFormat.DEFAULT)) {
            csv.printRecord(report.columns());
            for (var row : report.rows()) {
                for (int i = 0; i < row.size(); i++) {
                    String value = row.get(i);
                    // Neutralize spreadsheet formulas in user text, preserving signed numeric amounts.
                    if (!report.money().contains(i) && value.matches("(?s)^[\\s\\p{Z}\\uFEFF]*[=+@-].*"))
                        value = "'" + value;
                    csv.print(value);
                }
                csv.println();
            }
        }
    }

    private static void excel(Report report, OutputStream out) throws IOException {
        try (var book = new XSSFWorkbook()) {
            var heading = book.createCellStyle();
            var font = book.createFont();
            font.setColor(IndexedColors.WHITE.getIndex());
            font.setBold(true);
            heading.setFont(font);
            heading.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
            heading.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            var money = book.createCellStyle();
            money.setDataFormat(book.createDataFormat().getFormat("#,##0.00;[Red](#,##0.00);0.00"));
            var summary = book.createSheet("Summary");
            summary.setColumnWidth(0, 26*256);
            summary.setColumnWidth(1, 85*256);
            header(summary, List.of("BankReconcile", report.kind().name()), heading);
            pair(summary, "Generated (UTC)", Instant.now().toString());
            pair(summary, "Filters", report.filters());
            pair(summary, "Records", "").setCellValue(report.count());
            report.totals().forEach((key,value) -> number(pair(summary, "Total " + key, ""), value, money));

            var data = book.createSheet("Records");
            header(data, report.columns(), heading);
            data.createFreezePane(0, 1);
            data.setAutoFilter(new CellRangeAddress(0, report.count(), 0, report.columns().size()-1));
            var text = book.createCellStyle();
            text.setWrapText(true);
            text.setVerticalAlignment(VerticalAlignment.TOP);
            for (int i=0; i<report.columns().size(); i++) {
                String name = report.columns().get(i);
                int width = switch (name) {
                    case "Reason", "Remarks", "Report" -> 52;
                    case "Reference", "Action", "Failure" -> 32;
                    case "ID", "Run", "Import" -> 14;
                    default -> name.contains("UTC") ? 33 : 25;
                };
                data.setColumnWidth(i, width*256);
            }
            for (var values : report.rows()) {
                Row row = data.createRow(data.getLastRowNum()+1);
                for (int i=0; i<values.size(); i++) {
                    Cell cell = row.createCell(i);
                    String value = values.get(i);
                    if (report.money().contains(i) && !value.isEmpty()) number(cell, value, money);
                    else {
                        cell.setCellStyle(text);
                        cell.setCellValue(value);
                    }
                }
            }
            book.write(out);
        }
    }

    private static void header(Sheet sheet, List<String> labels, CellStyle style) {
        Row row = sheet.createRow(0);
        row.setHeightInPoints(23);
        for (int i=0; i<labels.size(); i++) {
            Cell cell = row.createCell(i);
            cell.setCellStyle(style);
            cell.setCellValue(labels.get(i));
        }
    }

    private static Cell pair(Sheet sheet, String key, String value) {
        Row row = sheet.createRow(sheet.getLastRowNum()+1);
        row.createCell(0).setCellValue(key);
        Cell cell = row.createCell(1);
        cell.setCellValue(value);
        return cell;
    }

    private static void number(Cell cell, String value, CellStyle style) {
        BigDecimal decimal = new BigDecimal(value);
        // Excel retains only 15 significant digits.
        if (decimal.precision()>15) cell.setCellValue(value);
        else {
            cell.setCellValue(decimal.doubleValue());
            cell.setCellStyle(style);
        }
    }

    private static final Color INK = new Color(29, 47, 56);
    private static final Color GREEN = new Color(5, 101, 75);

    private static void pdf(Report report, OutputStream out) throws IOException {
        BaseFont face = BaseFont.createFont("font-fallback/LiberationSans-Regular.ttf",
                BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        // Avoid producing a financial document with silently missing characters.
        for (var row : report.rows()) for (String value : row) {
            if (value.codePoints().anyMatch(c -> !Character.isWhitespace(c) && !face.charExists(c)))
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Some characters cannot be printed in PDF. Choose Excel or CSV to preserve them.");
        }
        var doc = new Document(PageSize.A4.rotate(), 30, 30, 32, 32);
        PdfWriter.getInstance(doc, out);
        doc.open();
        var normal = new Font(face, 9, Font.NORMAL, INK);
        var title = new Font(face, 19, Font.BOLD, GREEN);
        var head = new Font(face, 8, Font.BOLD, Color.WHITE);
        var body = new Font(face, 8, Font.NORMAL, INK);
        doc.add(new Paragraph("BankReconcile   /   " + report.kind().name().toLowerCase(Locale.ROOT), title));
        doc.add(new Paragraph(report.filters() + "     |     Generated " + Instant.now(), normal));
        String totals = report.totals().entrySet().stream()
                .map(e -> e.getKey() + "   " + String.format(Locale.US, "%,.2f", new BigDecimal(e.getValue())))
                .collect(Collectors.joining("       "));
        doc.add(new Paragraph(report.count() + " records       " + totals, new Font(face, 11, Font.BOLD, INK)));
        var table = new PdfPTable(report.columns().size());
        table.setWidthPercentage(100);
        table.setSpacingBefore(16);
        table.setSplitLate(false);
        float[] widths = new float[report.columns().size()];
        for (int i=0; i<widths.length; i++) {
            widths[i] = switch(report.columns().get(i)) {
                case "ID", "Run", "Import" -> 0.55f;
                case "Reason", "Remarks", "Report" -> 2f;
                case "Status", "Reference", "Action" -> 1.5f;
                default -> 1.15f;
            };
        }
        table.setWidths(widths);
        addLine(table, report.columns(), report.money(), head, GREEN);
        table.setHeaderRows(1);
        int index = 0;
        for (var row : report.rows()) {
            addLine(table, row, report.money(), body, index++%2==0 ? new Color(239,245,243) : Color.WHITE);
        }
        doc.add(table);
        doc.close();
    }

    private static void addLine(PdfPTable table, List<String> row, List<Integer> numbers, Font font, Color bg) {
        for (int i=0; i<row.size(); i++) {
            var cell = new PdfPCell(new Phrase(row.get(i), font));
            cell.setPadding(6);
            cell.setBorder(0);
            cell.setBackgroundColor(bg);
            if (numbers.contains(i)) cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            table.addCell(cell);
        }
    }
}
