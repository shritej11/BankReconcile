package com.bankreconcile.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bankreconcile.dto.ImportHistoryResponseDTO;
import com.bankreconcile.dto.TransactionResponseDTO;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.exception.ImportNotFoundException;
import com.bankreconcile.mapper.TransactionMapper;
import com.bankreconcile.model.ImportHistory;
import com.bankreconcile.repository.ImportHistoryRepository;
import com.bankreconcile.repository.TransactionRepository;

@Service
@Transactional(readOnly = true)
public class ImportHistoryService {

    private final ImportHistoryRepository importHistoryRepository;

    private final TransactionRepository transactionRepository;

    public ImportHistoryService(
            ImportHistoryRepository importHistoryRepository,
            TransactionRepository transactionRepository) {

        this.importHistoryRepository = importHistoryRepository;
        this.transactionRepository = transactionRepository;
    }

    // GET ALL IMPORTS
    public List<ImportHistoryResponseDTO> getAllImports() {

        return importHistoryRepository.findAll()
                .stream()
                .map(this::toDTO)
                .toList();
    }

    // GET IMPORT BY ID
    public ImportHistoryResponseDTO getImportById(Long id) {

        return toDTO(findImportOrThrow(id));
    }

    // GET TRANSACTIONS BELONGING TO AN IMPORT
    public List<TransactionResponseDTO> getImportTransactions(Long id) {

        findImportOrThrow(id);

        return transactionRepository.findByImportHistory_Id(id)
                .stream()
                .map(TransactionMapper::toDTO)
                .toList();
    }

    // FILTER IMPORTS BY SOURCE
    public List<ImportHistoryResponseDTO> getImportsBySource(
            TransactionSource source) {

        return importHistoryRepository.findBySource(source)
                .stream()
                .map(this::toDTO)
                .toList();
    }

    private ImportHistory findImportOrThrow(Long id) {

        return importHistoryRepository.findById(id)
                .orElseThrow(() ->
                    new ImportNotFoundException(
                        "Import not found with ID: " + id));
    }

    private ImportHistoryResponseDTO toDTO(ImportHistory history) {

        return new ImportHistoryResponseDTO(
                history.getId(),
                history.getFileName(),
                history.getFileHash(),
                history.getSource(),
                history.getImportedRecords(),
                history.getTotalAmount(),
                history.getImportedAt()
        );
    }
}