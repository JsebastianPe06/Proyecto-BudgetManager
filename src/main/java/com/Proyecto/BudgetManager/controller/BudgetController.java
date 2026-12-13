package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.dto.BudgetRequest;
import com.Proyecto.BudgetManager.dto.BudgetUpdateRequest;
import com.Proyecto.BudgetManager.dto.CategoryLimitRequest;
import com.Proyecto.BudgetManager.dto.LimitUpdateRequest;
import com.Proyecto.BudgetManager.entity.BudgetEntity;
import com.Proyecto.BudgetManager.entity.CategoryLimitEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.service.BudgetService;
import com.Proyecto.BudgetManager.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/budget")
public class BudgetController {

    private final BudgetService budgetService;
    private final CategoryService categoryService;

    public BudgetController(BudgetService budgetService, CategoryService categoryService) {
        this.budgetService = budgetService;
        this.categoryService = categoryService;
    }

    // ------------------------------------------------------------------
    // Ver el presupuesto de un mes
    // ------------------------------------------------------------------

    @GetMapping
    public String view(@RequestParam(required = false) Integer mes,
                       @RequestParam(required = false) Integer anio,
                       Authentication auth, Model model) {
        int m = mesOActual(mes);
        int a = anioOActual(anio);

        BudgetEntity budget = budgetService.getBudget(auth.getName(), m, a);
        model.addAttribute("budget", budget);
        model.addAttribute("mes", m);
        model.addAttribute("anio", a);
        if (budget != null) {
            model.addAttribute("resumen", budgetService.getResumen(auth.getName(), m, a));
            model.addAttribute("filas", budgetService.getCategoryRows(auth.getName(), m, a));
        }
        return "budget/view";
    }

    // ------------------------------------------------------------------
    // Crear, editar y eliminar el presupuesto
    // ------------------------------------------------------------------

    @GetMapping("/new")
    public String showForm(@RequestParam(required = false) Integer mes,
                           @RequestParam(required = false) Integer anio, Model model) {
        model.addAttribute("form", new BudgetRequest(mesOActual(mes), anioOActual(anio), null));
        return "budget/form";
    }

    @PostMapping("/new")
    public String save(@Valid @ModelAttribute("form") BudgetRequest req, BindingResult errors,
                       Authentication auth, Model model) {
        if (errors.hasErrors()) return "budget/form";
        try {
            budgetService.createBudget(auth.getName(), req);
            return redirectAlMes(req.month(), req.year(), "ok");
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            return "budget/form";
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Authentication auth, Model model) {
        BudgetEntity budget = budgetService.getOwnedBudget(auth.getName(), id);
        model.addAttribute("budget", budget);
        model.addAttribute("form", new BudgetUpdateRequest(budget.getTotalAmount()));
        return "budget/edit";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") BudgetUpdateRequest req,
                         BindingResult errors, Authentication auth, Model model) {
        BudgetEntity budget = budgetService.getOwnedBudget(auth.getName(), id);
        if (errors.hasErrors()) {
            model.addAttribute("budget", budget);
            return "budget/edit";
        }
        try {
            budgetService.updateBudgetTotal(auth.getName(), id, req);
            return redirectAlMes(budget.getMonth(), budget.getYear(), "updated");
        } catch (BusinessException e) {
            model.addAttribute("budget", budget);
            model.addAttribute("error", e.getMessage());
            return "budget/edit";
        }
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Authentication auth) {
        BudgetEntity budget = budgetService.getOwnedBudget(auth.getName(), id);
        budgetService.deleteBudget(auth.getName(), id);
        return redirectAlMes(budget.getMonth(), budget.getYear(), "deleted");
    }

    // ------------------------------------------------------------------
    // Límites por categoría
    // ------------------------------------------------------------------

    @GetMapping("/limits")
    public String showLimitsForm(@RequestParam(required = false) Integer mes,
                                 @RequestParam(required = false) Integer anio,
                                 Authentication auth, Model model) {
        int m = mesOActual(mes);
        int a = anioOActual(anio);
        if (budgetService.getBudget(auth.getName(), m, a) == null) {
            return "redirect:/budget/new?mes=" + m + "&anio=" + a; // primero hay que crear el presupuesto
        }
        model.addAttribute("form", new CategoryLimitRequest(null, null));
        prepararFormularioLimite(auth, model, m, a);
        return "budget/limits-form";
    }

    @PostMapping("/limits")
    public String saveLimit(@RequestParam int mes, @RequestParam int anio,
                            @Valid @ModelAttribute("form") CategoryLimitRequest req, BindingResult errors,
                            Authentication auth, Model model) {
        if (errors.hasErrors()) {
            prepararFormularioLimite(auth, model, mes, anio);
            return "budget/limits-form";
        }
        try {
            budgetService.addCategoryLimit(auth.getName(), mes, anio, req);
            return redirectAlMes(mes, anio, "ok");
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            prepararFormularioLimite(auth, model, mes, anio);
            return "budget/limits-form";
        }
    }

    @GetMapping("/limits/{id}/edit")
    public String editLimitForm(@PathVariable Long id, Authentication auth, Model model) {
        CategoryLimitEntity limit = budgetService.getOwnedLimit(auth.getName(), id);
        model.addAttribute("form", new LimitUpdateRequest(limit.getLimitAmount()));
        prepararEdicionLimite(auth, model, limit, id);
        return "budget/limit-edit";
    }

    @PostMapping("/limits/{id}/edit")
    public String updateLimit(@PathVariable Long id, @Valid @ModelAttribute("form") LimitUpdateRequest req,
                              BindingResult errors, Authentication auth, Model model) {
        CategoryLimitEntity limit = budgetService.getOwnedLimit(auth.getName(), id);
        if (errors.hasErrors()) {
            prepararEdicionLimite(auth, model, limit, id);
            return "budget/limit-edit";
        }
        try {
            budgetService.updateCategoryLimit(auth.getName(), id, req);
            int[] mesAnio = budgetService.getMesAnioDelLimite(auth.getName(), id);
            return redirectAlMes(mesAnio[0], mesAnio[1], "updated");
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            prepararEdicionLimite(auth, model, limit, id);
            return "budget/limit-edit";
        }
    }

    @PostMapping("/limits/{id}/delete")
    public String deleteLimit(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        int[] mesAnio = budgetService.getMesAnioDelLimite(auth.getName(), id);
        try {
            budgetService.deleteCategoryLimit(auth.getName(), id);
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return redirectAlMes(mesAnio[0], mesAnio[1], "deleted");
    }

    // ------------------------------------------------------------------
    // Ayudantes
    // ------------------------------------------------------------------

    private void prepararFormularioLimite(Authentication auth, Model model, int mes, int anio) {
        model.addAttribute("categories", categoryService.listAvailable(auth.getName()));
        model.addAttribute("mes", mes);
        model.addAttribute("anio", anio);
    }

    private void prepararEdicionLimite(Authentication auth, Model model, CategoryLimitEntity limit, Long id) {
        int[] mesAnio = budgetService.getMesAnioDelLimite(auth.getName(), id);
        model.addAttribute("limitId", id);
        model.addAttribute("categoria", limit.getCategory());
        model.addAttribute("mes", mesAnio[0]);
        model.addAttribute("anio", mesAnio[1]);
    }

    private String redirectAlMes(int mes, int anio, String aviso) {
        return "redirect:/budget?mes=" + mes + "&anio=" + anio + "&" + aviso;
    }

    private int mesOActual(Integer mes) {
        return (mes != null && mes >= 1 && mes <= 12) ? mes : LocalDate.now().getMonthValue();
    }

    private int anioOActual(Integer anio) {
        return (anio != null) ? anio : LocalDate.now().getYear();
    }
}
