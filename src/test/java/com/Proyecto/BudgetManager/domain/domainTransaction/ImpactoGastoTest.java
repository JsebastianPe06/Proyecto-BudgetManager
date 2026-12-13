package com.Proyecto.BudgetManager.domain.domainTransaction;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ImpactoDeGastoTest {

    @Test
    void gastoPequenoEsSeguro() {
        ImpactoDeGasto impacto = ImpactoDeGasto.evaluar(
                new BigDecimal("500000"),
                new BigDecimal("100000"));
        assertEquals(ImpactoDeGasto.Estado.SEGURO, impacto.getEstado());
        assertEquals(new BigDecimal("400000"), impacto.getSaldoRestante());
    }

    @Test
    void gastoQueDejaSaldoMuyBajoEsRiesgo() {
        ImpactoDeGasto impacto = ImpactoDeGasto.evaluar(
                new BigDecimal("100000"),
                new BigDecimal("95000"));
        assertEquals(ImpactoDeGasto.Estado.EN_RIESGO, impacto.getEstado());
        assertEquals(new BigDecimal("5000"), impacto.getSaldoRestante());
    }

    @Test
    void gastoMayorQueSaldoEsInsuficiente() {
        ImpactoDeGasto impacto = ImpactoDeGasto.evaluar(
                new BigDecimal("500000"),
                new BigDecimal("600000"));
        assertEquals(ImpactoDeGasto.Estado.INSUFICIENTE, impacto.getEstado());
        assertEquals(new BigDecimal("-100000"), impacto.getSaldoRestante());
    }

    @Test
    void montoCeroLanzaExcepcion() {
        assertThrows(IllegalArgumentException.class,
                () -> ImpactoDeGasto.evaluar(new BigDecimal("500000"), BigDecimal.ZERO));
    }

    @Test
    void montoNegativoLanzaExcepcion() {
        assertThrows(IllegalArgumentException.class,
                () -> ImpactoDeGasto.evaluar(new BigDecimal("500000"), new BigDecimal("-100")));
    }
}
