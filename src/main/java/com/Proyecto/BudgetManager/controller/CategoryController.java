package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.dto.CategoryRequest;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Gestión de categorías: ver las del sistema, crear y eliminar las propias. */
@Controller
@RequestMapping("/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public String list(Authentication auth, Model model) {
        model.addAttribute("categories", categoryService.listAvailable(auth.getName()));
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new CategoryRequest(""));
        }
        return "categories/list";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") CategoryRequest req, BindingResult errors,
                         Authentication auth, Model model) {
        if (!errors.hasErrors()) {
            try {
                categoryService.create(auth.getName(), req);
                return "redirect:/categories?ok";
            } catch (BusinessException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        model.addAttribute("categories", categoryService.listAvailable(auth.getName()));
        return "categories/list";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        try {
            categoryService.delete(auth.getName(), id);
            return "redirect:/categories?deleted";
        } catch (BusinessException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/categories";
        }
    }
}
