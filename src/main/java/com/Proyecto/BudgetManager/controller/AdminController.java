package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.service.AdminService;
import com.Proyecto.BudgetManager.service.AdminUserService;
import com.Proyecto.BudgetManager.service.impl.ConsoleEmailService;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final AdminService adminService;
    private final AdminUserService adminUserService;
    private final ConsoleEmailService consoleEmailService;

    public AdminController(AdminService adminService, AdminUserService adminUserService,
                            ConsoleEmailService consoleEmailService) {
        this.adminService = adminService;
        this.adminUserService = adminUserService;
        this.consoleEmailService = consoleEmailService;
    }

    @PostMapping("/parameters")
    public String saveParam(@RequestParam String key,@RequestParam String value,Model model) {
        try {
            adminService.upsertParameter(key, value);
            return "redirect:/admin/parameters?ok";
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("params", adminService.findAllParameters());
            return "admin/parameters";   // vuelve a la vista, sin guardar
        }
    }

    @GetMapping("/parameters")
    public String parameters(Model model) {
        model.addAttribute("params", adminService.findAllParameters());
        return "admin/parameters";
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
    public String unlockUser(@PathVariable Long id) {
        adminUserService.unlockUser(id);
        return "redirect:/admin/users?unlocked";
    }

    @PostMapping("/users/{id}/role")
    public String changeRole(@PathVariable Long id, @RequestParam String role) {
        adminUserService.changeRole(id, role);
        return "redirect:/admin/users?roleChanged";
    }

    @GetMapping("/simulated-emails")
    public String listEmails(Model model) {
        model.addAttribute("emails", consoleEmailService.getSentEmails());
        return "admin/simulated-emails";
    }
}
