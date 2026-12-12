package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainTransaction.EvaluadorDeConsumo;
import com.Proyecto.BudgetManager.domain.domainTransaction.EvaluadorDeConsumo.NivelConciencia;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nivel: Unitaria. Técnica: Caja negra (valores límite en 20 % y 50 % de gastos insatisfechos).
 * Regla (Kakebo): < 20 % insatisfechos = ALTO; 20 %-50 % = MEDIO; >= 50 % = BAJO.
 */
@DisplayName("EvaluadorDeConsumo - nivel de conciencia del mes (Kakebo)")
class EvaluadorDeConsumoTest {

    /** Lista de 'total' gastos donde 'insatisfechos' no valieron la pena. */
    private static List<Boolean> gastos(int insatisfechos, int total) {
        List<Boolean> lista = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            lista.add(i >= insatisfechos); // false = no satisfecho
        }
        return lista;
    }

    @ParameterizedTest(name = "{0} de 10 insatisfechos -> {1}")
    @CsvSource({
            "0,  ALTO",
            "1,  ALTO",   // 10 %
            "2,  MEDIO",  // 20 % (límite inferior de MEDIO)
            "4,  MEDIO",  // 40 %
            "5,  BAJO",   // 50 % (límite inferior de BAJO)
            "10, BAJO"    // 100 %
    })
    void evaluar_ValoresLimite_DevuelveNivel(int insatisfechos, NivelConciencia esperado) {
        assertThat(EvaluadorDeConsumo.evaluar(gastos(insatisfechos, 10))).isEqualTo(esperado);
    }

    @Test
    @DisplayName("Adivinación de errores: sin gastos (lista vacía o nula) el nivel es ALTO")
    void evaluar_SinGastos_Alto() {
        assertThat(EvaluadorDeConsumo.evaluar(List.of())).isEqualTo(NivelConciencia.ALTO);
        assertThat(EvaluadorDeConsumo.evaluar(null)).isEqualTo(NivelConciencia.ALTO);
    }
}
