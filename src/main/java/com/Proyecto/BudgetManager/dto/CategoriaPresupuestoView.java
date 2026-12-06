package com.Proyecto.BudgetManager.dto;

import com.Proyecto.BudgetManager.domain.domainBudget.EstadoDeCategoria;

import java.math.BigDecimal;

/**
 * Una fila de la tabla de presupuesto: cómo va una categoría en el mes.
 * Viaja del BudgetService a la vista budget/view.html.
 */
public record CategoriaPresupuestoView(
    Long limitId,
    String categoria,
    BigDecimal limite,
    BigDecimal gastado,
    BigDecimal restante,
    EstadoDeCategoria.Estado estado
) {}
