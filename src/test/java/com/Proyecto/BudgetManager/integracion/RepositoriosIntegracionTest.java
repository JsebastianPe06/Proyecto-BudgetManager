package com.Proyecto.BudgetManager.integracion;

import com.Proyecto.BudgetManager.entity.BudgetEntity;
import com.Proyecto.BudgetManager.entity.CategoryEntity;
import com.Proyecto.BudgetManager.entity.CategoryLimitEntity;
import com.Proyecto.BudgetManager.entity.TransactionEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.enums.Priority;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.repository.BudgetRepository;
import com.Proyecto.BudgetManager.repository.CategoryLimitRepository;
import com.Proyecto.BudgetManager.repository.CategoryRepository;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nivel: Integración. Prueba repositorios + consultas JPQL + migraciones Flyway contra una SQLite real.
 * Verifica lo que un mock no puede: que las consultas SQL filtren bien por usuario, fecha y planificado.
 */
@Transactional
@DisplayName("Integración: repositorios contra SQLite")
class RepositoriosIntegracionTest extends IntegracionBase {

    @Autowired UserRepository users;
    @Autowired CategoryRepository categories;
    @Autowired TransactionRepository transactions;
    @Autowired BudgetRepository budgets;
    @Autowired CategoryLimitRepository limits;

    private UserEntity ana;
    private UserEntity beto;

    @BeforeEach
    void setUp() {
        ana = usuario();
        beto = usuario();
    }

    private UserEntity usuario() {
        UserEntity u = new UserEntity();
        u.setEmail(UUID.randomUUID() + "@test.co");
        u.setFullName("Prueba");
        u.setPasswordHash("HASH");
        u.setRole("USER");
        return users.save(u);
    }

    private void movimiento(UserEntity u, TransactionType tipo, String monto, String categoria,
                            String fecha, boolean planificado) {
        TransactionEntity t = new TransactionEntity();
        t.setUser(u);
        t.setType(tipo);
        t.setAmount(new BigDecimal(monto));
        t.setCategory(categoria);
        t.setPriority(Priority.MEDIA);
        t.setTransactionDate(fecha);
        t.setPlanned(planificado);
        transactions.save(t);
    }

    @Test
    @DisplayName("La migración V8 crea las 4 categorías del sistema")
    void migracionV8_CreaCategoriasDelSistema() {
        assertThat(categories.findAvailableFor(ana.getEmail()))
                .extracting(CategoryEntity::getName)
                .contains("CULTURA", "EXTRAS", "NECESIDADES", "OCIO");
    }

    @Test
    @DisplayName("Una categoría personal solo la ve su dueño")
    void categoriaPersonal_SoloLaVeSuDueno() {
        CategoryEntity transporte = new CategoryEntity();
        transporte.setUser(ana);
        transporte.setName("TRANSPORTE");
        categories.save(transporte);

        assertThat(categories.countAvailableByName(ana.getEmail(), "TRANSPORTE")).isEqualTo(1);
        assertThat(categories.countAvailableByName(beto.getEmail(), "TRANSPORTE")).isZero();
        assertThat(categories.countAvailableByName(beto.getEmail(), "OCIO")).isEqualTo(1);
        assertThat(categories.findByIdAndUserEmail(transporte.getId(), beto.getEmail())).isEmpty();
    }

    @Test
    @DisplayName("La suma de gastos excluye planificados, otros meses, ingresos y otros usuarios")
    void sumaDeGastos_FiltraCorrectamente() {
        movimiento(ana, TransactionType.GASTO, "100", "OCIO", "2026-12-01", false);    // cuenta (primer día)
        movimiento(ana, TransactionType.GASTO, "50", "OCIO", "2026-12-31", false);     // cuenta (último día)
        movimiento(ana, TransactionType.GASTO, "999", "OCIO", "2026-12-15", true);     // planificado: no
        movimiento(ana, TransactionType.GASTO, "777", "OCIO", "2027-01-01", false);    // otro mes: no
        movimiento(ana, TransactionType.INGRESO, "5000", "OCIO", "2026-12-10", false); // ingreso: no
        movimiento(beto, TransactionType.GASTO, "888", "OCIO", "2026-12-10", false);   // otro usuario: no

        assertThat(transactions.sumAmountByUserAndTypeAndDateRange(
                ana.getEmail(), TransactionType.GASTO, "2026-12-01", "2026-12-31")).isEqualByComparingTo("150");
        assertThat(transactions.sumAmountByUserAndCategoryAndDateRange(
                ana.getEmail(), "OCIO", "2026-12-01", "2026-12-31")).isEqualByComparingTo("150");
        assertThat(transactions.countByUserEmailAndCategory(ana.getEmail(), "OCIO")).isEqualTo(5);
    }

    @Test
    @DisplayName("Un presupuesto y sus límites solo los encuentra su dueño")
    void presupuestoYLimites_SoloDelDueno() {
        BudgetEntity presupuesto = new BudgetEntity();
        presupuesto.setUser(ana);
        presupuesto.setMonth(12);
        presupuesto.setYear(2026);
        presupuesto.setTotalAmount(new BigDecimal("1000000"));
        CategoryLimitEntity ocio = new CategoryLimitEntity();
        ocio.setBudget(presupuesto);
        ocio.setCategory("OCIO");
        ocio.setLimitAmount(new BigDecimal("200000"));
        presupuesto.getCategoryLimits().add(ocio);
        budgets.save(presupuesto);   // el límite se guarda en cascada

        assertThat(budgets.findByIdAndUserEmail(presupuesto.getId(), ana.getEmail())).isPresent();
        assertThat(budgets.findByIdAndUserEmail(presupuesto.getId(), beto.getEmail())).isEmpty();
        assertThat(limits.findByIdAndBudgetUserEmail(ocio.getId(), ana.getEmail())).isPresent();
        assertThat(limits.findByIdAndBudgetUserEmail(ocio.getId(), beto.getEmail())).isEmpty();
        assertThat(limits.countByBudgetUserEmailAndCategory(ana.getEmail(), "OCIO")).isEqualTo(1);
    }
}
