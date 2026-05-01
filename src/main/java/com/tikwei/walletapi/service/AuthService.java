package com.tikwei.walletapi.service;

import com.tikwei.walletapi.dto.AuthResponse;
import com.tikwei.walletapi.dto.LoginRequest;
import com.tikwei.walletapi.dto.RegisterRequest;
import com.tikwei.walletapi.dto.UserResponse;
import com.tikwei.walletapi.exception.BusinessException;
import com.tikwei.walletapi.exception.ErrorCode;
import com.tikwei.walletapi.model.User;
import com.tikwei.walletapi.model.Wallet;
import com.tikwei.walletapi.repository.UserRepository;
import com.tikwei.walletapi.repository.WalletRepository;
import com.tikwei.walletapi.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            WalletRepository walletRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }

        User user = new User(
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password())
        );
        User savedUser = userRepository.save(user);
        walletRepository.save(new Wallet(savedUser));

        String token = jwtService.generateToken(savedUser);
        return new AuthResponse(token, "Bearer", jwtService.expirationSeconds(), UserResponse.from(savedUser));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password())
            );
        } catch (BadCredentialsException exception) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, "Bearer", jwtService.expirationSeconds(), UserResponse.from(user));
    }
}
