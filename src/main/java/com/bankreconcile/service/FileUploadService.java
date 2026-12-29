package com.bankreconcile.service;

import com.bankreconcile.audit.Auditable;
import com.bankreconcile.enums.AuditAction;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.bankreconcile.dto.FileUploadResponseDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.exception.DuplicateFileException;
import com.bankreconcile.exception.DuplicateTransactionException;
import com.bankreconcile.exception.InvalidFileException;
import com.bankreconcile.model.ImportHistory;
import com.bankreconcile.model.Transaction;
import com.bankreconcile.repository.ImportHistoryRepository;
import com.bankreconcile.repository.TransactionRepository;
import com.bankreconcile.util.FileHashUtil;

import jakarta.transaction.Transactional;


@Service
public class FileUploadService {

    private final TransactionRepository transactionRepository;
    private final ImportHistoryRepository importHistoryRepository;

    public FileUploadService(
        TransactionRepository transactionRepository,
        ImportHistoryRepository importHistoryRepository) {

        this.transactionRepository = transactionRepository;
        this.importHistoryRepository = importHistoryRepository;

    }
    
    @Transactional
    @Auditable(AuditAction.FILE_UPLOAD)
    public FileUploadResponseDTO uploadFile(
        MultipartFile file,
        TransactionSource source) {

    // 1. Validate uploaded file
    validateFile(file);

    // 2. Calculate SHA-256 hash
    String fileHash = FileHashUtil.calculateHash(file);

    // 3. Detect duplicate file
    if (importHistoryRepository.existsByFileHashAndSource(
            fileHash, source)) {

        throw new DuplicateFileException(
                "This file has already been imported for source: "
                + source);
    }

    // 4. Detect file format
    String fileName = file.getOriginalFilename();

    String lowerCaseName =
            fileName.toLowerCase(Locale.ROOT);

    List<Transaction> transactions;

    if (lowerCaseName.endsWith(".csv")) {

        transactions = parseCsv(file, source);

    } else {

        transactions = parseExcel(file, source);
    }

    // 5. Check empty records
    if (transactions.isEmpty()) {

        throw new InvalidFileException(
                "File contains no transaction records");
    }

    // 6. Calculate total and detect duplicates
    Set<String> referenceIds = new HashSet<>();

    BigDecimal totalAmount = BigDecimal.ZERO;

    for (Transaction transaction : transactions) {

        if (!referenceIds.add(
                transaction.getReferenceId())) {

            throw new InvalidFileException(
                    "Duplicate reference ID in file: "
                    + transaction.getReferenceId());
        }

        totalAmount = totalAmount.add(
                transaction.getAmount());
    }

    // 7. Detect database duplicates
    List<Transaction> existingTransactions =
            transactionRepository
                .findBySourceAndReferenceIdIn(
                    source, referenceIds);

    if (!existingTransactions.isEmpty()) {

        List<String> duplicateIds = new ArrayList<>();

        for (Transaction t : existingTransactions) {

            duplicateIds.add(t.getReferenceId());
        }

        String duplicates =
                String.join(", ", duplicateIds);

        throw new DuplicateTransactionException(
                "Transactions already exist: " + duplicates);
    }

    // 8. Create import history
    ImportHistory importHistory = new ImportHistory(
            fileName,
            fileHash,
            source,
            transactions.size(),
            totalAmount
    );

    ImportHistory savedImport =
            importHistoryRepository.save(importHistory);

    // 9. Establish JPA relationship
    for (Transaction transaction : transactions) {

        transaction.setImportHistory(savedImport);

        savedImport.getTransactions().add(transaction);
    }

    // 10. Save transactions
    transactionRepository.saveAll(transactions);

    // 11. Return response
    return new FileUploadResponseDTO(
            savedImport.getId(),
            fileName,
            file.getSize(),
            source,
            transactions.size(),
            totalAmount,
            savedImport.getFileHash(),
            "Transactions imported successfully"
    );
}

    private void validateFile(MultipartFile file){

        
        if(file.isEmpty()){
            throw new InvalidFileException("Uploaded file cannot be empty.");
        }
        String fileName = file.getOriginalFilename();

        if(fileName == null ){
            throw new InvalidFileException("File Name is required.");
        }

        String lowerCaseName = fileName.toLowerCase(Locale.ROOT);

        if(!lowerCaseName.endsWith(".csv") && !lowerCaseName.endsWith(".xlsx")){
            throw new InvalidFileException("Only CSV and Excel(.xlsx) files are supported");
        }


        if(fileName.length() > 100){
            throw new InvalidFileException("File name is too long. Maximum allowed length is 100 characters.");
        }

    }


    private Transaction parseRecord(CSVRecord record, TransactionSource source){

        long recordNumber = record.getRecordNumber();

        if(!record.isConsistent()){
            throw new InvalidFileException("Invalid columns at record: " + recordNumber);
        }

       return createTransaction(
        record.get("referenceId"),
        record.get("amount"),
        source,
        recordNumber
    );
    }

    private Transaction createTransaction(
        String referenceId,
        String amountValue,
        TransactionSource source,
        long recordNumber) {

    if (referenceId == null ||
        referenceId.isBlank() ||
        referenceId.length() > 100) {

        throw new InvalidFileException(
                "Invalid reference ID at record: "
                + recordNumber);
    }

    BigDecimal amount;

    try {
        amount = new BigDecimal(amountValue);

    } catch (NumberFormatException e) {

        throw new InvalidFileException(
                "Invalid amount at record: "
                + recordNumber);
    }

    if (amount.signum() <= 0) {

        throw new InvalidFileException(
                "Amount must be positive at record: "
                + recordNumber);
    }

    if (amount.scale() > 2 ||
        (long) amount.precision() - amount.scale() > 17) {

        throw new InvalidFileException(
                "Invalid amount format at record: "
                + recordNumber);
    }

    Transaction transaction = new Transaction();

    transaction.setReferenceId(referenceId);
    transaction.setAmount(amount);
    transaction.setSource(source);
    transaction.setStatus(TransactionStatus.PENDING);

    return transaction;
}

    private List<Transaction> parseCsv(
        MultipartFile file,
        TransactionSource source) {

    List<Transaction> transactions = new ArrayList<>();

    CSVFormat format = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setTrim(true)
            .get();

    try (
        BufferedReader reader = new BufferedReader(
            new InputStreamReader(
                file.getInputStream(),
                StandardCharsets.UTF_8
            )
        );

        CSVParser csvParser = format.parse(reader)
    ) {

        List<String> headers = csvParser.getHeaderNames();

        if (headers.size() != 2 ||
            !headers.contains("referenceId") ||
            !headers.contains("amount")) {

            throw new InvalidFileException(
                "CSV must contain referenceId and amount columns");
        }

        for (CSVRecord record : csvParser) {

            transactions.add(
                    parseRecord(record, source));
        }

    } catch (IOException | UncheckedIOException |
             IllegalArgumentException e) {

        throw new InvalidFileException(
                "Invalid CSV format or unreadable file");
    }

    return transactions;
}


    private List<Transaction> parseExcel(
        MultipartFile file,
        TransactionSource source) {

    List<Transaction> transactions = new ArrayList<>();

    try (XSSFWorkbook workbook =
                 new XSSFWorkbook(file.getInputStream())) {

        if (workbook.getNumberOfSheets() != 1) {

            throw new InvalidFileException(
                    "Excel file must contain exactly one sheet");
        }

        Sheet sheet = workbook.getSheetAt(0);

        Row header = sheet.getRow(0);

        if (header == null ||
            header.getLastCellNum() != 2 ||
            !"referenceId".equals(readExcelCell(header.getCell(0))) ||
            !"amount".equals(readExcelCell(header.getCell(1)))) {

            throw new InvalidFileException(
                    "Excel must contain referenceId and amount columns");
        }

        for (int i = 1; i <= sheet.getLastRowNum(); i++) {

            Row row = sheet.getRow(i);

            if (row == null) {
                continue;
            }

            if (row.getLastCellNum() > 2) {

                throw new InvalidFileException(
                        "Invalid columns at Excel row: " + (i + 1));
            }

            String referenceId =
                    readExcelCell(row.getCell(0));

            String amountValue =
                    readExcelCell(row.getCell(1));

            if (referenceId.isBlank() &&
                amountValue.isBlank()) {

                continue;
            }

            Transaction transaction = createTransaction(
                    referenceId,
                    amountValue,
                    source,
                    i + 1
            );

            transactions.add(transaction);
        }

    } catch (InvalidFileException e) {

        throw e;

    } catch (IOException | RuntimeException e) {

        throw new InvalidFileException(
                "Invalid Excel format or unreadable file");
    }

    return transactions;
}

    private String readExcelCell(Cell cell) {

    if (cell == null ||
        cell.getCellType() == CellType.BLANK) {

        return "";
    }

    if (cell.getCellType() == CellType.STRING) {

        return cell.getStringCellValue().trim();
    }

    if (cell.getCellType() == CellType.NUMERIC) {

        if (DateUtil.isCellDateFormatted(cell)) {

            throw new InvalidFileException(
                    "Date cells are not supported");
        }

        return ((XSSFCell) cell).getRawValue();
    }

    throw new InvalidFileException(
            "Unsupported Excel cell type");
}


}


