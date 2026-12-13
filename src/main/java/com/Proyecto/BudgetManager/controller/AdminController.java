package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.service.AdminService;
import com.Proyecto.BudgetManager.service.ConsoleEmailService;
import com.Proyecto.BudgetManager.service.BackupService;

import com.Proyecto.BudgetManager.exception.BusinessException;

import java.io.IOException;
import java.nio.file.Files;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.nio.file.Path;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;


@Controller
@RequestMapping("/admin")
public class AdminController {
    private final AdminService adminUserService;
    private final ConsoleEmailService emailService;
    private final BackupService backupService;

    public AdminController(AdminService adminUserService, ConsoleEmailService emailService, 
                            BackupService backupService) {
        this.adminUserService = adminUserService;
        this.emailService = emailService;
        this.backupService = backupService;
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

    @GetMapping("/backups")
    public String listBackups(Model model) {
        try {
            model.addAttribute("backups", backupService.listBackups());
        } catch (IOException e) {
            model.addAttribute("error", "Error al listar respaldos: " + e.getMessage());
        }
        return "admin/backups";
    }

    @PostMapping("/backups/restore")
    public String restoreBackup(@RequestParam String fileName, RedirectAttributes flash) {
        try {
            backupService.restoreBackup(fileName);
            flash.addFlashAttribute("success", "Base de datos restaurada. POR FAVOR, CIERRA Y VUELVE A INICIAR LA APLICACIÓN.");
        } catch (Exception e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/backups";
    }

    @GetMapping("/backups/download")
    public ResponseEntity<Resource> downloadBackup(@RequestParam String fileName) throws IOException {
        Path file = backupService.getBackupPath(fileName); // Ruta validada y segura
        Resource resource = new InputStreamResource(Files.newInputStream(file));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"" + file.getFileName().toString() + "\"")
            .contentType(MediaType.APPLICATION_OCTET_STREAM).body(resource);
    }
}
