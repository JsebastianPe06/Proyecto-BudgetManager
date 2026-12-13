package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminUserServiceTest {

    @Mock private UserRepository users;
    private AdminUserService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new AdminUserService(users);
    }

    @Test
    void unlockUserExitoso() {
        UserEntity user = new UserEntity();
        user.setLockedUntil(java.time.LocalDateTime.now());
        user.setFailedAttempts(5);
        when(users.findById(1L)).thenReturn(Optional.of(user));

        service.unlockUser(1L);

        assertNull(user.getLockedUntil());
        assertEquals(0, user.getFailedAttempts());
        verify(users).save(user);
    }

    @Test
    void unlockUserInexistenteLanzaExcepcion() {
        when(users.findById(1L)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.unlockUser(1L));
    }

    @Test
    void changeRoleExitoso() {
        UserEntity user = new UserEntity();
        user.setRole("USER");
        when(users.findById(1L)).thenReturn(Optional.of(user));

        service.changeRole(1L, "ADMIN");

        assertEquals("ADMIN", user.getRole());
        verify(users).save(user);
    }

    @Test
    void changeRoleInvalidoLanzaExcepcion() {
        assertThrows(BusinessException.class, () -> service.changeRole(1L, "SUPERADMIN"));
    }
}