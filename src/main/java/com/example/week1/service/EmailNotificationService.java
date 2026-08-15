package com.example.week1.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);

    @Async("taskExecutor")
    public void sendWelcomeEmail(String toEmail, String username) {
        log.info("[{}] Sending welcome email to {} ({})...",
                Thread.currentThread().getName(), toEmail, username);
        simulateSlowMailServer();
        log.info("[{}] Welcome email sent to {}", Thread.currentThread().getName(), toEmail);
    }

    private void simulateSlowMailServer() {
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Email sending simulation was interrupted", e);
        }
    }
}