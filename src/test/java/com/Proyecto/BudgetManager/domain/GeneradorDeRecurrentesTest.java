package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainTransaction.GeneradorDeRecurrentes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DateTimeException;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Nivel: Unitaria. Técnicas: Caja negra (valores límite de días por mes) y
 * adivinación de errores (meses cortos y años bisiestos).
 * Regla (US-02 escenario 2): si el día no existe en el mes, se usa el último día del mes.
 */
@DisplayName("GeneradorDeRecurrentes - fecha de un gasto recurrente")
class GeneradorDeRecurrentesTest {

    @ParameterizedTest(name = "día {0} en {1}/{2} -> {3}")
    @CsvSource({
            "15, 11, 2026, 2026-11-15",  // caso normal
            "31, 1,  2026, 2026-01-31",  // el mes sí tiene 31
            "31, 11, 2026, 2026-11-30",  // noviembre tiene 30 -> último día
            "31, 2,  2026, 2026-02-28",  // febrero no bisiesto
            "29, 2,  2028, 2028-02-29",  // febrero bisiesto
            "1,  12, 2026, 2026-12-01"   // primer día (límite inferior)
    })
    void calcularFechaEjecucion_DiasPorMes_AjustaAlUltimoDia(int dia, int mes, int anio, LocalDate esperada) {
        assertThat(GeneradorDeRecurrentes.calcularFechaEjecucion(dia, mes, anio)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "día inválido: {0}")
    @ValueSource(ints = {0, 32, -1})
    @DisplayName("Partición inválida: día fuera de 1-31")
    void calcularFechaEjecucion_DiaInvalido_LanzaExcepcion(int dia) {
        assertThatThrownBy(() -> GeneradorDeRecurrentes.calcularFechaEjecucion(dia, 5, 2026))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "mes inválido: {0}")
    @ValueSource(ints = {0, 13})
    @DisplayName("Adivinación de errores: mes fuera de 1-12")
    void calcularFechaEjecucion_MesInvalido_LanzaExcepcion(int mes) {
        assertThatThrownBy(() -> GeneradorDeRecurrentes.calcularFechaEjecucion(10, mes, 2026))
                .isInstanceOf(DateTimeException.class);
    }
}
