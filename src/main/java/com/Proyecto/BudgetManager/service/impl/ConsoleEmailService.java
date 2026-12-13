package com.Proyecto.BudgetManager.service.impl;

import com.Proyecto.BudgetManager.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class ConsoleEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(ConsoleEmailService.class);
    private final List<SentEmail> sentEmails = new ArrayList<>();

    @Override
    public void sendPasswordResetEmail(String to, String token) {
        String body = "Para restablecer tu contraseña, usa el token: " + token;
        SentEmail email = new SentEmail(to, "Recuperación de Contraseña", body, LocalDateTime.now());
        sentEmails.add(email);
        log.info("""
            ==========================================
            CORREO SIMULADO ENVIADO
            Para: {}
            Asunto: {}
            Cuerpo: {}
            ==========================================
            """, to, email.subject(), body);
    }

    public List<SentEmail> getSentEmails() {
        return List.copyOf(sentEmails);
    }

    public record SentEmail(String to, String subject, String body, LocalDateTime sentAt) {}
}