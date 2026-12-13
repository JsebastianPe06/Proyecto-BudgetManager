package com.Proyecto.BudgetManager.controller;

import com.Proyecto.BudgetManager.domain.domainTransaction.ImpactoDeGasto;
import com.Proyecto.BudgetManager.dto.TransactionRequest;
import com.Proyecto.BudgetManager.entity.TransactionEntity;
import com.Proyecto.BudgetManager.enums.Priority;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.service.CategoryService;
import com.Proyecto.BudgetManager.service.TransactionService;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Controller
@RequestMapping("/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final CategoryService categoryService;

    public TransactionController(TransactionService transactionService, CategoryService categoryService) {
        this.transactionService = transactionService;
        this.categoryService = categoryService;
    }

    @GetMapping
    public String list(Authentication auth, Model model) {
        try {
            var transacciones = transactionService.findByEmail(auth.getName());
            var saldo = transactionService.calcularSaldoActual(auth.getName());
            model.addAttribute("transactions", transacciones);
            // Si el saldo es nulo, enviamos cero
            model.addAttribute("saldo", saldo != null ? saldo : java.math.BigDecimal.ZERO);
            return "transactions/list";
        } catch (Exception e) {
            e.printStackTrace();
            model.addAttribute("error", "Error al cargar transacciones: " + e.getMessage());
            return "transactions/list";
        }
    }

    @GetMapping("/new")
    public String showForm(Authentication auth, Model model) {
        model.addAttribute("form", new TransactionRequest(
                TransactionType.GASTO, null, "NECESIDADES", Priority.MEDIA, LocalDate.now(), false,
                false, null, null, null
        ));
        model.addAttribute("types", TransactionType.values());
        model.addAttribute("categories", categoryService.listAvailable(auth.getName()));
        model.addAttribute("priorities", Priority.values());
        return "transactions/form";
    }

    @PostMapping("/new")
    public String save(@Valid @ModelAttribute("form") TransactionRequest req,
                    BindingResult errors, Authentication auth, Model model) {
        if (errors.hasErrors()) {
            model.addAttribute("types", TransactionType.values());
            model.addAttribute("categories", categoryService.listAvailable(auth.getName()));
            model.addAttribute("priorities", Priority.values());
            return "transactions/form";
        }
        try {
            TransactionEntity entity = new TransactionEntity();
            entity.setType(req.type());
            entity.setAmount(req.amount());
            entity.setCategory(req.category());
            entity.setPriority(req.priority());
            entity.setTransactionDate(req.transactionDate().toString());
            entity.setPlanned(req.planned() != null && req.planned());
            entity.setRecurrent(req.recurrent() != null && req.recurrent());
            entity.setRecurrentDay(req.recurrentDay());
            entity.setSatisfied(req.satisfied() != null ? req.satisfied() : true);
            entity.setReflectionNote(req.reflectionNote());
            ImpactoDeGasto impacto = transactionService.registrar(auth.getName(), entity);
            // Si fue gasto y quedó en riesgo, redirigimos con advertencia
            if (impacto != null && impacto.getEstado() == ImpactoDeGasto.Estado.EN_RIESGO) {
                return "redirect:/transactions?warning=riesgo";
            }
            return "redirect:/transactions?ok";
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("types", TransactionType.values());
            model.addAttribute("categories", categoryService.listAvailable(auth.getName()));
            model.addAttribute("priorities", Priority.values());
            return "transactions/form";
        }
    }
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Authentication auth,Model model) 
    {
        TransactionEntity tx = transactionService.obtenerPorId(auth.getName(), id);

        TransactionRequest form = new TransactionRequest(
            tx.getType(),
            tx.getAmount(),
            tx.getCategory(),
            tx.getPriority(),
            LocalDate.parse(tx.getTransactionDate()),
            tx.isPlanned(),
            tx.isRecurrent(),
            tx.getRecurrentDay(),
            tx.isSatisfied(),
            tx.getReflectionNote()
        );

        model.addAttribute("form", form);
        model.addAttribute("types", TransactionType.values());
        model.addAttribute("categories", categoryService.listAvailable(auth.getName()));
        model.addAttribute("priorities", Priority.values());

        model.addAttribute("editMode", true);
        model.addAttribute("transactionId", id);

        return "transactions/form";
    }
    
    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id,@Valid @ModelAttribute("form") TransactionRequest req,BindingResult result,
        Authentication auth, Model model) 
    {
        if (result.hasErrors()) 
        {
            cargarAtributosFormulario(model, auth);
            model.addAttribute("editMode", true);
            model.addAttribute("transactionId", id);
            return "transactions/form";
        }

        try {
            TransactionEntity datos = convertirAEntidad(req);

            ImpactoDeGasto impacto = transactionService.actualizar(auth.getName(), id, datos);

            if (impacto != null && impacto.getEstado() == ImpactoDeGasto.Estado.EN_RIESGO) 
            {
                return "redirect:/transactions?warning=riesgo";
            }

            return "redirect:/transactions?updated";

        }   
        catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("editMode", true);
            model.addAttribute("transactionId", id);
            cargarAtributosFormulario(model, auth);
            return "transactions/form";
        }
    }
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id,Authentication auth) 
    {
        transactionService.eliminar(auth.getName(), id);

        return "redirect:/transactions?deleted";
    }
    private void cargarAtributosFormulario(Model model,Authentication auth) 
    {
        model.addAttribute("types", TransactionType.values());
        model.addAttribute("categories",categoryService.listAvailable(auth.getName()));
        model.addAttribute("priorities", Priority.values());
    }
    private TransactionEntity convertirAEntidad(TransactionRequest req) 
    {
        TransactionEntity tx = new TransactionEntity();

        tx.setType(req.type());
        tx.setAmount(req.amount());
        tx.setTransactionDate(req.transactionDate().toString());

        if (req.type() == TransactionType.GASTO) {
            tx.setCategory(req.category());
            tx.setPriority(req.priority());

            tx.setPlanned(Boolean.TRUE.equals(req.planned()));
            tx.setRecurrent(Boolean.TRUE.equals(req.recurrent()));
            tx.setRecurrentDay(req.recurrentDay());

            tx.setSatisfied(req.satisfied() == null || req.satisfied());
            tx.setReflectionNote(req.reflectionNote());
        } else {
            tx.setCategory(null);
            tx.setPriority(null);
            tx.setPlanned(false);
            tx.setRecurrent(false);
            tx.setRecurrentDay(null);
            tx.setSatisfied(true);
            tx.setReflectionNote(null);
        }

        return tx;
    }
}
