package com.bankreconcile.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bankreconcile.dto.TransactionRequestDTO;
import com.bankreconcile.dto.TransactionResponseDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.service.TransactionService;

import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService, TransactionService transactionService_1) {
        this.transactionService = transactionService;

    }

//CREATE
    @PostMapping
    public ResponseEntity<TransactionResponseDTO> addTransaction(
           @Valid @RequestBody TransactionRequestDTO dto
    ) {

        TransactionResponseDTO reponse
                = transactionService.addTransaction(dto);

        return ResponseEntity.status(201)
                .body(reponse);
    }

//READ ALL
    @GetMapping
    public ResponseEntity<List<TransactionResponseDTO>> getAllTransactions() {
        return ResponseEntity.ok(
                transactionService.getAllTransactions());
    }

// READ BY ID
    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponseDTO> getTransactionById(
            @PathVariable Long id
    ) {
        TransactionResponseDTO dto
                = transactionService.getTransactionById(id);

        if (dto == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(dto);
    }

//READ BY Bank/Gateway
    @GetMapping("/search")
    public ResponseEntity<List<TransactionResponseDTO>>
            getByBankOrGateway(
                    @RequestParam TransactionSource source) {

        return ResponseEntity.ok(
                transactionService.getByBankOrGateway(source));
    }

//Find By Status
    @GetMapping("/status")
    public ResponseEntity<List<TransactionResponseDTO>>
            getByStatus(
                    @RequestParam TransactionStatus status) {

        return ResponseEntity.ok(
                transactionService.getByStatus(status));
    }

//Find By Amount Greater Than
    @GetMapping("/amount")
    public ResponseEntity<List<TransactionResponseDTO>> getByMinAmount(
            @RequestParam BigDecimal amount
    ) {
        return ResponseEntity.ok(
                transactionService.getByMinAmount(amount));

    }

    //Count Transactions
    @GetMapping("/count")
    public long countTransactions() {
        return transactionService.countTransactions();
    }

//UPDATE 
    @PutMapping("/{id}")
    public ResponseEntity<TransactionResponseDTO> updateTransaction(
            @PathVariable Long id,
            @Valid @RequestBody TransactionRequestDTO dto
    ) {
        TransactionResponseDTO updated = transactionService.updateTransaction(id, dto);

        if (updated == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(updated);
    }

//DELETE
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(
            @PathVariable Long id) {
            
            transactionService.deleteTransaction(id);
            return ResponseEntity.noContent().build();    
    }
}
