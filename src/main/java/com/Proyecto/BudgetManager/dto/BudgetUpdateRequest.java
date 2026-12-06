package com.Proyecto.BudgetManager.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Formulario "Editar presupuesto": solo cambia el monto total (el mes y el año no se editan). */
public record BudgetUpdateRequest(
    @NotNull(message = "El monto total es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
    BigDecimal totalAmount
) {}
