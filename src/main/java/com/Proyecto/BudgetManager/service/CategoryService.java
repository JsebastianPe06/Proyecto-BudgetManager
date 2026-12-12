package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.domain.domainBudget.NombreDeCategoria;
import com.Proyecto.BudgetManager.dto.CategoryRequest;
import com.Proyecto.BudgetManager.entity.CategoryEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.CategoryLimitRepository;
import com.Proyecto.BudgetManager.repository.CategoryRepository;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Categorías del sistema + categorías personalizadas de cada usuario.
 * Las transacciones y los límites guardan el NOMBRE de la categoría.
 */
@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final UserRepository users;
    private final TransactionRepository transactions;
    private final CategoryLimitRepository limits;

    public CategoryService(CategoryRepository categories, UserRepository users,
                           TransactionRepository transactions, CategoryLimitRepository limits) {
        this.categories = categories;
        this.users = users;
        this.transactions = transactions;
        this.limits = limits;
    }

    /** Categorías que el usuario puede usar: las del sistema + las suyas, ordenadas por nombre. */
    @Transactional(readOnly = true)
    public List<CategoryEntity> listAvailable(String email) {
        return categories.findAvailableFor(email);
    }

    /**
     * Verifica que la categoría exista para el usuario y devuelve su nombre normalizado.
     * La usan TransactionService y BudgetService antes de guardar.
     */
    @Transactional(readOnly = true)
    public String requireAvailable(String email, String nombre) {
        String normalizado = NombreDeCategoria.normalizar(nombre);
        if (categories.countAvailableByName(email, normalizado) == 0) {
            throw new BusinessException("La categoría \"" + nombre + "\" no existe");
        }
        return normalizado;
    }

    @Transactional
    public void create(String email, CategoryRequest req) {
        String nombre = NombreDeCategoria.normalizar(req.name());
        if (!NombreDeCategoria.esValido(nombre)) {
            throw new BusinessException("El nombre debe tener entre " + NombreDeCategoria.MIN + " y "
                    + NombreDeCategoria.MAX + " caracteres y solo letras, números y espacios");
        }
        if (categories.countAvailableByName(email, nombre) > 0) {
            throw new BusinessException("Ya tienes una categoría llamada " + nombre);
        }
        UserEntity user = users.findByEmail(email)
                .orElseThrow(() -> new BusinessException("Usuario no encontrado"));

        CategoryEntity categoria = new CategoryEntity();
        categoria.setUser(user);
        categoria.setName(nombre);
        categories.save(categoria);
    }

    /** Solo se eliminan categorías propias y que no estén en uso. */
    @Transactional
    public void delete(String email, Long categoryId) {
        CategoryEntity categoria = categories.findByIdAndUserEmail(categoryId, email)
                .orElseThrow(() -> new BusinessException("Solo puedes eliminar categorías que tú creaste"));

        long usos = transactions.countByUserEmailAndCategory(email, categoria.getName())
                + limits.countByBudgetUserEmailAndCategory(email, categoria.getName());
        if (usos > 0) {
            throw new BusinessException("No puedes eliminar " + categoria.getName() + " porque tiene "
                    + usos + " movimiento(s) o límite(s) asociados");
        }
        categories.delete(categoria);
    }
}
