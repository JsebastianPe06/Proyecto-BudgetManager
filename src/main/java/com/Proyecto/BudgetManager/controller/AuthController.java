package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.service.AuthService;
import com.Proyecto.BudgetManager.dto.RegisterRequest;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.service.PasswordResetService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/auth")
public class AuthController {
    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    public AuthController(AuthService authService, PasswordResetService passwordResetService) {
        this.authService = authService;
        this.passwordResetService = passwordResetService;
    }

    // Muestra el formulario de login. El POST lo maneja Spring Security en /login
    @GetMapping("/login")
    public String loginForm() {
        return "auth/login";
    }

    // Muestra el formulario de registro vacío
    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegisterRequest("", "", "", ""));
        return "auth/register";
    }

    // Procesa el registro y delega en AuthService
    @PostMapping("/register")
    public String registerSubmit(@Valid @ModelAttribute("form") RegisterRequest req,
                                BindingResult errors, Model model) {
        if (errors.hasErrors()) return "auth/register";
        if (!req.password().equals(req.confirmPassword())) {
            model.addAttribute("error", "Las contraseñas no coinciden");
            return "auth/register";
        }
        try {
            authService.register(req);
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            return "auth/register";
        }
        return "redirect:/auth/login?registered";
    }

    // El email existe
    @GetMapping("/check-email")
    @ResponseBody
    public ResponseEntity<Boolean> checkEmailExists(@RequestParam String email) {
        return ResponseEntity.ok(authService.emailExists(email));
    }

    @GetMapping("/reset-password")
    public String resetPasswordForm(Model model) {
        model.addAttribute("mostrarPaso2", true);
        return "auth/forgot-password";
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordForm(@RequestParam(required = false) Integer step, Model model) {
        model.addAttribute("mostrarPaso2", step != null && step == 2);
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String forgotPasswordSubmit(@RequestParam String email, Model model) {
        try {
            passwordResetService.generateAndSendResetToken(email);
            return "redirect:/auth/forgot-password?step=2&tokenGenerated=true";
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("mostrarPaso2", false);
            return "auth/forgot-password";
        }
    }

    // Procesa el token y la nueva contraseña (Paso 2)
    @PostMapping("/reset-password")
    public String resetPasswordSubmit(@RequestParam String token, @RequestParam String newPassword,
                                    @RequestParam String confirmPassword, Model model) {
        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("error", "Las contraseñas no coinciden");
            model.addAttribute("mostrarPaso2", true);
            return "auth/forgot-password";
        }
        try {
            passwordResetService.resetPassword(token, newPassword);
            return "redirect:/auth/login?resetSuccess";
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("mostrarPaso2", true);
            return "auth/forgot-password";
        }
    }
}
