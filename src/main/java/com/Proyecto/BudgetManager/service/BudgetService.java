package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.domain.domainBudget.EstadoDeCategoria;
import com.Proyecto.BudgetManager.domain.domainBudget.PoliticaDeLimites;
import com.Proyecto.BudgetManager.dto.BudgetRequest;
import com.Proyecto.BudgetManager.dto.BudgetUpdateRequest;
import com.Proyecto.BudgetManager.dto.CategoriaPresupuestoView;
import com.Proyecto.BudgetManager.dto.CategoryLimitRequest;
import com.Proyecto.BudgetManager.dto.LimitUpdateRequest;
import com.Proyecto.BudgetManager.dto.ResumenPresupuesto;
import com.Proyecto.BudgetManager.entity.BudgetEntity;
import com.Proyecto.BudgetManager.entity.CategoryLimitEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.BudgetRepository;
import com.Proyecto.BudgetManager.repository.CategoryLimitRepository;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Presupuesto mensual y límites por categoría (FR-09, US-03).
 * Coordina el caso de uso; las reglas viven en el dominio
 * (EstadoDeCategoria y PoliticaDeLimites).
 */
@Service
public class BudgetService {

    private final BudgetRepository budgets;
    private final CategoryLimitRepository limits;
    private final UserRepository users;
    private final TransactionRepository transactions;
    private final CategoryService categories;

    public BudgetService(BudgetRepository budgets, CategoryLimitRepository limits, UserRepository users,
                         TransactionRepository transactions, CategoryService categories) {
        this.budgets = budgets;
        this.limits = limits;
        this.users = users;
        this.transactions = transactions;
        this.categories = categories;
    }

    // ------------------------------------------------------------------
    // Presupuesto del mes
    // ------------------------------------------------------------------

    @Transactional
    public void createBudget(String email, BudgetRequest req) {
        if (budgets.findByUserEmailAndMonthAndYear(email, req.month(), req.year()).isPresent()) {
            throw new BusinessException("Ya existe un presupuesto para este mes y año");
        }
        UserEntity user = users.findByEmail(email)
                .orElseThrow(() -> new BusinessException("Usuario no encontrado"));

        BudgetEntity budget = new BudgetEntity();
        budget.setUser(user);
        budget.setMonth(req.month());
        budget.setYear(req.year());
        budget.setTotalAmount(req.totalAmount());
        budgets.save(budget);
    }

    public BudgetEntity getBudget(String email, int month, int year) {
        return budgets.findByUserEmailAndMonthAndYear(email, month, year).orElse(null);
    }

    /** Presupuesto por id, solo si es del usuario. */
    @Transactional(readOnly = true)
    public BudgetEntity getOwnedBudget(String email, Long budgetId) {
        return budgets.findByIdAndUserEmail(budgetId, email)
                .orElseThrow(() -> new BusinessException("El presupuesto no existe"));
    }

    /** Cambia el monto total. No puede quedar por debajo de lo ya repartido en límites. */
    @Transactional
    public void updateBudgetTotal(String email, Long budgetId, BudgetUpdateRequest req) {
        BudgetEntity budget = getOwnedBudget(email, budgetId);
        List<BigDecimal> montos = montosDeLimites(budget, null);

        if (!PoliticaDeLimites.cabenEnElTotal(req.totalAmount(), montos)) {
            throw new BusinessException("El nuevo total ($" + req.totalAmount() + ") es menor que lo asignado "
                    + "a las categorías ($" + PoliticaDeLimites.sumar(montos) + "). Reduce o elimina límites primero.");
        }
        budget.setTotalAmount(req.totalAmount());
        budgets.save(budget);
    }

    /** Elimina el presupuesto del mes y, en cascada, todos sus límites. Los movimientos no se tocan. */
    @Transactional
    public void deleteBudget(String email, Long budgetId) {
        budgets.delete(getOwnedBudget(email, budgetId));
    }

    // ------------------------------------------------------------------
    // Límites por categoría
    // ------------------------------------------------------------------

    @Transactional
    public void addCategoryLimit(String email, int month, int year, CategoryLimitRequest req) {
        BudgetEntity budget = budgets.findByUserEmailAndMonthAndYear(email, month, year)
                .orElseThrow(() -> new BusinessException("Primero debes crear el presupuesto de ese mes"));

        String categoria = categories.requireAvailable(email, req.category());

        boolean exists = budget.getCategoryLimits().stream()
                .anyMatch(l -> categoria.equals(l.getCategory()));
        if (exists) {
            throw new BusinessException("Esta categoría ya tiene un límite en este presupuesto. Edítalo en lugar de crear otro.");
        }

        List<BigDecimal> montos = montosDeLimites(budget, null);
        montos.add(req.limitAmount());
        validarQueQuepan(budget, montos);

        CategoryLimitEntity limit = new CategoryLimitEntity();
        limit.setBudget(budget);
        limit.setCategory(categoria);
        limit.setLimitAmount(req.limitAmount());
        budget.getCategoryLimits().add(limit);
        budgets.save(budget); // Guarda el límite en cascada
    }

    /** Límite por id, solo si pertenece a un presupuesto del usuario. */
    @Transactional(readOnly = true)
    public CategoryLimitEntity getOwnedLimit(String email, Long limitId) {
        return limits.findByIdAndBudgetUserEmail(limitId, email)
                .orElseThrow(() -> new BusinessException("El límite no existe"));
    }

    /** Mes y año del presupuesto al que pertenece un límite: {mes, año}. Útil para volver a la vista correcta. */
    @Transactional(readOnly = true)
    public int[] getMesAnioDelLimite(String email, Long limitId) {
        BudgetEntity budget = getOwnedLimit(email, limitId).getBudget();
        return new int[] { budget.getMonth(), budget.getYear() };
    }

    @Transactional
    public void updateCategoryLimit(String email, Long limitId, LimitUpdateRequest req) {
        CategoryLimitEntity limit = getOwnedLimit(email, limitId);
        BudgetEntity budget = limit.getBudget();

        List<BigDecimal> montos = montosDeLimites(budget, limitId); // todos menos el que se edita
        montos.add(req.limitAmount());
        validarQueQuepan(budget, montos);

        limit.setLimitAmount(req.limitAmount());
        limits.save(limit);
    }

    @Transactional
    public void deleteCategoryLimit(String email, Long limitId) {
        BudgetEntity budget = getOwnedLimit(email, limitId).getBudget();
        // Se quita de la lista del presupuesto; orphanRemoval lo borra de la BD
        budget.getCategoryLimits().removeIf(l -> l.getId().equals(limitId));
        budgets.save(budget);
    }

    // ------------------------------------------------------------------
    // Consultas para las vistas
    // ------------------------------------------------------------------

    /** Estado de cada categoría (usado por el dashboard). Ordenado por nombre de categoría. */
    @Transactional(readOnly = true)
    public Map<String, EstadoDeCategoria> getCategoryStatus(String email, int month, int year) {
        Map<String, EstadoDeCategoria> estados = new LinkedHashMap<>();
        BudgetEntity budget = getBudget(email, month, year);
        if (budget == null) return estados;

        for (CategoryLimitEntity limit : limitesOrdenados(budget)) {
            BigDecimal gastado = gastadoEnCategoria(email, limit.getCategory(), month, year);
            estados.put(limit.getCategory(), EstadoDeCategoria.evaluar(limit.getLimitAmount(), gastado));
        }
        return estados;
    }

    /** Filas de la tabla del presupuesto: límite, gastado, restante y estado por categoría. */
    @Transactional(readOnly = true)
    public List<CategoriaPresupuestoView> getCategoryRows(String email, int month, int year) {
        List<CategoriaPresupuestoView> filas = new ArrayList<>();
        BudgetEntity budget = getBudget(email, month, year);
        if (budget == null) return filas;

        for (CategoryLimitEntity limit : limitesOrdenados(budget)) {
            BigDecimal gastado = gastadoEnCategoria(email, limit.getCategory(), month, year);
            EstadoDeCategoria estado = EstadoDeCategoria.evaluar(limit.getLimitAmount(), gastado);
            filas.add(new CategoriaPresupuestoView(limit.getId(), limit.getCategory(),
                    limit.getLimitAmount(), gastado, estado.getRestante(), estado.getEstado()));
        }
        return filas;
    }

    /** Resumen general del mes: todo lo gastado (realizado) contra el total del presupuesto. */
    @Transactional(readOnly = true)
    public ResumenPresupuesto getResumen(String email, int month, int year) {
        BudgetEntity budget = getBudget(email, month, year);
        if (budget == null) return null;

        YearMonth ym = YearMonth.of(year, month);
        BigDecimal gastado = transactions.sumAmountByUserAndTypeAndDateRange(
                email, TransactionType.GASTO, ym.atDay(1).toString(), ym.atEndOfMonth().toString());
        if (gastado == null) gastado = BigDecimal.ZERO;

        EstadoDeCategoria general = EstadoDeCategoria.evaluar(budget.getTotalAmount(), gastado);
        BigDecimal asignado = PoliticaDeLimites.sumar(montosDeLimites(budget, null));

        return new ResumenPresupuesto(budget.getTotalAmount(), gastado, general.getRestante(),
                asignado, general.getEstado());
    }

    // ------------------------------------------------------------------
    // Ayudantes
    // ------------------------------------------------------------------

    private List<CategoryLimitEntity> limitesOrdenados(BudgetEntity budget) {
        return budget.getCategoryLimits().stream()
                .sorted(Comparator.comparing(CategoryLimitEntity::getCategory))
                .toList();
    }

    /** Montos de los límites del presupuesto, opcionalmente sin uno (el que se está editando). */
    private List<BigDecimal> montosDeLimites(BudgetEntity budget, Long excluirLimitId) {
        List<BigDecimal> montos = new ArrayList<>();
        for (CategoryLimitEntity l : budget.getCategoryLimits()) {
            if (excluirLimitId == null || !excluirLimitId.equals(l.getId())) {
                montos.add(l.getLimitAmount());
            }
        }
        return montos;
    }

    private void validarQueQuepan(BudgetEntity budget, List<BigDecimal> montos) {
        if (!PoliticaDeLimites.cabenEnElTotal(budget.getTotalAmount(), montos)) {
            throw new BusinessException("Los límites por categoría sumarían $" + PoliticaDeLimites.sumar(montos)
                    + " y superan el presupuesto total del mes ($" + budget.getTotalAmount() + ").");
        }
    }

    private BigDecimal gastadoEnCategoria(String email, String categoria, int month, int year) {
        YearMonth ym = YearMonth.of(year, month);
        BigDecimal gastado = transactions.sumAmountByUserAndCategoryAndDateRange(
                email, categoria, ym.atDay(1).toString(), ym.atEndOfMonth().toString());
        return gastado != null ? gastado : BigDecimal.ZERO;
    }
}
