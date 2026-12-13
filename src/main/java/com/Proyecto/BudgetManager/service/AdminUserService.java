package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminUserService {

  private final UserRepository users;

  public AdminUserService(UserRepository users) {
    this.users = users;
  }

  public List<UserEntity> findAllUsers() {
    return users.findAll();
  }

  @Transactional
  public void unlockUser(Long userId) {
    UserEntity user = users.findById(userId).orElseThrow(() -> new BusinessException("Usuario no encontrado"));
    user.setLockedUntil(null);
    user.setFailedAttempts(0);
    users.save(user);
  }

  @Transactional
  public void changeRole(Long userId, String newRole) {
    if (!newRole.equals("USER") && !newRole.equals("ADMIN")) {
      throw new BusinessException("Rol inválido. Debe ser USER o ADMIN");
    }
    UserEntity user = users.findById(userId).orElseThrow(() -> new BusinessException("Usuario no encontrado"));
    user.setRole(newRole);
    users.save(user);
  }
}