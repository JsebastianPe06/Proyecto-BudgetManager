package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.domain.domainUser.LoginAttemptPolicy;
import com.Proyecto.BudgetManager.dto.RegisterRequest;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private UserRepository users;
    @Mock
    private PasswordEncoder encoder;
    private AuthService authService;
    private final LocalDateTime NOW = LocalDateTime.parse("2024-01-01T12:00:00");
    private final Clock fixedClock = Clock.fixed(Instant.parse("2024-01-01T12:00:00Z"), ZoneId.of("UTC"));

    @BeforeEach
    void setUp() {
        authService = new AuthService(users, encoder, fixedClock);
    }

    // PRUEBAS DE REGISTRO (Validan NFR-01: Seguridad - Hash de contraseñas)

    @Test
    void register_Exito_CreaUsuarioYHasheaContrasena() {
        RegisterRequest request = new RegisterRequest("Juan", "juan@test.com", "Password123!", "Password123!");
        when(users.existsByEmail("juan@test.com")).thenReturn(false);
        when(encoder.encode("Password123!")).thenReturn("hashed_password_xyz");
        authService.register(request);
        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(users).save(captor.capture());
        UserEntity savedUser = captor.getValue();
        assertEquals("juan@test.com", savedUser.getEmail());
        assertEquals("hashed_password_xyz", savedUser.getPasswordHash());
        assertEquals("USER", savedUser.getRole());
    }

    @Test
    void register_ContrasenaCorta_LanzaExcepcion() {
        RegisterRequest request = new RegisterRequest("Juan", "juan@test.com", "1234", "1234");
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.register(request));
        assertTrue(ex.getMessage().contains("al menos 8 caracteres"));
        verify(users, never()).save(any());
    }

    @Test
    void register_CorreoYaExiste_LanzaExcepcion() {
        RegisterRequest request = new RegisterRequest("Juan", "juan@test.com", "Password123!", "Password123!");
        when(users.existsByEmail("juan@test.com")).thenReturn(true);
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.register(request));
        assertTrue(ex.getMessage().contains("ya está registrado"));
        verify(users, never()).save(any());
    }

    // PRUEBAS DE INTENTOS FALLIDOS Y BLOQUEO (Valida NFR-02)

    @Test
    void registrarIntentoFallido_IncrementaContador() {
        UserEntity user = new UserEntity();
        user.setEmail("juan@test.com");
        user.setFailedAttempts(0);
        when(users.findByEmail("juan@test.com")).thenReturn(Optional.of(user));

        authService.registrarIntentoFallido("juan@test.com");

        assertEquals(1, user.getFailedAttempts());
        assertNull(user.getLockedUntil());
        verify(users).save(user);
    }

    @Test
    void registrarIntentoFallido_AlLlegarA5_BloqueaPor30Minutos() {
        UserEntity user = new UserEntity();
        user.setEmail("juan@test.com");
        user.setFailedAttempts(4); // Ya tiene 4 intentos, este será el 5to
        when(users.findByEmail("juan@test.com")).thenReturn(Optional.of(user));
        authService.registrarIntentoFallido("juan@test.com");
        assertEquals(5, user.getFailedAttempts());
        assertNotNull(user.getLockedUntil());
        LocalDateTime expectedLockTime = NOW.plus(LoginAttemptPolicy.LOCK_DURATION);
        assertEquals(expectedLockTime, user.getLockedUntil());
        verify(users).save(user);
    }

    @Test
    void registrarIntentoFallido_SiElBloqueoYaExpiro_ReiniciaContador() {
        UserEntity user = new UserEntity();
        user.setEmail("juan@test.com");
        user.setFailedAttempts(5);
        user.setLockedUntil(NOW.minusMinutes(1)); 
        when(users.findByEmail("juan@test.com")).thenReturn(Optional.of(user));
        authService.registrarIntentoFallido("juan@test.com");
        assertEquals(1, user.getFailedAttempts());
        assertNull(user.getLockedUntil());
        verify(users).save(user);
    }

    @Test
    void registrarIntentoFallido_UsuarioNoExiste_NoHaceNada() {
        when(users.findByEmail("noexiste@test.com")).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> authService.registrarIntentoFallido("noexiste@test.com"));
        verify(users, never()).save(any());
    }

    // PRUEBAS DE LIMPIEZA DE INTENTOS

    @Test
    void limpiarIntentos_ReiniciaContadorYBorraBloqueo() {
        UserEntity user = new UserEntity();
        user.setEmail("juan@test.com");
        user.setFailedAttempts(5);
        user.setLockedUntil(NOW.plusMinutes(30));
        when(users.findByEmail("juan@test.com")).thenReturn(Optional.of(user));
        authService.limpiarIntentos("juan@test.com");
        assertEquals(0, user.getFailedAttempts());
        assertNull(user.getLockedUntil());
        verify(users).save(user);
    }
}
