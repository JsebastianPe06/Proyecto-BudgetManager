package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.domain.domainTransaction.ImpactoDeGasto;
import com.Proyecto.BudgetManager.entity.TransactionEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.enums.Priority;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria (Mockito). Técnicas: caja negra (US-01 registrar gasto) y
 * caja blanca: registrar() tiene 4 decisiones (usuario, monto, fecha, gasto realizado + saldo),
 * complejidad ciclomática V(G) = 4 + 1 = 5 -> al menos 5 casos que recorren caminos distintos.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionService - registrar ingresos y gastos")
class TransactionServiceTest {

    private static final String CORREO = "ana@unal.edu.co";

    @Mock TransactionRepository transactions;
    @Mock UserRepository users;
    @Mock CategoryService categories;
    @InjectMocks TransactionService service;

    private TransactionEntity movimiento(TransactionType tipo, String monto, boolean planificado) {
        TransactionEntity t = new TransactionEntity();
        t.setType(tipo);
        t.setAmount(new BigDecimal(monto));
        t.setCategory("ocio");
        t.setPriority(Priority.MEDIA);
        t.setTransactionDate("2026-12-11");
        t.setPlanned(planificado);
        return t;
    }

    private void usuarioYCategoriaValidos() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(new UserEntity()));
        when(categories.requireAvailable(CORREO, "ocio")).thenReturn("OCIO");
    }

    private void saldo(String ingresos, String gastos) {
        when(transactions.sumAmountByUserAndTypeAndDateRange(eq(CORREO), eq(TransactionType.INGRESO), anyString(), anyString()))
                .thenReturn(new BigDecimal(ingresos));
        when(transactions.sumAmountByUserAndTypeAndDateRange(eq(CORREO), eq(TransactionType.GASTO), anyString(), anyString()))
                .thenReturn(new BigDecimal(gastos));
    }

    @Test
    @DisplayName("Camino 1: usuario inexistente -> error")
    void registrar_UsuarioNoExiste_Lanza() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrar(CORREO, movimiento(TransactionType.GASTO, "10", false)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Camino 2: monto en cero -> error y no guarda (US-01 escenario 2)")
    void registrar_MontoCero_Lanza() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(new UserEntity()));

        assertThatThrownBy(() -> service.registrar(CORREO, movimiento(TransactionType.GASTO, "0", false)))
                .hasMessageContaining("mayor que cero");
        verify(transactions, never()).save(any());
    }

    @Test
    @DisplayName("Camino 3: ingreso -> se guarda sin evaluar saldo y con la categoría normalizada")
    void registrar_Ingreso_GuardaSinEvaluarSaldo() {
        usuarioYCategoriaValidos();
        TransactionEntity ingreso = movimiento(TransactionType.INGRESO, "2000000", false);

        ImpactoDeGasto impacto = service.registrar(CORREO, ingreso);

        assertThat(impacto).isNull();
        assertThat(ingreso.getCategory()).isEqualTo("OCIO");
        verify(transactions).save(ingreso);
        verify(transactions, never()).sumAmountByUserAndTypeAndDateRange(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Camino 4: gasto con saldo suficiente -> SEGURO y se guarda")
    void registrar_GastoConSaldo_Seguro() {
        usuarioYCategoriaValidos();
        saldo("1000", "0");

        ImpactoDeGasto impacto = service.registrar(CORREO, movimiento(TransactionType.GASTO, "100", false));

        assertThat(impacto.getEstado()).isEqualTo(ImpactoDeGasto.Estado.SEGURO);
        verify(transactions).save(any());
    }

    @Test
    @DisplayName("Gasto que deja menos del 10 % -> EN_RIESGO pero sí se guarda (el sistema avisa, no bloquea)")
    void registrar_GastoQueDejaPocoSaldo_EnRiesgoYGuarda() {
        usuarioYCategoriaValidos();
        saldo("1000", "0");

        ImpactoDeGasto impacto = service.registrar(CORREO, movimiento(TransactionType.GASTO, "950", false));

        assertThat(impacto.getEstado()).isEqualTo(ImpactoDeGasto.Estado.EN_RIESGO);
        verify(transactions).save(any());
    }

    @Test
    @DisplayName("Camino 5: gasto mayor al saldo -> error 'Saldo insuficiente' y no guarda")
    void registrar_GastoSinSaldo_Lanza() {
        usuarioYCategoriaValidos();
        saldo("1000", "800");   // saldo 200

        assertThatThrownBy(() -> service.registrar(CORREO, movimiento(TransactionType.GASTO, "200.01", false)))
                .hasMessageContaining("Saldo insuficiente");
        verify(transactions, never()).save(any());
    }

    @Test
    @DisplayName("Gasto planificado: no afecta el saldo, se guarda sin evaluar")
    void registrar_GastoPlanificado_NoEvaluaSaldo() {
        usuarioYCategoriaValidos();

        ImpactoDeGasto impacto = service.registrar(CORREO, movimiento(TransactionType.GASTO, "999999", true));

        assertThat(impacto).isNull();
        verify(transactions).save(any());
    }

    @Test
    @DisplayName("Adivinación de errores: sin fecha se usa la de hoy")
    void registrar_SinFecha_UsaHoy() {
        usuarioYCategoriaValidos();
        TransactionEntity ingreso = movimiento(TransactionType.INGRESO, "100", false);
        ingreso.setTransactionDate(null);

        service.registrar(CORREO, ingreso);

        assertThat(ingreso.getTransactionDate()).isEqualTo(java.time.LocalDate.now().toString());
    }

    @Test
    @DisplayName("Saldo = ingresos - gastos; si no hay datos es cero")
    void calcularSaldoActual_SinDatos_Cero() {
        when(transactions.sumAmountByUserAndTypeAndDateRange(eq(CORREO), any(), anyString(), anyString()))
                .thenReturn(null);

        assertThat(service.calcularSaldoActual(CORREO)).isEqualByComparingTo("0");
    }
}
