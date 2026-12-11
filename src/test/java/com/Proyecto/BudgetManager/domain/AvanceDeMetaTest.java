package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainMeta.AvanceDeMeta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Nivel: Unitaria. Técnica: Caja negra (valores límite alrededor del 100 %)
 * y adivinación de errores (montos negativos o nulos).
 */
@DisplayName("AvanceDeMeta - progreso de una meta de ahorro")
class AvanceDeMetaTest {

    private static final BigDecimal OBJETIVO = new BigDecimal("1000");

    @Test
    @DisplayName("Sin ahorro: 0 % y no completada")
    void evaluar_SinAhorro_CeroPorCiento() {
        AvanceDeMeta avance = AvanceDeMeta.evaluar(OBJETIVO, BigDecimal.ZERO);

        assertThat(avance.getPorcentaje()).isEqualByComparingTo("0");
        assertThat(avance.isCompletada()).isFalse();
    }

    @Test
    @DisplayName("Avance parcial: 250 de 1000 = 25 %")
    void evaluar_AvanceParcial_CalculaPorcentaje() {
        assertThat(AvanceDeMeta.evaluar(OBJETIVO, new BigDecimal("250")).getPorcentaje())
                .isEqualByComparingTo("25.00");
    }

    @Test
    @DisplayName("Valor límite: un centavo antes del objetivo NO está completada")
    void evaluar_UnCentavoAntes_NoCompletada() {
        assertThat(AvanceDeMeta.evaluar(OBJETIVO, new BigDecimal("999.99")).isCompletada()).isFalse();
    }

    @ParameterizedTest(name = "ahorrado {0} -> completada al 100 %")
    @ValueSource(strings = {"1000", "1500"})
    @DisplayName("Valor límite: igual o más que el objetivo está completada al 100 %")
    void evaluar_ObjetivoAlcanzado_Completada(String actual) {
        AvanceDeMeta avance = AvanceDeMeta.evaluar(OBJETIVO, new BigDecimal(actual));

        assertThat(avance.isCompletada()).isTrue();
        assertThat(avance.getPorcentaje()).isEqualByComparingTo("100");
    }

    @ParameterizedTest(name = "ahorrado inválido: {0} se trata como 0")
    @NullSource
    @ValueSource(strings = "-100")
    @DisplayName("Adivinación de errores: ahorro nulo o negativo cuenta como cero")
    void evaluar_AhorroInvalido_SeTrataComoCero(String actual) {
        BigDecimal valor = actual == null ? null : new BigDecimal(actual);

        assertThat(AvanceDeMeta.evaluar(OBJETIVO, valor).getPorcentaje()).isEqualByComparingTo("0");
    }

    @ParameterizedTest(name = "objetivo inválido: {0}")
    @NullSource
    @ValueSource(strings = {"0", "-1"})
    void evaluar_ObjetivoInvalido_LanzaExcepcion(String objetivo) {
        BigDecimal valor = objetivo == null ? null : new BigDecimal(objetivo);

        assertThatThrownBy(() -> AvanceDeMeta.evaluar(valor, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
