package com.Proyecto.BudgetManager;

import com.Proyecto.BudgetManager.integracion.IntegracionBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Prueba de humo: la aplicación arranca (Spring, Flyway y SQLite) con la base de datos de pruebas. */
class BudgetManagerApplicationTests extends IntegracionBase {

    @Test
    @DisplayName("El contexto de Spring arranca sin errores")
    void contextLoads() {
    }
}
