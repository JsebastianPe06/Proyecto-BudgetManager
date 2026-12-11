package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainUser.AdminParameterValidator;
import com.Proyecto.BudgetManager.domain.domainUser.LoginAttemptPolicy;
import com.Proyecto.BudgetManager.domain.domainUser.PasswordPolicy;
import com.Proyecto.BudgetManager.domain.domainUser.SystemParameterKeys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Nivel: Unitaria. Técnica: Caja negra (valores límite) sobre las reglas de usuario y seguridad
 * (NFR-01 contraseña mínima, NFR-02 bloqueo tras 5 intentos durante 30 minutos).
 */
@DisplayName("Reglas de usuario y seguridad")
class PoliticasDeUsuarioTest {

    @Nested
    @DisplayName("PasswordPolicy - mínimo 8 caracteres")
    class Contrasena {

        @ParameterizedTest(name = "\"{0}\" -> {1}")
        @CsvSource({
                "1234567,    false",  // 7: justo debajo del mínimo
                "12345678,   true",   // 8: límite exacto
                "123456789,  true"    // 9: justo encima
        })
        void isValid_ValoresLimite(String clave, boolean esperado) {
            assertThat(PasswordPolicy.isValid(clave)).isEqualTo(esperado);
        }

        @ParameterizedTest
        @NullAndEmptySource
        void isValid_NulaOVacia_False(String clave) {
            assertThat(PasswordPolicy.isValid(clave)).isFalse();
        }
    }

    @Nested
    @DisplayName("LoginAttemptPolicy - bloqueo tras 5 intentos")
    class Bloqueo {

        private final LocalDateTime ahora = LocalDateTime.of(2026, 12, 11, 10, 0);

        @ParameterizedTest(name = "{0} intentos fallidos -> bloquear: {1}")
        @CsvSource({"4, false", "5, true", "6, true"})
        void shouldLock_ValoresLimite(int intentos, boolean esperado) {
            assertThat(LoginAttemptPolicy.shouldLock(intentos)).isEqualTo(esperado);
        }

        @Test
        @DisplayName("Bloqueo vigente, vencido justo en el límite, y sin bloqueo")
        void isStillLocked_Limites() {
            assertThat(LoginAttemptPolicy.isStillLocked(ahora.plusSeconds(1), ahora)).isTrue();
            assertThat(LoginAttemptPolicy.isStillLocked(ahora, ahora)).isFalse();   // vence exactamente ahora
            assertThat(LoginAttemptPolicy.isStillLocked(ahora.minusMinutes(1), ahora)).isFalse();
            assertThat(LoginAttemptPolicy.isStillLocked(null, ahora)).isFalse();
        }

        @Test
        @DisplayName("El bloqueo dura 30 minutos (NFR-02)")
        void duracionDelBloqueo_EsTreintaMinutos() {
            assertThat(LoginAttemptPolicy.LOCK_DURATION).isEqualTo(Duration.ofMinutes(30));
        }
    }

    @Nested
    @DisplayName("Parámetros del administrador")
    class ParametrosAdmin {

        @Test
        @DisplayName("Texto de 200 caracteres es válido; 201 no")
        void validateText_ValoresLimite() {
            assertThatCode(() -> AdminParameterValidator.validateText("a".repeat(200))).doesNotThrowAnyException();
            assertThatThrownBy(() -> AdminParameterValidator.validateText("a".repeat(201)))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = "   ")
        void validateText_VacioOEnBlanco_LanzaExcepcion(String valor) {
            assertThatThrownBy(() -> AdminParameterValidator.validateText(valor))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Solo se aceptan las claves conocidas")
        void systemParameterKeys_Validacion() {
            assertThat(SystemParameterKeys.isValid(SystemParameterKeys.BASE_CURRENCY)).isTrue();
            assertThat(SystemParameterKeys.isValid(SystemParameterKeys.NOTIFICATION_TEXT)).isTrue();
            assertThat(SystemParameterKeys.isValid("clave.inventada")).isFalse();
            assertThat(SystemParameterKeys.isValid(null)).isFalse();
        }
    }
}
