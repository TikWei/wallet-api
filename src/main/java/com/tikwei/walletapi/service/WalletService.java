package com.tikwei.walletapi.service;

import com.tikwei.walletapi.dto.MoneyRequest;
import com.tikwei.walletapi.dto.TransactionResponse;
import com.tikwei.walletapi.dto.TransferRequest;
import com.tikwei.walletapi.dto.WalletResponse;
import com.tikwei.walletapi.exception.BusinessException;
import com.tikwei.walletapi.exception.ErrorCode;
import com.tikwei.walletapi.model.TransactionType;
import com.tikwei.walletapi.model.Wallet;
import com.tikwei.walletapi.model.WalletTransaction;
import com.tikwei.walletapi.repository.WalletRepository;
import com.tikwei.walletapi.repository.WalletTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    public WalletService(
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository
    ) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
        return WalletResponse.from(wallet);
    }

    @Transactional
    public TransactionResponse deposit(Long userId, MoneyRequest request) {
        String idempotencyKey = normalizeIdempotencyKey(request.idempotencyKey());
        TransactionResponse replayed = replayIfPresent(userId, idempotencyKey);
        if (replayed != null) {
            return replayed;
        }

        Wallet wallet = lockWallet(userId);
        BigDecimal amount = normalizeMoney(request.amount());
        wallet.credit(amount);
        WalletTransaction transaction = new WalletTransaction(
                wallet,
                TransactionType.DEPOSIT,
                amount,
                reference("DEP"),
                idempotencyKey,
                null
        );
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    @Transactional
    public TransactionResponse withdraw(Long userId, MoneyRequest request) {
        String idempotencyKey = normalizeIdempotencyKey(request.idempotencyKey());
        TransactionResponse replayed = replayIfPresent(userId, idempotencyKey);
        if (replayed != null) {
            return replayed;
        }

        Wallet wallet = lockWallet(userId);
        BigDecimal amount = normalizeMoney(request.amount());
        ensureSufficientFunds(wallet, amount);
        wallet.debit(amount);
        WalletTransaction transaction = new WalletTransaction(
                wallet,
                TransactionType.WITHDRAWAL,
                amount,
                reference("WDR"),
                idempotencyKey,
                null
        );
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    @Transactional
    public TransactionResponse transfer(Long senderUserId, TransferRequest request) {
        String recipientEmail = request.recipientEmail().trim().toLowerCase();
        String idempotencyKey = normalizeIdempotencyKey(request.idempotencyKey());
        TransactionResponse replayed = replayIfPresent(senderUserId, idempotencyKey);
        if (replayed != null) {
            return replayed;
        }

        Wallet sender = lockWallet(senderUserId);
        Wallet recipient = walletRepository.findByUserEmailForUpdate(recipientEmail)
                .orElseThrow(() -> new BusinessException(ErrorCode.RECIPIENT_NOT_FOUND));

        if (sender.getId().equals(recipient.getId())) {
            throw new BusinessException(ErrorCode.SELF_TRANSFER_NOT_ALLOWED);
        }

        BigDecimal amount = normalizeMoney(request.amount());
        ensureSufficientFunds(sender, amount);

        String reference = reference("TRF");
        sender.debit(amount);
        WalletTransaction senderTransaction = new WalletTransaction(
                sender,
                TransactionType.TRANSFER_OUT,
                amount,
                reference,
                idempotencyKey,
                recipient.getId()
        );

        recipient.credit(amount);
        WalletTransaction recipientTransaction = new WalletTransaction(
                recipient,
                TransactionType.TRANSFER_IN,
                amount,
                reference,
                null,
                sender.getId()
        );

        transactionRepository.save(recipientTransaction);
        return TransactionResponse.from(transactionRepository.save(senderTransaction));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> recentTransactions(Long userId) {
        return transactionRepository.findTop20ByWalletUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(TransactionResponse::from)
                .toList();
    }

    private Wallet lockWallet(Long userId) {
        return walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
    }

    private TransactionResponse replayIfPresent(Long userId, String idempotencyKey) {
        if (!StringUtils.hasText(idempotencyKey)) {
            return null;
        }
        return transactionRepository.findByWalletUserIdAndIdempotencyKey(userId, idempotencyKey)
                .map(TransactionResponse::from)
                .orElse(null);
    }

    private BigDecimal normalizeMoney(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private void ensureSufficientFunds(Wallet wallet, BigDecimal amount) {
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_FUNDS);
        }
    }

    private String normalizeIdempotencyKey(String idempotencyKey) {
        return StringUtils.hasText(idempotencyKey) ? idempotencyKey.trim() : null;
    }

    private String reference(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }
}
