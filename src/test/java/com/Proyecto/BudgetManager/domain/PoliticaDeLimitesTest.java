package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainBudget.PoliticaDeLimites;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nivel: Unitaria. Técnica: Caja negra (valores límite) + caja blanca (cobertura de ramas).
 * Regla (US-03): la suma de los límites por categoría no puede superar el total del presupuesto.
 */
@DisplayName("PoliticaDeLimites - la suma de límites no supera el total")
class PoliticaDeLimitesTest {

    private static BigDecimal b(String v) { return new BigDecimal(v); }

    @Test
    @DisplayName("Valor límite: la suma igual al total SÍ cabe")
    void cabenEnElTotal_SumaIgualAlTotal_True() {
        assertThat(PoliticaDeLimites.cabenEnElTotal(b("1000"), List.of(b("600"), b("400")))).isTrue();
    }

    @Test
    @DisplayName("Valor límite: un centavo por encima del total NO cabe")
    void cabenEnElTotal_UnCentavoDeMas_False() {
        assertThat(PoliticaDeLimites.cabenEnElTotal(b("1000"), List.of(b("600"), b("400.01")))).isFalse();
    }

    @Test
    @DisplayName("Sin límites asignados siempre cabe")
    void cabenEnElTotal_ListaVacia_True() {
        assertThat(PoliticaDeLimites.cabenEnElTotal(b("1000"), List.of())).isTrue();
    }

    @Test
    @DisplayName("Rama: total nulo, cero o negativo nunca es válido")
    void cabenEnElTotal_TotalInvalido_False() {
        assertThat(PoliticaDeLimites.cabenEnElTotal(null, List.of())).isFalse();
        assertThat(PoliticaDeLimites.cabenEnElTotal(BigDecimal.ZERO, List.of())).isFalse();
        assertThat(PoliticaDeLimites.cabenEnElTotal(b("-5"), List.of())).isFalse();
    }

    @Test
    @DisplayName("Rama: sumar ignora valores nulos y una lista nula da cero")
    void sumar_ConNulos_LosIgnora() {
        assertThat(PoliticaDeLimites.sumar(Arrays.asList(b("100"), null, b("50")))).isEqualByComparingTo("150");
        assertThat(PoliticaDeLimites.sumar(null)).isEqualByComparingTo("0");
    }
}
