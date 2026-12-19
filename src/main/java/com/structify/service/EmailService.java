package com.structify.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends transactional emails (password resets, consultation alerts, verification notices)
 * when SMTP credentials are configured. On localhost without SMTP, logs messages cleanly
 * so features remain testable without failing.
 */
@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${structify.mail.from:no-reply@structify.local}")
    private String fromAddress;

    public boolean isEmailConfigured() {
        return mailSender != null && mailHost != null && !mailHost.trim().isEmpty();
    }

    public boolean sendEmail(String to, String subject, String body) {
        if (to == null || to.trim().isEmpty()) {
            return false;
        }
        if (!isEmailConfigured()) {
            logger.info("[EMAIL - DEV/FALLBACK MODE] To: {} | Subject: {}\n{}", to, subject, body);
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to.trim());
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            logger.info("Email sent successfully to {} | Subject: {}", to, subject);
            return true;
        } catch (Exception e) {
            logger.warn("Failed to send email to {}. Subject: {}. Error: {}", to, subject, e.getMessage());
            return false;
        }
    }

    @Async
    public void sendEmailAsync(String to, String subject, String body) {
        sendEmail(to, subject, body);
    }

    public boolean sendPasswordResetEmail(String to, String resetUrl) {
        String subject = "Structify — Password Reset Instructions";
        String body = "Hello,\n\n"
                + "We received a request to reset the password for your Structify account.\n\n"
                + "Click the link below to choose a new password (valid for 30 minutes):\n"
                + resetUrl + "\n\n"
                + "If you did not request a password reset, you can safely ignore this email.\n\n"
                + "— The Structify Team";
        return sendEmail(to, subject, body);
    }
}
