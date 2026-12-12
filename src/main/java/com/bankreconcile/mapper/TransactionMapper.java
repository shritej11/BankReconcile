package com.bankreconcile.mapper;

import com.bankreconcile.dto.TransactionRequestDTO;
import com.bankreconcile.dto.TransactionResponseDTO;
import com.bankreconcile.model.Transaction;

public class TransactionMapper {
    public static Transaction toEntity(TransactionRequestDTO dto){
        Transaction t = new Transaction();

        t.setReferenceId(dto.getReferenceId());
        t.setAmount(dto.getAmount());
        t.setSource(dto.getSource());

        return t;
    }

    public static TransactionResponseDTO toDTO(Transaction transaction){
        return new TransactionResponseDTO(
            transaction.getId(),
            transaction.getReferenceId(),
            transaction.getAmount(),
            transaction.getSource(),
            transaction.getStatus()
        );
    }

}
