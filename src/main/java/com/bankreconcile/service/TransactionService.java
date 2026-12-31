package com.bankreconcile.service;

import com.bankreconcile.audit.Auditable;
import com.bankreconcile.enums.AuditAction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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

    public record TransactionPage(List<TransactionResponseDTO> content, int totalPages,
                                  long totalElements, long unfilteredCount) {}

    @Transactional(readOnly=true)
    public TransactionPage page(int page, int size, Long importId, TransactionSource source,
            TransactionStatus status, BigDecimal minimum, BigDecimal maximum, String search, String sort) {
        if (page<0 || size<1 || size>100 || (long)page*size>Integer.MAX_VALUE || search.length()>255
                || (minimum!=null && maximum!=null && minimum.compareTo(maximum)>0))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid transaction filters.");
        Sort order = switch(sort) {
            case "reference" -> Sort.by("referenceId");
            case "low" -> Sort.by("amount");
            case "high" -> Sort.by("amount").descending();
            case "default" -> Sort.unsorted();
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unknown sort order.");
        };
        var paging = PageRequest.of(page,size,order.and(Sort.by("id").descending()));
        var result = transactionRepository.findAll((root,query,cb) -> {
            var rules = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (importId!=null) rules.add(cb.equal(root.get("importHistory").get("id"),importId));
            if (source!=null) rules.add(cb.equal(root.get("source"),source));
            if (status!=null) rules.add(cb.equal(root.get("status"),status));
            if (minimum!=null) rules.add(cb.greaterThanOrEqualTo(root.get("amount"),minimum));
            if (maximum!=null) rules.add(cb.lessThanOrEqualTo(root.get("amount"),maximum));
            if (!search.isBlank()) rules.add(cb.gt(cb.locate(cb.lower(root.get("referenceId")),
                    search.trim().toLowerCase(java.util.Locale.ROOT)),0));
            return cb.and(rules.toArray(jakarta.persistence.criteria.Predicate[]::new));
        },paging);
        boolean filtered = source!=null || status!=null || minimum!=null || maximum!=null || !search.isBlank();
        long total = !filtered ? result.getTotalElements() : importId==null
                ? transactionRepository.count() : transactionRepository.countByImportHistory_Id(importId);
        return new TransactionPage(result.map(TransactionMapper::toDTO).getContent(),
                result.getTotalPages(), result.getTotalElements(), total);
    }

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
