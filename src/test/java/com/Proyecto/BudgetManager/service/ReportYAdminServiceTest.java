package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.domain.domainTransaction.EvaluadorDeConsumo.NivelConciencia;
import com.Proyecto.BudgetManager.dto.MonthlyReport;
import com.Proyecto.BudgetManager.entity.SystemParameterEntity;
import com.Proyecto.BudgetManager.entity.TransactionEntity;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.SavingsTransactionRepository;
import com.Proyecto.BudgetManager.repository.SystemParameterRepository;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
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
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria (Mockito). Técnica: caja negra sobre el reporte mensual (FR-10)
 * y los parámetros del administrador (US-04).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ReportService y AdminService")
class ReportYAdminServiceTest {

    private static final String CORREO = "ana@unal.edu.co";

    @Nested
    @DisplayName("Reporte mensual")
    class Reporte {

        @Mock TransactionRepository transactions;
        @Mock SavingsTransactionRepository savingsTransactions;
        @InjectMocks ReportService service;

        private TransactionEntity gasto(boolean satisfecho, boolean planificado) {
            TransactionEntity t = new TransactionEntity();
            t.setType(TransactionType.GASTO);
            t.setSatisfied(satisfecho);
            t.setPlanned(planificado);
            return t;
        }

        @Test
        @DisplayName("Balance = ingresos - gastos - ahorrado, con gastos por categoría")
        void generateMonthlyReport_CalculaBalance() {
            when(transactions.sumAmountByUserAndTypeAndDateRange(CORREO, TransactionType.INGRESO, "2026-12-01", "2026-12-31"))
                    .thenReturn(new BigDecimal("2000000"));
            when(transactions.sumAmountByUserAndTypeAndDateRange(CORREO, TransactionType.GASTO, "2026-12-01", "2026-12-31"))
                    .thenReturn(new BigDecimal("500000"));
            when(savingsTransactions.sumSavingsByUserAndDateRange(CORREO, "2026-12-01", "2026-12-31"))
                    .thenReturn(new BigDecimal("300000"));
            when(transactions.sumExpensesByCategory(CORREO, "2026-12-01", "2026-12-31"))
                    .thenReturn(List.<Object[]>of(new Object[]{"OCIO", new BigDecimal("500000")}));

            MonthlyReport r = service.generateMonthlyReport(CORREO, 12, 2026);

            assertThat(r.balance()).isEqualByComparingTo("1200000");
            assertThat(r.expensesByCategory()).containsKey("OCIO");
        }

        @Test
        @DisplayName("Adivinación de errores: mes sin datos (sumas nulas) da todo en cero")
        void generateMonthlyReport_SinDatos_Ceros() {
            when(transactions.sumAmountByUserAndTypeAndDateRange(any(), any(), any(), any())).thenReturn(null);
            when(savingsTransactions.sumSavingsByUserAndDateRange(any(), any(), any())).thenReturn(null);
            when(transactions.sumExpensesByCategory(any(), any(), any())).thenReturn(List.of());

            MonthlyReport r = service.generateMonthlyReport(CORREO, 2, 2026);

            assertThat(r.balance()).isEqualByComparingTo("0");
            assertThat(r.expensesByCategory()).isEmpty();
        }

        @Test
        @DisplayName("Nivel de conciencia: ignora gastos planificados e ingresos")
        void getNivelConciencia_IgnoraPlanificadosEIngresos() {
            TransactionEntity ingreso = new TransactionEntity();
            ingreso.setType(TransactionType.INGRESO);
            ingreso.setSatisfied(false);
            when(transactions.findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDesc(CORREO, "2026-12-01", "2026-12-31"))
                    .thenReturn(List.of(gasto(true, false), gasto(true, false), gasto(true, false),
                            gasto(false, false),            // 1 de 4 realizados insatisfecho = 25 % -> MEDIO
                            gasto(false, true),             // planificado: no cuenta
                            ingreso));                      // ingreso: no cuenta

            assertThat(service.getNivelConciencia(CORREO, 12, 2026)).isEqualTo(NivelConciencia.MEDIO);
        }
    }

    @Nested
    @DisplayName("Parámetros del administrador")
    class Admin {

        @Mock SystemParameterRepository params;
        @InjectMocks AdminService service;

        @Test
        @DisplayName("Clave desconocida -> error")
        void upsertParameter_ClaveInvalida_Rechaza() {
            assertThatThrownBy(() -> service.upsertParameter("clave.inventada", "x"))
                    .isInstanceOf(BusinessException.class);
            verifyNoInteractions(params);
        }

        @Test
        @DisplayName("Texto vacío -> error de negocio con el mensaje del dominio")
        void upsertParameter_TextoVacio_Rechaza() {
            assertThatThrownBy(() -> service.upsertParameter("currency.base", "  "))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("vacío");
        }

        @Test
        @DisplayName("Parámetro existente: actualiza el valor")
        void upsertParameter_Existente_Actualiza() {
            SystemParameterEntity moneda = new SystemParameterEntity("currency.base", "USD");
            when(params.findById("currency.base")).thenReturn(Optional.of(moneda));

            service.upsertParameter("currency.base", "COP");

            assertThat(moneda.getValue()).isEqualTo("COP");
            verify(params).save(moneda);
        }

        @Test
        @DisplayName("Parámetro nuevo: lo crea")
        void upsertParameter_Nuevo_Crea() {
            when(params.findById("notification.text")).thenReturn(Optional.empty());

            service.upsertParameter("notification.text", "Hola");

            ArgumentCaptor<SystemParameterEntity> captor = ArgumentCaptor.forClass(SystemParameterEntity.class);
            verify(params).save(captor.capture());
            assertThat(captor.getValue().getKey()).isEqualTo("notification.text");
        }
    }
}
