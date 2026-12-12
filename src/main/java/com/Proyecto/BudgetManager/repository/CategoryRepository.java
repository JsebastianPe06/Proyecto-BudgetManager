package com.Proyecto.BudgetManager.repository;

import com.Proyecto.BudgetManager.entity.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {

    /** Categorías que puede usar un usuario: las del sistema + las que él creó. */
    @Query("SELECT c FROM CategoryEntity c LEFT JOIN c.user u " +
           "WHERE c.user IS NULL OR u.email = :email ORDER BY c.name")
    List<CategoryEntity> findAvailableFor(@Param("email") String email);

    /** Cuántas categorías disponibles para el usuario tienen ese nombre (0 o 1). */
    @Query("SELECT COUNT(c) FROM CategoryEntity c LEFT JOIN c.user u " +
           "WHERE (c.user IS NULL OR u.email = :email) AND c.name = :name")
    long countAvailableByName(@Param("email") String email, @Param("name") String name);

    /** Busca una categoría solo si la creó ese usuario (las del sistema no aparecen). */
    Optional<CategoryEntity> findByIdAndUserEmail(Long id, String email);
}
