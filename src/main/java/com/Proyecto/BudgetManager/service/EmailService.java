package com.Proyecto.BudgetManager.service;

public interface EmailService {
    void sendPasswordResetEmail(String to, String token);
}
