package com.Proyecto.BudgetManager.repository;

import com.Proyecto.BudgetManager.entity.CategoryLimitEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CategoryLimitRepository extends JpaRepository<CategoryLimitEntity, Long> {

    /** Busca un límite solo si pertenece a un presupuesto del usuario (nadie toca límites ajenos). */
    Optional<CategoryLimitEntity> findByIdAndBudgetUserEmail(Long id, String email);

    /** Cuántos límites del usuario usan esa categoría (para no borrar categorías en uso). */
    long countByBudgetUserEmailAndCategory(String email, String category);
}
