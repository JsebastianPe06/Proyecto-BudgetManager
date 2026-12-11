package com.Proyecto.BudgetManager.dto;

import com.Proyecto.BudgetManager.domain.domainBudget.EstadoDeCategoria;

import java.math.BigDecimal;

/**
 * Resumen general del presupuesto del mes: total, gastado, restante,
 * cuánto está repartido en límites por categoría y el estado general.
 */
public record ResumenPresupuesto(
    BigDecimal total,
    BigDecimal gastado,
    BigDecimal restante,
    BigDecimal asignadoEnCategorias,
    EstadoDeCategoria.Estado estado
) {}
