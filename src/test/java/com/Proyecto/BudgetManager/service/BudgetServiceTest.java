package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.domain.domainBudget.EstadoDeCategoria.Estado;
import com.Proyecto.BudgetManager.dto.BudgetRequest;
import com.Proyecto.BudgetManager.dto.BudgetUpdateRequest;
import com.Proyecto.BudgetManager.dto.CategoriaPresupuestoView;
import com.Proyecto.BudgetManager.dto.CategoryLimitRequest;
import com.Proyecto.BudgetManager.dto.LimitUpdateRequest;
import com.Proyecto.BudgetManager.dto.ResumenPresupuesto;
import com.Proyecto.BudgetManager.entity.BudgetEntity;
import com.Proyecto.BudgetManager.entity.CategoryLimitEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.BudgetRepository;
import com.Proyecto.BudgetManager.repository.CategoryLimitRepository;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria (Mockito). Técnicas:
 *  - Tabla de decisión para agregar un límite (¿hay presupuesto? ¿categoría existe? ¿repetida? ¿cabe en el total?)
 *  - Valores límite: la suma de límites igual al total sí cabe; un centavo más no.
 * Requisitos: FR-09 y US-03.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BudgetService - presupuesto mensual y límites por categoría")
class BudgetServiceTest {

    private static final String CORREO = "ana@unal.edu.co";

    @Mock BudgetRepository budgets;
    @Mock CategoryLimitRepository limits;
    @Mock UserRepository users;
    @Mock TransactionRepository transactions;
    @Mock CategoryService categories;
    @InjectMocks BudgetService service;

    private BudgetEntity presupuesto;

    @BeforeEach
    void setUp() {
        presupuesto = new BudgetEntity();
        presupuesto.setId(1L);
        presupuesto.setMonth(12);
        presupuesto.setYear(2026);
        presupuesto.setTotalAmount(new BigDecimal("1000000"));
        presupuesto.setUser(new UserEntity());
    }

    private static BigDecimal b(String v) { return new BigDecimal(v); }

    private CategoryLimitEntity limite(long id, String categoria, String monto) {
        CategoryLimitEntity l = new CategoryLimitEntity();
        l.setId(id);
        l.setCategory(categoria);
        l.setLimitAmount(b(monto));
        l.setBudget(presupuesto);
        presupuesto.getCategoryLimits().add(l);
        return l;
    }

    private void existePresupuestoDeDiciembre() {
        when(budgets.findByUserEmailAndMonthAndYear(CORREO, 12, 2026)).thenReturn(Optional.of(presupuesto));
    }

    @Nested
    @DisplayName("Crear, editar y eliminar el presupuesto")
    class Presupuesto {

        @Test
        @DisplayName("Crear: guarda mes, año, total y dueño")
        void createBudget_Nuevo_Guarda() {
            UserEntity ana = new UserEntity();
            when(budgets.findByUserEmailAndMonthAndYear(CORREO, 12, 2026)).thenReturn(Optional.empty());
            when(users.findByEmail(CORREO)).thenReturn(Optional.of(ana));

            service.createBudget(CORREO, new BudgetRequest(12, 2026, b("1000000")));

            ArgumentCaptor<BudgetEntity> captor = ArgumentCaptor.forClass(BudgetEntity.class);
            verify(budgets).save(captor.capture());
            assertThat(captor.getValue().getMonth()).isEqualTo(12);
            assertThat(captor.getValue().getYear()).isEqualTo(2026);
            assertThat(captor.getValue().getUser()).isSameAs(ana);
        }

        @Test
        @DisplayName("US-03 escenario 2: un segundo presupuesto para el mismo mes se rechaza")
        void createBudget_MesRepetido_Rechaza() {
            existePresupuestoDeDiciembre();

            assertThatThrownBy(() -> service.createBudget(CORREO, new BudgetRequest(12, 2026, b("5"))))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Ya existe");
            verify(budgets, never()).save(any());
        }

        @Test
        @DisplayName("Presupuesto de otro usuario -> 'no existe' (el repositorio filtra por dueño)")
        void getOwnedBudget_Ajeno_Lanza() {
            when(budgets.findByIdAndUserEmail(1L, CORREO)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getOwnedBudget(CORREO, 1L)).hasMessageContaining("no existe");
        }

        @Test
        @DisplayName("Valor límite: el nuevo total puede ser igual a lo asignado")
        void updateBudgetTotal_IgualALoAsignado_Acepta() {
            limite(10, "OCIO", "600000");
            limite(11, "NECESIDADES", "300000");
            when(budgets.findByIdAndUserEmail(1L, CORREO)).thenReturn(Optional.of(presupuesto));

            service.updateBudgetTotal(CORREO, 1L, new BudgetUpdateRequest(b("900000")));

            assertThat(presupuesto.getTotalAmount()).isEqualByComparingTo("900000");
            verify(budgets).save(presupuesto);
        }

        @Test
        @DisplayName("Valor límite: un centavo menos que lo asignado se rechaza")
        void updateBudgetTotal_MenorQueLoAsignado_Rechaza() {
            limite(10, "OCIO", "600000");
            limite(11, "NECESIDADES", "300000");
            when(budgets.findByIdAndUserEmail(1L, CORREO)).thenReturn(Optional.of(presupuesto));

            assertThatThrownBy(() -> service.updateBudgetTotal(CORREO, 1L, new BudgetUpdateRequest(b("899999.99"))))
                    .hasMessageContaining("menor que lo asignado");
            assertThat(presupuesto.getTotalAmount()).isEqualByComparingTo("1000000");
        }

        @Test
        @DisplayName("Eliminar borra el presupuesto del usuario")
        void deleteBudget_Propio_Borra() {
            when(budgets.findByIdAndUserEmail(1L, CORREO)).thenReturn(Optional.of(presupuesto));

            service.deleteBudget(CORREO, 1L);

            verify(budgets).delete(presupuesto);
        }
    }

    @Nested
    @DisplayName("Tabla de decisión: agregar un límite por categoría")
    class AgregarLimite {

        @Test
        @DisplayName("R1: no hay presupuesto ese mes -> error")
        void addCategoryLimit_SinPresupuesto_Rechaza() {
            when(budgets.findByUserEmailAndMonthAndYear(CORREO, 1, 2027)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.addCategoryLimit(CORREO, 1, 2027, new CategoryLimitRequest("OCIO", b("1"))))
                    .hasMessageContaining("Primero debes crear");
        }

        @Test
        @DisplayName("R2: la categoría no existe -> error (lo lanza CategoryService)")
        void addCategoryLimit_CategoriaInexistente_Rechaza() {
            existePresupuestoDeDiciembre();
            when(categories.requireAvailable(CORREO, "INVENTADA")).thenThrow(new BusinessException("no existe"));

            assertThatThrownBy(() -> service.addCategoryLimit(CORREO, 12, 2026, new CategoryLimitRequest("INVENTADA", b("1"))))
                    .hasMessageContaining("no existe");
            verify(budgets, never()).save(any());
        }

        @Test
        @DisplayName("R3: la categoría ya tiene límite -> error (US-03 escenario 2)")
        void addCategoryLimit_Repetida_Rechaza() {
            limite(10, "OCIO", "200000");
            existePresupuestoDeDiciembre();
            when(categories.requireAvailable(CORREO, "ocio")).thenReturn("OCIO");

            assertThatThrownBy(() -> service.addCategoryLimit(CORREO, 12, 2026, new CategoryLimitRequest("ocio", b("1"))))
                    .hasMessageContaining("ya tiene un límite");
        }

        @Test
        @DisplayName("R4: la suma superaría el total -> error")
        void addCategoryLimit_SuperaElTotal_Rechaza() {
            limite(10, "OCIO", "200000");
            existePresupuestoDeDiciembre();
            when(categories.requireAvailable(CORREO, "NECESIDADES")).thenReturn("NECESIDADES");

            assertThatThrownBy(() -> service.addCategoryLimit(CORREO, 12, 2026,
                    new CategoryLimitRequest("NECESIDADES", b("800000.01"))))
                    .hasMessageContaining("superan el presupuesto total");
            assertThat(presupuesto.getCategoryLimits()).hasSize(1);
        }

        @Test
        @DisplayName("R5: todo válido (suma exactamente igual al total) -> se agrega")
        void addCategoryLimit_Valido_Agrega() {
            limite(10, "OCIO", "200000");
            existePresupuestoDeDiciembre();
            when(categories.requireAvailable(CORREO, "necesidades")).thenReturn("NECESIDADES");

            service.addCategoryLimit(CORREO, 12, 2026, new CategoryLimitRequest("necesidades", b("800000")));

            assertThat(presupuesto.getCategoryLimits()).extracting(CategoryLimitEntity::getCategory)
                    .containsExactly("OCIO", "NECESIDADES");
            verify(budgets).save(presupuesto);
        }
    }

    @Nested
    @DisplayName("Editar y eliminar límites")
    class EditarLimite {

        @Test
        @DisplayName("Al editar, el propio límite no cuenta dos veces en la suma")
        void updateCategoryLimit_ExcluyeElPropio_Acepta() {
            CategoryLimitEntity ocio = limite(10, "OCIO", "600000");
            limite(11, "NECESIDADES", "300000");
            when(limits.findByIdAndBudgetUserEmail(10L, CORREO)).thenReturn(Optional.of(ocio));

            service.updateCategoryLimit(CORREO, 10L, new LimitUpdateRequest(b("700000"))); // 700.000 + 300.000 = total

            assertThat(ocio.getLimitAmount()).isEqualByComparingTo("700000");
            verify(limits).save(ocio);
        }

        @Test
        @DisplayName("Editar a un valor que no cabe -> error y no cambia")
        void updateCategoryLimit_NoCabe_Rechaza() {
            CategoryLimitEntity ocio = limite(10, "OCIO", "600000");
            limite(11, "NECESIDADES", "300000");
            when(limits.findByIdAndBudgetUserEmail(10L, CORREO)).thenReturn(Optional.of(ocio));

            assertThatThrownBy(() -> service.updateCategoryLimit(CORREO, 10L, new LimitUpdateRequest(b("700000.01"))))
                    .isInstanceOf(BusinessException.class);
            assertThat(ocio.getLimitAmount()).isEqualByComparingTo("600000");
        }

        @Test
        @DisplayName("Límite de otro usuario -> 'no existe'")
        void getOwnedLimit_Ajeno_Lanza() {
            when(limits.findByIdAndBudgetUserEmail(99L, CORREO)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getOwnedLimit(CORREO, 99L)).hasMessageContaining("no existe");
        }

        @Test
        @DisplayName("Eliminar quita el límite del presupuesto")
        void deleteCategoryLimit_Propio_LoQuita() {
            CategoryLimitEntity ocio = limite(10, "OCIO", "600000");
            limite(11, "NECESIDADES", "300000");
            when(limits.findByIdAndBudgetUserEmail(10L, CORREO)).thenReturn(Optional.of(ocio));

            service.deleteCategoryLimit(CORREO, 10L);

            assertThat(presupuesto.getCategoryLimits()).extracting(CategoryLimitEntity::getCategory)
                    .containsExactly("NECESIDADES");
            verify(budgets).save(presupuesto);
        }

        @Test
        @DisplayName("Devuelve mes y año del presupuesto del límite (para volver a la vista correcta)")
        void getMesAnioDelLimite_DevuelveMesYAnio() {
            CategoryLimitEntity ocio = limite(10, "OCIO", "600000");
            when(limits.findByIdAndBudgetUserEmail(10L, CORREO)).thenReturn(Optional.of(ocio));

            assertThat(service.getMesAnioDelLimite(CORREO, 10L)).containsExactly(12, 2026);
        }
    }

    @Nested
    @DisplayName("Consultas para las vistas")
    class Consultas {

        @Test
        @DisplayName("Filas ordenadas por categoría con gastado, restante y estado")
        void getCategoryRows_CalculaEstados() {
            limite(10, "OCIO", "200000");
            limite(11, "NECESIDADES", "500000");
            existePresupuestoDeDiciembre();
            when(transactions.sumAmountByUserAndCategoryAndDateRange(eq(CORREO), eq("OCIO"), anyString(), anyString()))
                    .thenReturn(b("185000"));
            when(transactions.sumAmountByUserAndCategoryAndDateRange(eq(CORREO), eq("NECESIDADES"), anyString(), anyString()))
                    .thenReturn(null);   // sin gastos

            List<CategoriaPresupuestoView> filas = service.getCategoryRows(CORREO, 12, 2026);

            assertThat(filas).extracting(CategoriaPresupuestoView::categoria).containsExactly("NECESIDADES", "OCIO");
            assertThat(filas.get(0).estado()).isEqualTo(Estado.SEGURO);
            assertThat(filas.get(1).estado()).isEqualTo(Estado.EN_RIESGO);
            assertThat(filas.get(1).restante()).isEqualByComparingTo("15000");
        }

        @Test
        @DisplayName("Usa las fechas del mes completo (1 al 31 de diciembre)")
        void getCategoryRows_UsaRangoDelMes() {
            limite(10, "OCIO", "200000");
            existePresupuestoDeDiciembre();
            when(transactions.sumAmountByUserAndCategoryAndDateRange(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);

            service.getCategoryRows(CORREO, 12, 2026);

            verify(transactions).sumAmountByUserAndCategoryAndDateRange(CORREO, "OCIO", "2026-12-01", "2026-12-31");
        }

        @Test
        @DisplayName("Resumen general: total, gastado, restante, asignado y estado")
        void getResumen_CalculaTotales() {
            limite(10, "OCIO", "200000");
            limite(11, "NECESIDADES", "500000");
            existePresupuestoDeDiciembre();
            when(transactions.sumAmountByUserAndTypeAndDateRange(CORREO, TransactionType.GASTO, "2026-12-01", "2026-12-31"))
                    .thenReturn(b("300000"));

            ResumenPresupuesto r = service.getResumen(CORREO, 12, 2026);

            assertThat(r.gastado()).isEqualByComparingTo("300000");
            assertThat(r.restante()).isEqualByComparingTo("700000");
            assertThat(r.asignadoEnCategorias()).isEqualByComparingTo("700000");
            assertThat(r.estado()).isEqualTo(Estado.SEGURO);
        }

        @Test
        @DisplayName("Sin presupuesto: resumen nulo, filas y estados vacíos")
        void consultas_SinPresupuesto_Vacias() {
            when(budgets.findByUserEmailAndMonthAndYear(CORREO, 3, 2026)).thenReturn(Optional.empty());

            assertThat(service.getResumen(CORREO, 3, 2026)).isNull();
            assertThat(service.getCategoryRows(CORREO, 3, 2026)).isEmpty();
            assertThat(service.getCategoryStatus(CORREO, 3, 2026)).isEmpty();
        }

        @Test
        @DisplayName("El dashboard recibe los estados en orden por categoría")
        void getCategoryStatus_Ordenado() {
            limite(10, "OCIO", "200000");
            limite(11, "CULTURA", "100000");
            existePresupuestoDeDiciembre();
            when(transactions.sumAmountByUserAndCategoryAndDateRange(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);

            assertThat(service.getCategoryStatus(CORREO, 12, 2026).keySet()).containsExactly("CULTURA", "OCIO");
        }
    }
}
