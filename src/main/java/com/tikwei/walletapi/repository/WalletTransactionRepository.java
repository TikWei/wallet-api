package com.tikwei.walletapi.repository;

import com.tikwei.walletapi.model.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, UUID> {

    List<WalletTransaction> findTop20ByWalletUserIdOrderByCreatedAtDesc(Long userId);

    Optional<WalletTransaction> findByWalletUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
