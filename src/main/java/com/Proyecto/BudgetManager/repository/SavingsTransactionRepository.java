package com.Proyecto.BudgetManager.repository;

import com.Proyecto.BudgetManager.entity.SavingsTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
public interface SavingsTransactionRepository extends JpaRepository<SavingsTransactionEntity, Long> {
    
    // Suma lo abonado en un rango de fechas para un usuario
    @Query("SELECT COALESCE(SUM(st.amount), 0) FROM SavingsTransactionEntity st " +
        "WHERE st.goal.user.email = :email " +
        "AND st.transactionDate >= :startDate AND st.transactionDate <= :endDate")
    BigDecimal sumSavingsByUserAndDateRange(
            @Param("email") String email,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);
    // Historial completo de abonos del usuario (más recientes primero)
    @Query("SELECT st FROM SavingsTransactionEntity st " +
           "JOIN FETCH st.goal g " +
           "WHERE g.user.email = :email " +
           "ORDER BY st.transactionDate DESC, st.id DESC")
    List<SavingsTransactionEntity> findAllByUserEmailOrderByDateDesc(@Param("email") String email);

    // Historial filtrado por una meta específica
    @Query("SELECT st FROM SavingsTransactionEntity st " +
           "JOIN FETCH st.goal g " +
           "WHERE g.user.email = :email AND g.id = :goalId " +
           "ORDER BY st.transactionDate DESC, st.id DESC")
    List<SavingsTransactionEntity> findByUserEmailAndGoalIdOrderByDateDesc(
            @Param("email") String email,
            @Param("goalId") Long goalId);
}