package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PasswordResetServiceTest {

    @Mock private UserRepository users;
    @Mock private PasswordEncoder encoder;
    @Mock private EmailService emailService;
    private Clock clock;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        clock = Clock.fixed(Instant.parse("2024-01-01T00:00:00Z"), ZoneId.of("UTC"));
        service = new PasswordResetService(users, encoder, clock, emailService);
    }

    @Test
    void generateTokenUsuarioExistente() {
        UserEntity user = new UserEntity();
        user.setEmail("test@test.com");
        when(users.findByEmail("test@test.com")).thenReturn(Optional.of(user));

        service.generateAndSendResetToken("test@test.com");

        assertNotNull(user.getResetToken());
        assertNotNull(user.getResetTokenExpiry());
        verify(users).save(user);
        verify(emailService).sendPasswordResetEmail(eq("test@test.com"), anyString());
    }

    @Test
    void generateTokenUsuarioInexistenteLanzaExcepcion() {
        when(users.findByEmail("no@test.com")).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.generateAndSendResetToken("no@test.com"));
    }

    @Test
    void resetPasswordExitoso() {
        UserEntity user = new UserEntity();
        user.setResetToken("valid-token");
        user.setResetTokenExpiry(java.time.LocalDateTime.now(clock).plusHours(1));
        when(users.findAll()).thenReturn(java.util.List.of(user));
        when(encoder.encode("newPass123")).thenReturn("hashedPass");

        service.resetPassword("valid-token", "newPass123");

        assertEquals("hashedPass", user.getPasswordHash());
        assertNull(user.getResetToken());
        verify(users).save(user);
    }

    @Test
    void resetPasswordTokenExpiradoLanzaExcepcion() {
        UserEntity user = new UserEntity();
        user.setResetToken("old-token");
        user.setResetTokenExpiry(java.time.LocalDateTime.now(clock).minusHours(1));
        when(users.findAll()).thenReturn(java.util.List.of(user));

        assertThrows(BusinessException.class, () -> service.resetPassword("old-token", "newPass123"));
    }
}