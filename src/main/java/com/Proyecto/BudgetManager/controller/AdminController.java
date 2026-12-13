package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.service.AdminService;
import com.Proyecto.BudgetManager.service.impl.ConsoleEmailService;
import com.Proyecto.BudgetManager.exception.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminUserService;
    private final ConsoleEmailService emailService;

    public AdminController(AdminService adminUserService, ConsoleEmailService emailService) {
        this.adminUserService = adminUserService;
        this.emailService = emailService;
    }

    @GetMapping
    public String panel() {
        return "admin/panel";
    }

    @GetMapping("/users")
    public String listUsers(Model model) {
        model.addAttribute("users", adminUserService.findAllUsers());
        return "admin/users";
    }

    @PostMapping("/users/{id}/unlock")
    public String unlockUser(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        try {
            adminUserService.unlockUser(auth.getName(), id);
            flash.addFlashAttribute("success", "Usuario desbloqueado.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/role")
    public String changeRole(@PathVariable Long id, @RequestParam String role, Authentication auth, RedirectAttributes flash) {
        try {
            adminUserService.changeRole(auth.getName(), id, role);
            flash.addFlashAttribute("success", "Rol actualizado.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/delete")
    public String deleteUser(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        try {
            adminUserService.deleteUser(auth.getName(), id);
            flash.addFlashAttribute("success", "Usuario eliminado correctamente.");
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }

    @GetMapping("/history")
    public String history(Model model) {
        model.addAttribute("logs", adminUserService.getHistorial());
        return "admin/history";
    }

    @GetMapping("/simulated-emails")
    public String listEmails(Model model) {
        model.addAttribute("emails", emailService.getSentEmails());
        return "admin/simulated-emails";
    }
}
