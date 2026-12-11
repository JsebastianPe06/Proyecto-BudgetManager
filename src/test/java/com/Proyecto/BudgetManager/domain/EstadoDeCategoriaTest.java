package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainBudget.EstadoDeCategoria;
import com.Proyecto.BudgetManager.domain.domainBudget.EstadoDeCategoria.Estado;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Nivel: Unitaria. Técnica: Caja negra (valores límite + particiones de equivalencia).
 * Regla (FR-09): EXCEDIDO si gastado > límite; EN_RIESGO si queda menos del 10 %; si no, SEGURO.
 */
@DisplayName("EstadoDeCategoria - semáforo de una categoría del presupuesto")
class EstadoDeCategoriaTest {

    private static final BigDecimal LIMITE = new BigDecimal("1000");

    @ParameterizedTest(name = "límite 1000, gastado {0} -> {1}")
    @CsvSource({
            "0,       SEGURO",     // partición: nada gastado
            "899.99,  SEGURO",     // justo antes del límite del 10 %
            "900,     SEGURO",     // límite exacto: queda 100 = 10 % (no es "menos del 10 %")
            "900.01,  EN_RIESGO",  // justo después del límite del 10 %
            "1000,    EN_RIESGO",  // gastó todo: queda 0
            "1000.01, EXCEDIDO",   // se pasó por un centavo
            "5000,    EXCEDIDO"    // partición: muy por encima
    })
    @DisplayName("Valores límite alrededor del 10 % y del 100 %")
    void evaluar_ValoresLimite_DevuelveEstadoCorrecto(String gastado, Estado esperado) {
        EstadoDeCategoria resultado = EstadoDeCategoria.evaluar(LIMITE, new BigDecimal(gastado));

        assertThat(resultado.getEstado()).isEqualTo(esperado);
    }

    @Test
    @DisplayName("El restante es límite menos gastado (negativo si se excede)")
    void evaluar_CalculaRestante() {
        assertThat(EstadoDeCategoria.evaluar(LIMITE, new BigDecimal("250")).getRestante())
                .isEqualByComparingTo("750");
        assertThat(EstadoDeCategoria.evaluar(LIMITE, new BigDecimal("1200")).getRestante())
                .isEqualByComparingTo("-200");
    }

    @ParameterizedTest(name = "límite inválido: {0}")
    @NullSource
    @ValueSource(strings = {"0", "-1"})
    @DisplayName("Partición inválida: límite nulo, cero o negativo")
    void evaluar_LimiteInvalido_LanzaExcepcion(String limite) {
        BigDecimal valor = limite == null ? null : new BigDecimal(limite);

        assertThatThrownBy(() -> EstadoDeCategoria.evaluar(valor, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("límite");
    }

    @ParameterizedTest(name = "gastado inválido: {0}")
    @NullSource
    @ValueSource(strings = "-0.01")
    @DisplayName("Partición inválida: gastado nulo o negativo")
    void evaluar_GastadoInvalido_LanzaExcepcion(String gastado) {
        BigDecimal valor = gastado == null ? null : new BigDecimal(gastado);

        assertThatThrownBy(() -> EstadoDeCategoria.evaluar(LIMITE, valor))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
