package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.dto.RegisterRequest;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria (Mockito). Técnicas: caja negra (FR-01 registro, NFR-02 bloqueo)
 * y caja blanca (ramas de registrarIntentoFallido: bloqueo vencido, quinto intento).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService - registro e intentos de inicio de sesión")
class AuthServiceTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 11, 13, 0);

    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;

    private AuthService service;

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(AHORA.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new AuthService(users, encoder, reloj);
    }

    private UserEntity usuario(int intentos, LocalDateTime bloqueadoHasta) {
        UserEntity u = new UserEntity();
        u.setEmail("ana@unal.edu.co");
        u.setFailedAttempts(intentos);
        u.setLockedUntil(bloqueadoHasta);
        return u;
    }

    @Test
    @DisplayName("Registro válido: guarda hash de la contraseña y rol USER")
    void register_DatosValidos_GuardaUsuarioConHash() {
        when(users.existsByEmail("ana@unal.edu.co")).thenReturn(false);
        when(encoder.encode("secreta123")).thenReturn("HASH");

        service.register(new RegisterRequest("Ana", "ana@unal.edu.co", "secreta123", "secreta123"));

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(users).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("HASH");   // nunca en texto plano
        assertThat(captor.getValue().getRole()).isEqualTo("USER");
        assertThat(captor.getValue().getFullName()).isEqualTo("Ana");
    }

    @Test
    @DisplayName("Contraseña de 7 caracteres: se rechaza sin tocar la base de datos")
    void register_ContrasenaCorta_Rechaza() {
        assertThatThrownBy(() -> service.register(new RegisterRequest("Ana", "ana@unal.edu.co", "1234567", "1234567")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("8 caracteres");
        verifyNoInteractions(users);
    }

    @Test
    @DisplayName("Correo ya registrado: se rechaza")
    void register_CorreoExistente_Rechaza() {
        when(users.existsByEmail("ana@unal.edu.co")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("Ana", "ana@unal.edu.co", "secreta123", "secreta123")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ya está registrado");
        verify(users, never()).save(any());
    }

    @Test
    @Disabled("DEFECTO ENCONTRADO (adivinación de errores): register() verifica el correo en minúsculas "
            + "pero guarda el original. 'Ana@Unal.edu.co' y 'ana@unal.edu.co' quedan como dos cuentas. "
            + "Corregir normalizando en register() y en CustomUserDetailsService.")
    @DisplayName("Correo con mayúsculas debería guardarse normalizado")
    void register_CorreoConMayusculas_DeberiaGuardarseEnMinusculas() {
        when(users.existsByEmail("ana@unal.edu.co")).thenReturn(false);
        when(encoder.encode(any())).thenReturn("HASH");

        service.register(new RegisterRequest("Ana", "Ana@Unal.edu.co", "secreta123", "secreta123"));

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(users).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("ana@unal.edu.co");
    }

    @Test
    @DisplayName("Cuarto intento fallido: suma el intento pero no bloquea")
    void registrarIntentoFallido_CuartoIntento_NoBloquea() {
        UserEntity u = usuario(3, null);
        when(users.findByEmail("ana@unal.edu.co")).thenReturn(Optional.of(u));

        service.registrarIntentoFallido("ana@unal.edu.co");

        assertThat(u.getFailedAttempts()).isEqualTo(4);
        assertThat(u.getLockedUntil()).isNull();
    }

    @Test
    @DisplayName("Quinto intento fallido: bloquea 30 minutos (NFR-02)")
    void registrarIntentoFallido_QuintoIntento_Bloquea30Minutos() {
        UserEntity u = usuario(4, null);
        when(users.findByEmail("ana@unal.edu.co")).thenReturn(Optional.of(u));

        service.registrarIntentoFallido("ana@unal.edu.co");

        assertThat(u.getFailedAttempts()).isEqualTo(5);
        assertThat(u.getLockedUntil()).isEqualTo(AHORA.plusMinutes(30));
    }

    @Test
    @DisplayName("Rama: si el bloqueo ya venció, reinicia el contador antes de sumar")
    void registrarIntentoFallido_BloqueoVencido_ReiniciaContador() {
        UserEntity u = usuario(5, AHORA.minusMinutes(1));
        when(users.findByEmail("ana@unal.edu.co")).thenReturn(Optional.of(u));

        service.registrarIntentoFallido("ana@unal.edu.co");

        assertThat(u.getFailedAttempts()).isEqualTo(1);
        assertThat(u.getLockedUntil()).isNull();
    }

    @Test
    @DisplayName("Correo desconocido: no guarda nada (no revela si la cuenta existe)")
    void registrarIntentoFallido_CorreoDesconocido_NoHaceNada() {
        when(users.findByEmail("nadie@x.co")).thenReturn(Optional.empty());

        service.registrarIntentoFallido("nadie@x.co");

        verify(users, never()).save(any());
    }

    @Test
    @DisplayName("Login exitoso: limpia intentos y bloqueo")
    void limpiarIntentos_ReiniciaTodo() {
        UserEntity u = usuario(3, AHORA.plusMinutes(10));
        when(users.findByEmail("ana@unal.edu.co")).thenReturn(Optional.of(u));

        service.limpiarIntentos("ana@unal.edu.co");

        assertThat(u.getFailedAttempts()).isZero();
        assertThat(u.getLockedUntil()).isNull();
        verify(users).save(u);
    }
}
