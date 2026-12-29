package com.bankreconcile.service;

import static com.bankreconcile.enums.TransactionSource.*;
import static com.bankreconcile.enums.TransactionStatus.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bankreconcile.dto.TransactionRequestDTO;
import com.bankreconcile.dto.TransactionResponseDTO;
import com.bankreconcile.exception.TransactionNotFoundException;
import com.bankreconcile.model.Transaction;
import com.bankreconcile.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTests {
    @Mock TransactionRepository repository;
    @InjectMocks TransactionService service;

    private TransactionRequestDTO request() {
        var dto = new TransactionRequestDTO();
        dto.setReferenceId("ref");
        dto.setSource(BANK);
        dto.setAmount(new BigDecimal("12.34"));
        return dto;
    }

    private Transaction existing() {
        var row = new Transaction();
        row.setId(9L);
        row.setReferenceId("old");
        row.setAmount(BigDecimal.TEN);
        row.setSource(GATEWAY);
        row.setStatus(PENDING);
        return row;
    }

    @Test void newTransactionsStartPending() {
        when(repository.save(any())).thenAnswer(call -> {
            Transaction row = call.getArgument(0);
            row.setId(1L);
            return row;
        });
        var result = service.addTransaction(request());
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getStatus()).isEqualTo(PENDING);
        assertThat(result.getAmount()).isEqualByComparingTo("12.34");
    }

    @Test void readsExistingTransaction() {
        when(repository.findById(9L)).thenReturn(Optional.of(existing()));
        assertThat(service.getTransactionById(9L).getReferenceId()).isEqualTo("old");
    }

    @Test void missingTransactionFails() {
        assertThatThrownBy(() -> service.getTransactionById(77L))
                .isInstanceOf(TransactionNotFoundException.class).hasMessageContaining("77");
    }

    @Test void updatePreservesIdentity() {
        var original = existing();
        when(repository.findById(9L)).thenReturn(Optional.of(original));
        when(repository.save(original)).thenReturn(original);
        var updated = service.updateTransaction(9L, request());
        assertThat(updated.getId()).isEqualTo(9L);
        assertThat(updated.getSource()).isEqualTo(BANK);
        assertThat(updated.getReferenceId()).isEqualTo("ref");
        assertThat(updated.getAmount()).isEqualByComparingTo("12.34");
    }

    @Test void missingUpdateDoesNotInsert() {
        assertThatThrownBy(() -> service.updateTransaction(99L, request()))
                .isInstanceOf(TransactionNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test void deletesOnlySelectedRow() {
        var row = existing();
        when(repository.findById(9L)).thenReturn(Optional.of(row));
        service.deleteTransaction(9L);
        verify(repository).delete(row);
    }

    @Test void listAndCountReflectRepository() {
        when(repository.findAll()).thenReturn(List.of(existing()));
        when(repository.count()).thenReturn(1L);
        assertThat(service.getAllTransactions()).extracting(TransactionResponseDTO::getId).containsExactly(9L);
        assertThat(service.countTransactions()).isOne();
    }

    @Test void sourceAndStatusQueriesUseTheRequestedFilters() {
        when(repository.findBySource(GATEWAY)).thenReturn(List.of(existing()));
        when(repository.findByStatus(PENDING)).thenReturn(List.of(existing()));
        assertThat(service.getByBankOrGateway(GATEWAY)).extracting(TransactionResponseDTO::getSource)
                .containsExactly(GATEWAY);
        assertThat(service.getByStatus(PENDING)).extracting(TransactionResponseDTO::getStatus)
                .containsExactly(PENDING);
    }

    @Test void minimumAmountIncludesBoundary() {
        when(repository.findByAmountGreaterThanEqual(BigDecimal.TEN)).thenReturn(List.of(existing()));
        assertThat(service.getByMinAmount(BigDecimal.TEN)).extracting(TransactionResponseDTO::getAmount)
                .containsExactly(BigDecimal.TEN);
    }
}
