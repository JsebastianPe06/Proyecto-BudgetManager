package com.Proyecto.BudgetManager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formulario "Nueva categoría". */
public record CategoryRequest(
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 30, message = "Máximo 30 caracteres")
    String name
) {}
