package com.Proyecto.BudgetManager.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Formulario "Editar límite de categoría": solo cambia el monto (la categoría no se edita). */
public record LimitUpdateRequest(
    @NotNull(message = "El límite es obligatorio")
    @DecimalMin(value = "0.01", message = "El límite debe ser mayor a cero")
    BigDecimal limitAmount
) {}
