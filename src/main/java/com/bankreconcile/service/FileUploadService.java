package com.bankreconcile.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.bankreconcile.dto.FileUploadResponseDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.exception.InvalidFileException;
import com.bankreconcile.model.Transaction;
import com.bankreconcile.repository.TransactionRepository;

import jakarta.transaction.Transactional;

@Service
public class FileUploadService {

    private final TransactionRepository transactionRepository;

    public FileUploadService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }
    
    @Transactional
    public FileUploadResponseDTO uploadFile(MultipartFile file, TransactionSource source){


        validateFile(file);

        List<Transaction> transactions = new ArrayList<>();

        CSVFormat format = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setTrim(true)
            .get();

        try(
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    file.getInputStream(),
                    StandardCharsets.UTF_8
                )
            );
            CSVParser csvParser = format.parse(reader)
        ){

            List<String> headers = csvParser.getHeaderNames();
            if(headers.size() != 2 || !headers.contains("referenceId") || !headers.contains("amount")){
                throw new InvalidFileException("CSV must contain referenceId and amount columns");
            }

            for(CSVRecord record : csvParser){
                Transaction transaction = parseRecord(record, source);
                transactions.add(transaction);
            }

        }catch(IOException | UncheckedIOException | IllegalArgumentException e){
            throw new InvalidFileException("Invalid CSV format or unreadable file");

        }

        if(transactions.isEmpty()){
            throw new InvalidFileException("CSV contains no transaction records");
        }

        transactionRepository.saveAll(transactions);

        return new FileUploadResponseDTO(
            file.getOriginalFilename(),
            file.getSize(),
            source,
            transactions.size(),
            "Transactions imported successfully"
        );

    }

    private void validateFile(MultipartFile file){

        
        if(file.isEmpty()){
            throw new InvalidFileException("Uploaded file cannot be empty.");
        }
        String fileName = file.getOriginalFilename();
        if(fileName == null || !fileName.toLowerCase().endsWith(".csv")){
            throw new InvalidFileException("Only CSV files are supported for upload.");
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

        String referenceId = record.get("referenceId");

        if(referenceId.isBlank()){
            throw new InvalidFileException("Invalid reference ID at record: " + recordNumber);
        }

        BigDecimal amount;

        try{
            amount = new BigDecimal(record.get("amount"));

        }catch(NumberFormatException e){
            throw new InvalidFileException("Invalid amount at record: " + recordNumber);
        }

        if(amount.signum() <= 0){
            throw new InvalidFileException("Amount must be positive at record: " + recordNumber);
        }

        if(amount.scale() > 2){
            throw new InvalidFileException("Amount cannot have more than two decimal places at record: " + recordNumber);
        }

        Transaction transaction = new Transaction();
        transaction.setReferenceId(referenceId);
        transaction.setAmount(amount);
        transaction.setSource(source);
        transaction.setStatus(TransactionStatus.PENDING);

        return transaction;

    }

}


