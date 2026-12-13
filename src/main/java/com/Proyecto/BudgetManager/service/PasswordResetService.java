package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class PasswordResetService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final EmailService emailService;

    public PasswordResetService(UserRepository users, PasswordEncoder encoder, Clock clock, EmailService emailService) {
        this.users = users;
        this.encoder = encoder;
        this.clock = clock;
        this.emailService = emailService;
    }

    @Transactional
    public void generateAndSendResetToken(String email) {
        UserEntity user = users.findByEmail(email)
                .orElseThrow(() -> new BusinessException("No existe una cuenta con ese correo"));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        String token = UUID.randomUUID().toString();
        user.setResetToken(token);
        user.setResetTokenExpiry(LocalDateTime.now(clock).plusHours(1));
        users.save(user);
        emailService.sendPasswordResetEmail(email, token);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        if (newPassword == null || newPassword.length() < 8) {
            throw new BusinessException("La contraseña debe tener al menos 8 caracteres");
        }
        UserEntity user = users.findAll().stream()
                .filter(u -> token.equals(u.getResetToken()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Token inválido o expirado"));
        if (user.getResetTokenExpiry() == null || LocalDateTime.now(clock).isAfter(user.getResetTokenExpiry())) {
            throw new BusinessException("El token ha expirado. Solicita uno nuevo.");
        }
        user.setPasswordHash(encoder.encode(newPassword));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        users.save(user);
    }
}