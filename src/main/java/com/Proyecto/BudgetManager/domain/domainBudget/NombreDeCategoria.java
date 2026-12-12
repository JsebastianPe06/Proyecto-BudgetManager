package com.Proyecto.BudgetManager.domain.domainBudget;

import java.util.Locale;

/**
 * Regla pura: cómo se escribe y qué es válido como nombre de categoría.
 * Los nombres se guardan en MAYÚSCULAS y sin espacios repetidos, igual que
 * las categorías del sistema (NECESIDADES, OCIO, CULTURA, EXTRAS).
 */
public final class NombreDeCategoria {

    public static final int MIN = 2;
    public static final int MAX = 30;

    private NombreDeCategoria() {}

    /** "  comida   rápida " -> "COMIDA RÁPIDA". Devuelve "" si viene null. */
    public static String normalizar(String nombre) {
        if (nombre == null) return "";
        return nombre.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }

    /** Solo letras (con tildes), números y espacios, entre MIN y MAX caracteres. */
    public static boolean esValido(String nombreNormalizado) {
        return nombreNormalizado != null
                && nombreNormalizado.length() >= MIN
                && nombreNormalizado.length() <= MAX
                && nombreNormalizado.matches("[\\p{L}\\p{N} ]+");
    }
}
