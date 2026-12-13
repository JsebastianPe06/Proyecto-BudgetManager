package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.entity.AdminActionLogEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.AdminActionLogRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock
    private UserRepository users;
    @Mock
    private AdminActionLogRepository logs;
    @Mock
    private Clock clock;
    @InjectMocks
    private AdminService adminService;
    private UserEntity adminUser;
    private UserEntity normalUser;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2024-01-01T12:00:00Z"), ZoneId.of("UTC"));
        adminUser = new UserEntity();
        adminUser.setId(1L);
        adminUser.setEmail("admin@test.com");
        adminUser.setRole("ADMIN");
        normalUser = new UserEntity();
        normalUser.setId(2L);
        normalUser.setEmail("user@test.com");
        normalUser.setRole("USER");
        // Usamos reflexión o simplemente re-inyectamos el clock simulado
        adminService = new AdminService(users, logs, fixedClock);
    }

    // PRUEBAS DE DESBLOQUEO
    @Test
    void unlockUser_Exito() {
        normalUser.setLockedUntil(java.time.LocalDateTime.now());
        normalUser.setFailedAttempts(5);
        when(users.findById(2L)).thenReturn(Optional.of(normalUser));
        adminService.unlockUser("admin@test.com", 2L);
        assertNull(normalUser.getLockedUntil());
        assertEquals(0, normalUser.getFailedAttempts());
        verify(users).save(normalUser);
        verify(logs).save(any(AdminActionLogEntity.class));
    }

    @Test
    void unlockUser_UsuarioNoEncontrado() {
        when(users.findById(99L)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> adminService.unlockUser("admin@test.com", 99L));
    }

    // PRUEBAS DE CAMBIO DE ROL
    @Test
    void changeRole_Exito() {
        when(users.findById(2L)).thenReturn(Optional.of(normalUser));
        when(users.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
        adminService.changeRole("admin@test.com", 2L, "ADMIN");
        assertEquals("ADMIN", normalUser.getRole());
        verify(users).save(normalUser);
        verify(logs).save(any(AdminActionLogEntity.class));
    }

    @Test
    void changeRole_RolInvalido() {
        assertThrows(BusinessException.class, () -> adminService.changeRole("admin@test.com", 2L, "SUPERADMIN"));
    }

    @Test
    void changeRole_NoPuedeCambiarSuPropioRol() {
        when(users.findById(1L)).thenReturn(Optional.of(adminUser));
        when(users.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
        BusinessException ex = assertThrows(BusinessException.class, 
                () -> adminService.changeRole("admin@test.com", 1L, "USER"));
        assertTrue(ex.getMessage().contains("propio rol"));
    }

    @Test
    void changeRole_NoPuedeDegradarAlUltimoAdmin() {
        UserEntity targetAdmin = new UserEntity();
        targetAdmin.setId(2L);
        targetAdmin.setEmail("target@test.com");
        targetAdmin.setRole("ADMIN");
        when(users.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
        when(users.findById(2L)).thenReturn(Optional.of(targetAdmin));
        when(users.findAll()).thenReturn(List.of(targetAdmin)); 
        BusinessException ex = assertThrows(BusinessException.class, 
                () -> adminService.changeRole("admin@test.com", 2L, "USER"));
        assertTrue(ex.getMessage().contains("administrador") || ex.getMessage().contains("admin"), 
                "El mensaje fue: " + ex.getMessage());
    }

    // PRUEBAS DE ELIMINACIÓN
    @Test
    void deleteUser_Exito() {
        when(users.findById(2L)).thenReturn(Optional.of(normalUser));
        when(users.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
        adminService.deleteUser("admin@test.com", 2L);
        verify(users).delete(normalUser);
        verify(logs).save(any(AdminActionLogEntity.class));
    }

    @Test
    void deleteUser_NoPuedeEliminarseASiMismo() {
        when(users.findById(1L)).thenReturn(Optional.of(adminUser));
        when(users.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
        BusinessException ex = assertThrows(BusinessException.class, 
                () -> adminService.deleteUser("admin@test.com", 1L));
        assertTrue(ex.getMessage().contains("propia cuenta"));
    }

    @Test
    void deleteUser_NoPuedeEliminarAlUltimoAdmin() {
        UserEntity targetAdmin = new UserEntity();
        targetAdmin.setId(2L);
        targetAdmin.setEmail("target@test.com");
        targetAdmin.setRole("ADMIN");
        when(users.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
        when(users.findById(2L)).thenReturn(Optional.of(targetAdmin));
        when(users.findAll()).thenReturn(List.of(targetAdmin)); 
        BusinessException ex = assertThrows(BusinessException.class, 
                () -> adminService.deleteUser("admin@test.com", 2L));
        assertTrue(ex.getMessage().contains("último administrador"));
    }


    // PRUEBAS DE HISTORIAL
    @Test
    void getHistorial_RetornaLista() {
        when(logs.findAllByOrderByTimestampDesc()).thenReturn(List.of(new AdminActionLogEntity()));
        List<AdminActionLogEntity> result = adminService.getHistorial();
        assertFalse(result.isEmpty());
    }
}
