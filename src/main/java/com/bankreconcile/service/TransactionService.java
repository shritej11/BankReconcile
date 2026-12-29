package com.bankreconcile.service;

import com.bankreconcile.audit.Auditable;
import com.bankreconcile.enums.AuditAction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bankreconcile.dto.TransactionRequestDTO;
import com.bankreconcile.dto.TransactionResponseDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.exception.TransactionNotFoundException;
import com.bankreconcile.mapper.TransactionMapper;
import com.bankreconcile.model.Transaction;
import com.bankreconcile.repository.TransactionRepository;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    private Transaction findTransactionOrThrow(Long id) {

    return transactionRepository.findById(id)
            .orElseThrow(() ->
                new TransactionNotFoundException(
                    "Transaction not found with ID: " + id));
}

    //Create
    @Auditable(AuditAction.CREATE_TRANSACTION)
    public TransactionResponseDTO addTransaction(TransactionRequestDTO dto) {

        Transaction transaction = TransactionMapper.toEntity(dto);

        transaction.setStatus(TransactionStatus.PENDING);

        Transaction saved = transactionRepository.save(transaction);

        return TransactionMapper.toDTO(saved);
    }

    //ReadAll
    public List<TransactionResponseDTO> getAllTransactions() {
        List<Transaction> transactions = transactionRepository.findAll();
        List<TransactionResponseDTO> result = new ArrayList<>();

        for (Transaction t : transactions) {
            TransactionResponseDTO dto = TransactionMapper.toDTO(t);
            result.add(dto);
        }
        return result;
    }

    //ReadById
    public TransactionResponseDTO getTransactionById(Long id) {

            Transaction transaction = findTransactionOrThrow(id);
            return TransactionMapper.toDTO(transaction);
    }

    //GetBySearch
    @Transactional
    public List<TransactionResponseDTO> getByBankOrGateway(TransactionSource source) {
    return transactionRepository.findBySource(source)
            .stream()
            .map(TransactionMapper::toDTO)
            .toList();
    }

    @Transactional
public List<TransactionResponseDTO>
        getByStatus(TransactionStatus status) {

    return transactionRepository.findByStatus(status)
            .stream()
            .map(TransactionMapper::toDTO)
            .toList();
}

    @Transactional
    public List<TransactionResponseDTO> getByMinAmount(BigDecimal amount) {
         return transactionRepository
            .findByAmountGreaterThanEqual(amount)
            .stream()
            .map(TransactionMapper::toDTO)
            .toList();
    }

    @Transactional
    public long countTransactions() {
        return transactionRepository.count();
    }

    //Update
    @Transactional
    @Auditable(AuditAction.UPDATE_TRANSACTION)
    public TransactionResponseDTO updateTransaction(
            Long id, TransactionRequestDTO dto) {

        Transaction existing = findTransactionOrThrow(id);

        existing.setReferenceId(dto.getReferenceId());
        existing.setAmount(dto.getAmount());
        existing.setSource(dto.getSource());

        Transaction saved = transactionRepository
                .save(existing);

        return TransactionMapper.toDTO(saved);
    }

    //DELETE
    @Transactional
    @Auditable(AuditAction.DELETE_TRANSACTION)
    public void deleteTransaction(Long id) {
        Transaction transaction = findTransactionOrThrow(id);
        transactionRepository.delete(transaction);
    }

}
