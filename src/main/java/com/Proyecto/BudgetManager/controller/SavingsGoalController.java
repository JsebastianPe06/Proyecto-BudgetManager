package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.dto.SavingsGoalRequest;
import com.Proyecto.BudgetManager.entity.SavingsGoalEntity;
import com.Proyecto.BudgetManager.entity.SavingsTransactionEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.service.SavingsGoalService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/goals")
public class SavingsGoalController {
    private final SavingsGoalService goalService;

    public SavingsGoalController(SavingsGoalService goalService) {
        this.goalService = goalService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) Long goalId, Authentication auth, Model model) {
        String email = auth.getName();
        List<SavingsGoalEntity> userGoals = goalService.getGoals(email);
        List<SavingsTransactionEntity> history = goalService.getHistory(email, goalId);

        BigDecimal totalSaved = goalService.getTotalSaved(userGoals);
        BigDecimal totalTarget = goalService.getTotalTarget(userGoals);
        BigDecimal globalPercentage = goalService.getGlobalProgressPercentage(totalSaved, totalTarget);
        Map<String, BigDecimal> monthlyEvolution = goalService.getMonthlySavingsEvolution(email);

        model.addAttribute("goals", userGoals);
        model.addAttribute("history", history);
        model.addAttribute("selectedGoalId", goalId);
        model.addAttribute("totalSaved", totalSaved);
        model.addAttribute("totalTarget", totalTarget);
        model.addAttribute("globalPercentage", globalPercentage);
        model.addAttribute("goalNames", userGoals.stream().map(SavingsGoalEntity::getName).toList());
        model.addAttribute("goalCurrentAmounts", userGoals.stream().map(SavingsGoalEntity::getCurrentAmount).toList());
        model.addAttribute("goalTargetAmounts", userGoals.stream().map(SavingsGoalEntity::getTargetAmount).toList());
        model.addAttribute("monthlyLabels", List.copyOf(monthlyEvolution.keySet()));
        model.addAttribute("monthlyValues", List.copyOf(monthlyEvolution.values()));

        return "goals/list";
    }

    @GetMapping("/new")
    public String showForm(Model model) {
        model.addAttribute("form", new SavingsGoalRequest("", null, ""));
        return "goals/form";
    }

    @PostMapping("/new")
    public String save(@Valid @ModelAttribute("form") SavingsGoalRequest req, BindingResult errors, Authentication auth, Model model) {
        if (errors.hasErrors()) return "goals/form";
        try {
            goalService.createGoal(auth.getName(), req);
            return "redirect:/goals?ok";
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            return "goals/form";
        }
    }

    @PostMapping("/add-funds")
    public String addFunds(@RequestParam Long goalId, @RequestParam BigDecimal amount, Authentication auth, RedirectAttributes redirectAttributes) {
        try {
            goalService.addFunds(auth.getName(), goalId, amount);
            redirectAttributes.addFlashAttribute("success", "Fondos abonados correctamente.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/goals";
    }

    @GetMapping("/export-csv")
    public void exportCsv(@RequestParam(required = false) Long goalId, Authentication auth, HttpServletResponse response) throws IOException {
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename=\"reporte_historico_ahorros.csv\"");

        List<SavingsTransactionEntity> history = goalService.getHistory(auth.getName(), goalId);
        try (PrintWriter writer = response.getWriter()) {
            writer.println("ID Abono,Meta,Monto Abonado,Fecha");
            for (SavingsTransactionEntity tx : history) {
                String safeGoalName = tx.getGoal().getName().replace(",", " ");
                writer.printf(java.util.Locale.US, "%d,%s,%.2f,%s%n", tx.getId(), safeGoalName, tx.getAmount(), tx.getTransactionDate());
            }
        }
    }
}