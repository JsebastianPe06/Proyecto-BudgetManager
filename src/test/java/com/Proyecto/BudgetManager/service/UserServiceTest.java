package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.dto.UserProfileDTO;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria (Mockito). Técnica: Tabla de decisión sobre updateProfile (FR-04):
 * contraseña actual correcta? / cambia contraseña? / coinciden? / cambia correo? / correo libre?
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserService - consulta y edición del perfil")
class UserServiceTest {

    private static final String CORREO = "ana@unal.edu.co";

    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;
    @InjectMocks UserService service;

    private UserEntity ana;

    @BeforeEach
    void setUp() {
        ana = new UserEntity();
        ana.setEmail(CORREO);
        ana.setFullName("Ana");
        ana.setPasswordHash("HASH");
    }

    private void contrasenaActualCorrecta(boolean correcta) {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(ana));
        when(encoder.matches("actual123", "HASH")).thenReturn(correcta);
    }

    @Test
    void getProfile_UsuarioExiste_DevuelveNombreYCorreoSinContrasenas() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(ana));

        UserProfileDTO perfil = service.getProfile(CORREO);

        assertThat(perfil.fullName()).isEqualTo("Ana");
        assertThat(perfil.email()).isEqualTo(CORREO);
        assertThat(perfil.currentPassword()).isNull();
    }

    @Test
    void getProfile_UsuarioNoExiste_Lanza() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProfile(CORREO)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Regla 1: contraseña actual incorrecta -> rechaza y no guarda")
    void updateProfile_ContrasenaActualIncorrecta_Rechaza() {
        contrasenaActualCorrecta(false);

        assertThatThrownBy(() -> service.updateProfile(CORREO, new UserProfileDTO("Ana", CORREO, "actual123", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("incorrecta");
        verify(users, never()).save(any());
    }

    @Test
    @DisplayName("Regla 2: las nuevas contraseñas no coinciden -> rechaza")
    void updateProfile_NuevasNoCoinciden_Rechaza() {
        contrasenaActualCorrecta(true);

        assertThatThrownBy(() -> service.updateProfile(CORREO,
                new UserProfileDTO("Ana", CORREO, "actual123", "nueva1234", "otra12345")))
                .hasMessageContaining("no coinciden");
    }

    @Test
    @DisplayName("Regla 3: nueva contraseña de 7 caracteres -> rechaza")
    void updateProfile_NuevaCorta_Rechaza() {
        contrasenaActualCorrecta(true);

        assertThatThrownBy(() -> service.updateProfile(CORREO,
                new UserProfileDTO("Ana", CORREO, "actual123", "1234567", "1234567")))
                .hasMessageContaining("8 caracteres");
    }

    @Test
    @DisplayName("Regla 4: cambia la contraseña sin cambiar correo -> guarda el nuevo hash, sin cerrar sesión")
    void updateProfile_CambiaContrasena_GuardaHash() {
        contrasenaActualCorrecta(true);
        when(encoder.encode("nueva1234")).thenReturn("NUEVO_HASH");

        boolean correoCambio = service.updateProfile(CORREO,
                new UserProfileDTO("Ana María", CORREO, "actual123", "nueva1234", "nueva1234"));

        assertThat(correoCambio).isFalse();
        assertThat(ana.getPasswordHash()).isEqualTo("NUEVO_HASH");
        assertThat(ana.getFullName()).isEqualTo("Ana María");
        verify(users).save(ana);
    }

    @Test
    @DisplayName("Regla 5: el nuevo correo ya está en uso -> rechaza")
    void updateProfile_CorreoEnUso_Rechaza() {
        contrasenaActualCorrecta(true);
        when(users.existsByEmail("otro@unal.edu.co")).thenReturn(true);

        assertThatThrownBy(() -> service.updateProfile(CORREO,
                new UserProfileDTO("Ana", "otro@unal.edu.co", "actual123", "", "")))
                .hasMessageContaining("en uso");
    }

    @Test
    @DisplayName("Regla 6: correo nuevo y libre -> lo cambia y avisa que hay que volver a iniciar sesión")
    void updateProfile_CorreoNuevoLibre_DevuelveTrue() {
        contrasenaActualCorrecta(true);
        when(users.existsByEmail("nuevo@unal.edu.co")).thenReturn(false);

        boolean correoCambio = service.updateProfile(CORREO,
                new UserProfileDTO("Ana", "nuevo@unal.edu.co", "actual123", null, null));

        assertThat(correoCambio).isTrue();
        assertThat(ana.getEmail()).isEqualTo("nuevo@unal.edu.co");
        verify(encoder, never()).encode(anyString());   // no cambió la contraseña
    }
}
