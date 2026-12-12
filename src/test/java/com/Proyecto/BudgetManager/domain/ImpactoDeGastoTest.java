package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainTransaction.ImpactoDeGasto;
import com.Proyecto.BudgetManager.domain.domainTransaction.ImpactoDeGasto.Estado;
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
 * Nivel: Unitaria. Técnica: Caja negra (valores límite) + caja blanca (las 3 ramas de calcularEstado).
 * Regla (US-01): un gasto mayor al saldo es INSUFICIENTE; si deja menos del 10 % es EN_RIESGO.
 */
@DisplayName("ImpactoDeGasto - efecto de un gasto sobre el saldo")
class ImpactoDeGastoTest {

    private static final BigDecimal SALDO = new BigDecimal("1000");

    @ParameterizedTest(name = "saldo 1000, gasto {0} -> {1}")
    @CsvSource({
            "100,     SEGURO",
            "900,     SEGURO",       // queda exactamente el 10 %
            "900.01,  EN_RIESGO",    // queda menos del 10 %
            "1000,    EN_RIESGO",    // queda 0
            "1000.01, INSUFICIENTE"  // un centavo más que el saldo
    })
    void evaluar_ValoresLimite_DevuelveEstado(String gasto, Estado esperado) {
        assertThat(ImpactoDeGasto.evaluar(SALDO, new BigDecimal(gasto)).getEstado()).isEqualTo(esperado);
    }

    @Test
    @DisplayName("Calcula saldo restante y porcentaje consumido")
    void evaluar_CalculaRestanteYPorcentaje() {
        ImpactoDeGasto impacto = ImpactoDeGasto.evaluar(SALDO, new BigDecimal("250"));

        assertThat(impacto.getSaldoRestante()).isEqualByComparingTo("750");
        assertThat(impacto.getPorcentajeConsumido()).isEqualByComparingTo("25.00");
        assertThat(impacto.esSeguro()).isTrue();
        assertThat(impacto.esInsuficiente()).isFalse();
    }

    @Test
    @DisplayName("Rama: saldo en cero no divide por cero y el gasto es insuficiente")
    void evaluar_SaldoCero_NoDividePorCero() {
        ImpactoDeGasto impacto = ImpactoDeGasto.evaluar(BigDecimal.ZERO, new BigDecimal("10"));

        assertThat(impacto.getPorcentajeConsumido()).isEqualByComparingTo("0");
        assertThat(impacto.esInsuficiente()).isTrue();
    }

    @Test
    @DisplayName("Partición inválida: saldo nulo")
    void evaluar_SaldoNulo_LanzaExcepcion() {
        assertThatThrownBy(() -> ImpactoDeGasto.evaluar(null, BigDecimal.TEN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "monto inválido: {0}")
    @NullSource
    @ValueSource(strings = {"0", "-50"})
    @DisplayName("Partición inválida: monto nulo, cero o negativo (US-01 escenario 2)")
    void evaluar_MontoInvalido_LanzaExcepcion(String monto) {
        BigDecimal valor = monto == null ? null : new BigDecimal(monto);

        assertThatThrownBy(() -> ImpactoDeGasto.evaluar(SALDO, valor))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mayor que cero");
    }
}
