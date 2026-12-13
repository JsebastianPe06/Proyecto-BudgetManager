package com.Proyecto.BudgetManager.entity;

import jakarta.persistence.*;

/**
 * Categoría de gastos e ingresos.
 * user = null  -> categoría del sistema (NECESIDADES, OCIO, CULTURA, EXTRAS), visible para todos.
 * user != null -> categoría personalizada, solo la ve quien la creó.
 */
@Entity
@Table(name = "categories")
public class CategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(nullable = false, length = 30)
    private String name;

    public CategoryEntity() {}

    /** true si es una categoría del sistema (no se puede eliminar). */
    public boolean isSystem() { return user == null; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public UserEntity getUser() { return user; }
    public void setUser(UserEntity user) { this.user = user; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
