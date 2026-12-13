package com.Proyecto.BudgetManager.repository;
import com.Proyecto.BudgetManager.entity.AdminActionLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AdminActionLogRepository extends JpaRepository<AdminActionLogEntity, Long> {
    List<AdminActionLogEntity> findAllByOrderByTimestampDesc();
}
