package com.Proyecto.BudgetManager.domain;

import com.Proyecto.BudgetManager.domain.domainBudget.NombreDeCategoria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nivel: Unitaria. Técnicas: Caja negra (valores límite de longitud 2-30)
 * y basada en experiencia (adivinación de errores: espacios, tildes, símbolos, nulos).
 */
@DisplayName("NombreDeCategoria - normalización y validación de nombres")
class NombreDeCategoriaTest {

    @Test
    @DisplayName("Normaliza: quita espacios sobrantes y pasa a mayúsculas, respetando tildes")
    void normalizar_TextoDesordenado_QuedaLimpio() {
        assertThat(NombreDeCategoria.normalizar("  comida   rápida ")).isEqualTo("COMIDA RÁPIDA");
    }

    @Test
    @DisplayName("Adivinación de errores: nombre nulo se convierte en texto vacío")
    void normalizar_Nulo_DevuelveVacio() {
        assertThat(NombreDeCategoria.normalizar(null)).isEmpty();
    }

    @ParameterizedTest(name = "válido: \"{0}\"")
    @ValueSource(strings = {
            "AB",                                 // longitud mínima (2)
            "TRANSPORTE",
            "COMIDA RÁPIDA",                      // tildes y espacio
            "UNIVERSIDAD 2026",                   // números
            "ABCDEFGHIJABCDEFGHIJABCDEFGHIJ"      // longitud máxima (30)
    })
    void esValido_NombresValidos_True(String nombre) {
        assertThat(NombreDeCategoria.esValido(nombre)).isTrue();
    }

    @ParameterizedTest(name = "inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {
            "A",                                  // longitud 1 (debajo del mínimo)
            "ABCDEFGHIJABCDEFGHIJABCDEFGHIJK",    // longitud 31 (encima del máximo)
            "HOLA!",                              // símbolo
            "<SCRIPT>",                           // intento de inyección HTML
            "OCIO;DROP"                           // carácter especial
    })
    void esValido_NombresInvalidos_False(String nombre) {
        assertThat(NombreDeCategoria.esValido(nombre)).isFalse();
    }
}
