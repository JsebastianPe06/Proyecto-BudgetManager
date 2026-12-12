package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.dto.SavingsGoalRequest;
import com.Proyecto.BudgetManager.entity.SavingsGoalEntity;
import com.Proyecto.BudgetManager.entity.SavingsTransactionEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.SavingsGoalRepository;
import com.Proyecto.BudgetManager.repository.SavingsTransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria (Mockito). Técnica: Tabla de decisión para cerrarMesYAbonar (FR-08):
 * ¿monto > 0? ¿meta ya completada? ¿monto <= sobrante del mes? ¿monto <= lo que falta?
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SavingsGoalService - metas de ahorro y aportes")
class SavingsGoalServiceTest {

    private static final String CORREO = "ana@unal.edu.co";

    @Mock SavingsGoalRepository goals;
    @Mock UserRepository users;
    @Mock SavingsTransactionRepository savingsTransactions;
    @InjectMocks SavingsGoalService service;

    private SavingsGoalEntity meta;

    @BeforeEach
    void setUp() {
        UserEntity ana = new UserEntity();
        ana.setEmail(CORREO);
        meta = new SavingsGoalEntity();
        meta.setId(5L);
        meta.setUser(ana);
        meta.setName("Viaje");
        meta.setTargetAmount(new BigDecimal("1000"));
        meta.setCurrentAmount(new BigDecimal("400"));   // faltan 600
    }

    private static BigDecimal b(String v) { return new BigDecimal(v); }

    private void existeLaMeta() {
        when(goals.findById(5L)).thenReturn(Optional.of(meta));
    }

    @Test
    @DisplayName("Crear meta: empieza en cero")
    void createGoal_EmpiezaEnCero() {
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(new UserEntity()));

        service.createGoal(CORREO, new SavingsGoalRequest("Viaje", b("1000"), "2027-06-30"));

        ArgumentCaptor<SavingsGoalEntity> captor = ArgumentCaptor.forClass(SavingsGoalEntity.class);
        verify(goals).save(captor.capture());
        assertThat(captor.getValue().getCurrentAmount()).isEqualByComparingTo("0");
        assertThat(captor.getValue().getName()).isEqualTo("Viaje");
    }

    @Test
    @DisplayName("Abonar: suma a la meta y guarda el historial")
    void addFunds_Valido_SumaYRegistraHistorial() {
        existeLaMeta();

        service.addFunds(CORREO, 5L, b("100"));

        assertThat(meta.getCurrentAmount()).isEqualByComparingTo("500");
        ArgumentCaptor<SavingsTransactionEntity> captor = ArgumentCaptor.forClass(SavingsTransactionEntity.class);
        verify(savingsTransactions).save(captor.capture());
        assertThat(captor.getValue().getAmount()).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Abonar 0 -> error sin consultar la meta")
    void addFunds_MontoCero_Rechaza() {
        assertThatThrownBy(() -> service.addFunds(CORREO, 5L, BigDecimal.ZERO))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(goals);
    }

    @Test
    @DisplayName("Abonar a la meta de otra persona -> sin permiso")
    void addFunds_MetaAjena_Rechaza() {
        existeLaMeta();

        assertThatThrownBy(() -> service.addFunds("intruso@x.co", 5L, b("100")))
                .hasMessageContaining("permiso");
        verify(goals, never()).save(any());
    }

    @Test
    @DisplayName("R1: monto en cero -> error")
    void cerrarMes_MontoCero_Rechaza() {
        assertThatThrownBy(() -> service.cerrarMesYAbonar(CORREO, b("1000"), BigDecimal.ZERO, 5L))
                .hasMessageContaining("mayor a cero");
    }

    @Test
    @DisplayName("R2: meta ya completada -> error")
    void cerrarMes_MetaCompleta_Rechaza() {
        meta.setCurrentAmount(b("1000"));
        existeLaMeta();

        assertThatThrownBy(() -> service.cerrarMesYAbonar(CORREO, b("500"), b("10"), 5L))
                .hasMessageContaining("completada");
    }

    @Test
    @DisplayName("R3: abonar más de lo que sobró en el mes -> error")
    void cerrarMes_MasQueElSobrante_Rechaza() {
        existeLaMeta();

        assertThatThrownBy(() -> service.cerrarMesYAbonar(CORREO, b("300"), b("300.01"), 5L))
                .hasMessageContaining("balance mensual");
    }

    @Test
    @DisplayName("R4: abonar más de lo que falta -> error")
    void cerrarMes_MasQueLoQueFalta_Rechaza() {
        existeLaMeta();

        assertThatThrownBy(() -> service.cerrarMesYAbonar(CORREO, b("5000"), b("600.01"), 5L))
                .hasMessageContaining("Faltan $600");
    }

    @Test
    @DisplayName("R5: valor límite, abonar exactamente lo que falta -> completa la meta")
    void cerrarMes_ExactamenteLoQueFalta_CompletaLaMeta() {
        existeLaMeta();

        service.cerrarMesYAbonar(CORREO, b("600"), b("600"), 5L);

        assertThat(meta.getCurrentAmount()).isEqualByComparingTo("1000");
        assertThat(service.getProgress(meta).isCompletada()).isTrue();
        verify(savingsTransactions).save(any());
    }
}
