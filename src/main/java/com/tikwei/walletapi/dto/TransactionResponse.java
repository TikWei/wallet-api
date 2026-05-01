package com.tikwei.walletapi.dto;

import com.tikwei.walletapi.model.WalletTransaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        String type,
        String status,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String currency,
        String reference,
        String idempotencyKey,
        Long counterpartyWalletId,
        Instant createdAt
) {
    public static TransactionResponse from(WalletTransaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getType().name(),
                transaction.getStatus().name(),
                transaction.getAmount(),
                transaction.getBalanceAfter(),
                transaction.getCurrency(),
                transaction.getReference(),
                transaction.getIdempotencyKey(),
                transaction.getCounterpartyWalletId(),
                transaction.getCreatedAt()
        );
    }
}
