package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.entity.AdminActionLogEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.AdminActionLogRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminService {
    private final UserRepository users;
    private final AdminActionLogRepository logs;
    private final Clock clock;

    public AdminService(UserRepository users, AdminActionLogRepository logs, Clock clock) {
        this.users = users;
        this.logs = logs;
        this.clock = clock;
    }

    public List<UserEntity> findAllUsers() {
        return users.findAll();
    }

    @Transactional
    public void unlockUser(String adminEmail, Long userId) {
        UserEntity user = users.findById(userId)
                .orElseThrow(() -> new BusinessException("Usuario no encontrado"));
        user.setLockedUntil(null);
        user.setFailedAttempts(0);
        users.save(user);
        registrarLog(adminEmail, "UNLOCK_USER", user.getEmail());
    }

    @Transactional
    public void changeRole(String adminEmail, Long userId, String newRole) {
        if (!newRole.equals("USER") && !newRole.equals("ADMIN")) {
            throw new BusinessException("Rol inválido");
        }
        UserEntity user = users.findById(userId)
                .orElseThrow(() -> new BusinessException("Usuario no encontrado"));
        UserEntity adminActual = users.findByEmail(adminEmail)
                .orElseThrow(() -> new BusinessException("Admin no encontrado"));
        if (adminActual.getId().equals(userId)) {
            throw new BusinessException("No puedes cambiar tu propio rol de administrador.");
        }
        if (user.getRole().equals("ADMIN") && newRole.equals("USER")) {
            long adminCount = users.findAll().stream().filter(u -> u.getRole().equals("ADMIN")).count();
            if (adminCount <= 2) {
                throw new BusinessException(
                    "No puedes degradar a un administrador cuando solo quedan 2 en el sistema. " +
                    "Crea un tercer administrador primero para mantener la redundancia.");
            }
        }
        user.setRole(newRole);
        users.save(user);
        registrarLog(adminEmail, "CHANGE_ROLE_TO_" + newRole, user.getEmail());
    }

    @Transactional
    public void deleteUser(String adminEmail, Long userId) {
        UserEntity user = users.findById(userId).orElseThrow(() -> new BusinessException("Usuario no encontrado"));
        UserEntity adminActual = users.findByEmail(adminEmail).orElseThrow(() -> new BusinessException("Admin no encontrado"));
        if (adminActual.getId().equals(userId)) {
            throw new BusinessException("No puedes eliminar tu propia cuenta de administrador.");
        }
        long adminCount = users.findAll().stream().filter(u -> u.getRole().equals("ADMIN")).count();
        if (user.getRole().equals("ADMIN") && adminCount <= 1) {
            throw new BusinessException("No puedes eliminar al último administrador del sistema.");
        }
        users.delete(user);
        registrarLog(adminEmail, "DELETE_USER", user.getEmail());
    }

    private void registrarLog(String adminEmail, String action, String targetEmail) {
        logs.save(new AdminActionLogEntity(adminEmail, action, targetEmail, LocalDateTime.now(clock)));
    }

    public List<AdminActionLogEntity> getHistorial() {
        return logs.findAllByOrderByTimestampDesc();
    }
}