package com.tikwei.walletapi.controller;

import com.tikwei.walletapi.dto.MoneyRequest;
import com.tikwei.walletapi.dto.TransactionResponse;
import com.tikwei.walletapi.dto.TransferRequest;
import com.tikwei.walletapi.dto.WalletResponse;
import com.tikwei.walletapi.security.AuthenticatedUser;
import com.tikwei.walletapi.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/wallet")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    public WalletResponse wallet(@AuthenticationPrincipal AuthenticatedUser user) {
        return walletService.getWallet(user.id());
    }

    @PostMapping("/deposit")
    public TransactionResponse deposit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody MoneyRequest request
    ) {
        return walletService.deposit(user.id(), request);
    }

    @PostMapping("/withdraw")
    public TransactionResponse withdraw(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody MoneyRequest request
    ) {
        return walletService.withdraw(user.id(), request);
    }

    @PostMapping("/transfer")
    public TransactionResponse transfer(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody TransferRequest request
    ) {
        return walletService.transfer(user.id(), request);
    }

    @GetMapping("/transactions")
    public List<TransactionResponse> transactions(@AuthenticationPrincipal AuthenticatedUser user) {
        return walletService.recentTransactions(user.id());
    }
}
