package com.Proyecto.BudgetManager.integracion;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Base de las pruebas de integración y de sistema: levanta la aplicación completa
 * (Spring + Flyway + SQLite) pero con una base de datos SOLO de pruebas en target/,
 * así nunca se toca la base de datos de desarrollo.
 * Cada prueba es @Transactional en su clase: al terminar se deshacen sus cambios.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:sqlite:./target/test-db/budgetmanager-test.db",
        "app.backup.dir=./target/test-backups",
        "spring.jpa.show-sql=false",
        "logging.level.org.springframework.security=INFO"
})
@AutoConfigureMockMvc
public abstract class IntegracionBase {
}
