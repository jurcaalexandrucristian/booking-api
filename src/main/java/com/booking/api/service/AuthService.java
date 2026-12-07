package com.booking.api.service;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.booking.api.auth.AuthResponse;
import com.booking.api.auth.LoginRequest;
import com.booking.api.auth.RegisterRequest;
import com.booking.api.handler.BusinessRuleException;
import com.booking.api.handler.DuplicateEmailException;
import com.booking.api.handler.InvalidCredentialsException;
import com.booking.api.repository.UserRepository;
import com.booking.api.user.Role;
import com.booking.api.user.User;

@Service 
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN)
            throw new BusinessRuleException("Admin accounts cannot be self-registered.");
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email))
            throw new DuplicateEmailException(email);
        User user = new User(email, passwordEncoder.encode(request.password()), request.fullName().trim(), request.role());
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateEmailException(email);
        }
        return tokenService.issueFor(user);
    }

    @Transactional (readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return tokenService.issueFor(user);
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
