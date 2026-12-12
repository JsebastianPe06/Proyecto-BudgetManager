package com.Proyecto.BudgetManager.domain.domainBudget;

import java.math.BigDecimal;
import java.util.Collection;

/**
 * Regla pura del presupuesto (US-03): la suma de los límites por categoría
 * no puede superar el monto total del presupuesto del mes.
 * No depende de Spring, JPA ni de la base de datos.
 */
public final class PoliticaDeLimites {

    private PoliticaDeLimites() {}

    /** Suma los montos de una colección (los null cuentan como cero). */
    public static BigDecimal sumar(Collection<BigDecimal> montos) {
        BigDecimal suma = BigDecimal.ZERO;
        if (montos == null) return suma;
        for (BigDecimal monto : montos) {
            if (monto != null) suma = suma.add(monto);
        }
        return suma;
    }

    /** true si todos los límites juntos caben dentro del total del presupuesto. */
    public static boolean cabenEnElTotal(BigDecimal total, Collection<BigDecimal> limites) {
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) return false;
        return sumar(limites).compareTo(total) <= 0;
    }
}
