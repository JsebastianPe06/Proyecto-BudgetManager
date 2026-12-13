package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.domain.domainTransaction.ImpactoDeGasto;
import com.Proyecto.BudgetManager.entity.TransactionEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TransactionService {

    private final TransactionRepository transactions;
    private final UserRepository users;
    private final CategoryService categories;

    public TransactionService(TransactionRepository transactions, UserRepository users,
                              CategoryService categories) {
        this.transactions = transactions;
        this.users = users;
        this.categories = categories;
    }

    /**
     * Registra una transacción (ingreso o gasto) para el usuario autenticado.
     * Si es un gasto, evalúa el impacto antes de guardar.
     * Devuelve el impacto si fue gasto; null si fue ingreso.
     */
    @Transactional
public ImpactoDeGasto registrar(String email, TransactionEntity nueva) {
    UserEntity user = users.findByEmail(email)
            .orElseThrow(() -> new BusinessException("Usuario no encontrado"));
    validarDatos(nueva);
    nueva.setUser(user);
    
    if (nueva.getType() == TransactionType.INGRESO) {

        // Los ingresos no tienen categoría, prioridad ni estado planificado.
        nueva.setCategory(null);
        nueva.setPriority(null);
        nueva.setPlanned(false);
        nueva.setRecurrent(false);
        nueva.setRecurrentDay(null);
        nueva.setSatisfied(true);
        nueva.setReflectionNote(null);
    } else {
        // Los gastos requieren categoría y prioridad.
        if (nueva.getCategory() == null || nueva.getCategory().isBlank()) {
            throw new BusinessException("El gasto debe tener una categoría");
        }
        if (nueva.getPriority() == null) {
            throw new BusinessException("El gasto debe tener una prioridad");
        }
        nueva.setCategory(categories.requireAvailable(email, nueva.getCategory()));
    }
    if (nueva.getTransactionDate() == null || nueva.getTransactionDate().isBlank()) {
        nueva.setTransactionDate(java.time.LocalDate.now().toString());
    }
    validarRecurrencia(nueva);

    ImpactoDeGasto impacto = null;
    if (nueva.getType() == TransactionType.GASTO && !nueva.isPlanned()) {
        BigDecimal saldo = calcularSaldoActual(email);
        impacto = ImpactoDeGasto.evaluar(saldo, nueva.getAmount());
        if (impacto.esInsuficiente()) {
            throw new BusinessException(
                    "Saldo insuficiente. Disponible: " + saldo + ", gasto solicitado: " + nueva.getAmount());
        }
    }
    transactions.save(nueva);
    return impacto;
}
    
    @Transactional
    public ImpactoDeGasto actualizar(String email,Long id,TransactionEntity datos) 
    {

        TransactionEntity actual = transactions.findByIdAndUserEmail(id, email)
              .orElseThrow(() -> new BusinessException("Movimiento no encontrado"));

        validarDatos(datos);

        // Normalizar los datos según el tipo.
        if (datos.getType() == TransactionType.INGRESO) {
            datos.setCategory(null);
            datos.setPriority(null);
            datos.setPlanned(false);
            datos.setRecurrent(false);
            datos.setRecurrentDay(null);
            datos.setSatisfied(true);
            datos.setReflectionNote(null);
        } else {

           if (datos.getCategory() == null || datos.getCategory().isBlank()) 
           {
               throw new BusinessException("El gasto debe tener una categoría");
           }

            if (datos.getPriority() == null) 
            {
                throw new BusinessException("El gasto debe tener una prioridad");
            }

            datos.setCategory(categories.requireAvailable(email, datos.getCategory()));
        }

        if (datos.getTransactionDate() == null || datos.getTransactionDate().isBlank()) 
        {
            throw new BusinessException("Debe especificar una fecha");
        }

        validarRecurrencia(datos);

        // Calculamos el saldo sin considerar el movimiento original.
        BigDecimal saldoActual = calcularSaldoActual(email);

        BigDecimal saldoBase = saldoActual.subtract(contribucionAlSaldo(actual));

        ImpactoDeGasto impacto = null;

        // Evaluamos el nuevo gasto si realmente se va a realizar.
        if (datos.getType() == TransactionType.GASTO  && !datos.isPlanned()) 
        {
            impacto = ImpactoDeGasto.evaluar(saldoBase,datos.getAmount());

            if (impacto.esInsuficiente()) 
            {
                throw new BusinessException("Saldo insuficiente. Disponible: "+ saldoBase + ", gasto solicitado: "                        + datos.getAmount());
            }
        }

        // Actualizamos únicamente los atributos modificables.
        actual.setType(datos.getType());
        actual.setAmount(datos.getAmount());
        actual.setCategory(datos.getCategory());
        actual.setPriority(datos.getPriority());
        actual.setTransactionDate(datos.getTransactionDate());
        actual.setPlanned(datos.isPlanned());
        actual.setRecurrent(datos.isRecurrent());
        actual.setRecurrentDay(datos.getRecurrentDay());
        actual.setSatisfied(datos.isSatisfied());
        actual.setReflectionNote(datos.getReflectionNote());

        transactions.save(actual);

        return impacto;
    }

    public void eliminar(String email, Long id) 
    {
        TransactionEntity transaction = transactions.findByIdAndUserEmail(id, email)
            .orElseThrow(() -> new BusinessException("Movimiento no encontrado"));

        transactions.delete(transaction);
    }
    /**
     * Calcula el saldo actual del usuario: suma de ingresos - suma de gastos reales (no planificados).
     */
    public BigDecimal calcularSaldoActual(String email) {
        // Usamos String en formato ISO
        String inicio = "2000-01-01";
        String fin = "2100-12-31";
        BigDecimal ingresos = transactions.sumAmountByUserAndTypeAndDateRange(
                email, TransactionType.INGRESO, inicio, fin);
        BigDecimal gastos = transactions.sumAmountByUserAndTypeAndDateRange(
                email, TransactionType.GASTO, inicio, fin);
        if (ingresos == null) ingresos = BigDecimal.ZERO;
        if (gastos == null) gastos = BigDecimal.ZERO;
        return ingresos.subtract(gastos);
    }
    
    private void validarDatos(TransactionEntity transaction) {

        if (transaction == null) 
        {
            throw new BusinessException("La transacción no puede ser nula");
        }

      if (transaction.getType() == null) 
      {
          throw new BusinessException("Debe especificar el tipo de movimiento");
      }

      if (transaction.getAmount() == null || transaction.getAmount().compareTo(BigDecimal.ZERO) <= 0) 
      {
          throw new BusinessException("El monto debe ser mayor que cero");
        }
    }

    private void validarRecurrencia(TransactionEntity transaction) 
    {
        if (transaction.isRecurrent()) 
        {
           Integer day = transaction.getRecurrentDay();

           if (day == null || day < 1 || day > 31) 
           {
               throw new BusinessException("El día de recurrencia debe estar entre 1 y 31");
           }

        } else {
            transaction.setRecurrentDay(null);
        }
    }
    
    private BigDecimal contribucionAlSaldo(TransactionEntity transaction) 
    {
        if (transaction.getType() == TransactionType.INGRESO) 
        {
            return transaction.getAmount();
        }

        if (transaction.getType() == TransactionType.GASTO && !transaction.isPlanned()) 
        {
            return transaction.getAmount().negate();
        }
        return BigDecimal.ZERO;
    }
    
    public List<TransactionEntity> findByEmail(String email) {
        return transactions.findByUserEmailOrderByTransactionDateDesc(email);
    }

    public List<TransactionEntity> findByEmailAndDateRange(String email, String from, String to) {
        return transactions.findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDesc(email, from, to);
    }
    
    public TransactionEntity obtenerPorId(String email, Long id) {
        return transactions.findByIdAndUserEmail(id, email)
            .orElseThrow(() -> new BusinessException("Movimiento no encontrado"));
    }
}