package com.Proyecto.BudgetManager.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "admin_action_logs")
public class AdminActionLogEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String adminEmail;
    @Column(nullable = false)
    private String action;
    @Column(nullable = false)
    private String targetEmail;
    @Column(nullable = false)
    private LocalDateTime timestamp;
    public AdminActionLogEntity() {}
    public AdminActionLogEntity(String adminEmail, String action, String targetEmail, LocalDateTime timestamp) {
        this.adminEmail = adminEmail;
        this.action = action;
        this.targetEmail = targetEmail;
        this.timestamp = timestamp;
    }

    public Long getId() { return id; }
    public String getAdminEmail() { return adminEmail; }
    public void setAdminEmail(String adminEmail) { this.adminEmail = adminEmail; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getTargetEmail() { return targetEmail; }
    public void setTargetEmail(String targetEmail) { this.targetEmail = targetEmail; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}
