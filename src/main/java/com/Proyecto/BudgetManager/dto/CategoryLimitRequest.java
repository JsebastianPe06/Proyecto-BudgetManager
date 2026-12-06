package com.Proyecto.BudgetManager.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CategoryLimitRequest(
    @NotBlank(message = "La categoría es obligatoria")
    String category,

    @NotNull(message = "El límite es obligatorio")
    @DecimalMin(value = "0.01", message = "El límite debe ser mayor a cero")
    BigDecimal limitAmount
) {}
