package com.bankreconcile.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bankreconcile.dto.ReconciliationRequestDTO;
import com.bankreconcile.dto.ReconciliationResponseDTO;
import com.bankreconcile.dto.ReconciliationResultDTO;

import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;

import com.bankreconcile.exception.ImportNotFoundException;
import com.bankreconcile.exception.InvalidReconciliationException;

import com.bankreconcile.model.ImportHistory;
import com.bankreconcile.model.Transaction;

import com.bankreconcile.repository.ImportHistoryRepository;
import com.bankreconcile.repository.TransactionRepository;

@Service
public class ReconciliationService {

    private final TransactionRepository transactionRepository;

    private final ImportHistoryRepository importHistoryRepository;

    public ReconciliationService(
            TransactionRepository transactionRepository,
            ImportHistoryRepository importHistoryRepository) {

        this.transactionRepository = transactionRepository;
        this.importHistoryRepository = importHistoryRepository;
    }

    @Transactional
    public ReconciliationResponseDTO reconcile(
            ReconciliationRequestDTO dto) {

        // STEP 1: Retrieve imports

        ImportHistory bankImport = findImport(dto.bankImportId());

        ImportHistory gatewayImport = findImport(
                dto.gatewayImportId());

        // STEP 2: Validate sources

        if (bankImport.getSource() != TransactionSource.BANK) {

            throw new InvalidReconciliationException(
                    "Selected bank import must have BANK source");
        }

        if (gatewayImport.getSource()
                != TransactionSource.GATEWAY) {

            throw new InvalidReconciliationException(
                    "Selected gateway import must have GATEWAY source");
        }

        // STEP 3: Retrieve transactions

        List<Transaction> bankTransactions =
                transactionRepository.findByImportHistory_Id(
                        bankImport.getId());

        List<Transaction> gatewayTransactions =
                transactionRepository.findByImportHistory_Id(
                        gatewayImport.getId());

        if (bankTransactions.isEmpty()
                || gatewayTransactions.isEmpty()) {

            throw new InvalidReconciliationException(
                    "Both imports must contain linked transactions");
        }

        // STEP 4: Create HashMaps

        Map<String, Transaction> bankMap =
                createTransactionMap(bankTransactions);

        Map<String, Transaction> gatewayMap =
                createTransactionMap(gatewayTransactions);

        // STEP 5: Collect unique reference IDs

        Set<String> allReferenceIds = new HashSet<>();

        allReferenceIds.addAll(bankMap.keySet());

        allReferenceIds.addAll(gatewayMap.keySet());

        // STEP 6: Initialize counters

        int matched = 0;
        int amountMismatch = 0;
        int missingInBank = 0;
        int missingInGateway = 0;

        BigDecimal totalBankAmount = BigDecimal.ZERO;

        BigDecimal totalGatewayAmount = BigDecimal.ZERO;

        List<ReconciliationResultDTO> results =
                new ArrayList<>();

        // STEP 7: Reconciliation algorithm

        for (String referenceId : allReferenceIds) {

            Transaction bank = bankMap.get(referenceId);

            Transaction gateway = gatewayMap.get(referenceId);

            TransactionStatus status;

            BigDecimal bankAmount = bank != null
                    ? bank.getAmount()
                    : BigDecimal.ZERO;

            BigDecimal gatewayAmount = gateway != null
                    ? gateway.getAmount()
                    : BigDecimal.ZERO;

            totalBankAmount =
                    totalBankAmount.add(bankAmount);

            totalGatewayAmount =
                    totalGatewayAmount.add(gatewayAmount);

            // CASE 1: Missing in bank

            if (bank == null) {

                status = TransactionStatus.MISSING_IN_BANK;

                missingInBank++;

            // CASE 2: Missing in gateway

            } else if (gateway == null) {

                status = TransactionStatus.MISSING_IN_GATEWAY;

                missingInGateway++;

            // CASE 3: Matched

            } else if (bankAmount.compareTo(gatewayAmount) == 0) {

                status = TransactionStatus.MATCHED;

                matched++;

            // CASE 4: Amount mismatch

            } else {

                status = TransactionStatus.AMOUNT_MISMATCH;

                amountMismatch++;
            }

            // STEP 8: Update transaction statuses

            if (bank != null) {
                bank.setStatus(status);
            }

            if (gateway != null) {
                gateway.setStatus(status);
            }

            // STEP 9: Calculate amount difference

            BigDecimal difference =
                    bankAmount.subtract(gatewayAmount);

            // STEP 10: Create result DTO

            ReconciliationResultDTO result =
                    new ReconciliationResultDTO(

                        referenceId,

                        bank != null ? bank.getId() : null,

                        gateway != null ? gateway.getId() : null,

                        bank != null ? bankAmount : null,

                        gateway != null ? gatewayAmount : null,

                        difference,

                        status
                    );

            results.add(result);
        }

        // STEP 11: Return reconciliation summary

        return new ReconciliationResponseDTO(

                bankImport.getId(),

                gatewayImport.getId(),

                allReferenceIds.size(),

                matched,

                amountMismatch,

                missingInBank,

                missingInGateway,

                totalBankAmount,

                totalGatewayAmount,

                totalBankAmount.subtract(totalGatewayAmount),

                results
        );
    }

    private ImportHistory findImport(Long id) {

        return importHistoryRepository.findById(id)
                .orElseThrow(() ->
                    new ImportNotFoundException(
                        "Import not found with ID: " + id));
    }

    private Map<String, Transaction> createTransactionMap(
            List<Transaction> transactions) {

        Map<String, Transaction> map = new HashMap<>();

        for (Transaction transaction : transactions) {

            Transaction previous = map.putIfAbsent(
                    transaction.getReferenceId(),
                    transaction);

            if (previous != null) {

                throw new InvalidReconciliationException(
                        "Duplicate transaction reference: "
                        + transaction.getReferenceId());
            }
        }

        return map;
    }
}