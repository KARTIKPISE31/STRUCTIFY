package com.structify.service;

import com.structify.model.PasswordResetToken;
import com.structify.model.User;
import com.structify.repository.PasswordResetTokenRepository;
import com.structify.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

@Service
public class PasswordResetService {

    private static final Logger logger = LoggerFactory.getLogger(PasswordResetService.class);
    private static final int EXPIRY_MINUTES = 30;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    @Value("${structify.app.base-url:http://localhost:8080}")
    private String baseUrl;

    /**
     * Result of requesting a reset. Note: rawLink is ONLY exposed in dev mode when email is not configured.
     */
    public record ResetRequestResult(boolean emailSent, String devResetLink) {}

    @Transactional
    public ResetRequestResult createResetTokenAndNotify(String email, String requestOrigin) {
        if (email == null || email.trim().isEmpty()) {
            return new ResetRequestResult(false, null);
        }

        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email.trim());
        if (userOpt.isEmpty()) {
            // Do not leak whether email exists when email delivery is active
            return new ResetRequestResult(false, null);
        }

        User user = userOpt.get();

        // Invalidate previous unused tokens for this user
        List<PasswordResetToken> oldTokens = tokenRepository.findByUserId(user.getId());
        for (PasswordResetToken old : oldTokens) {
            if (!old.isUsed()) {
                old.setUsed(true);
            }
        }
        tokenRepository.saveAll(oldTokens);

        // Generate cryptographically secure URL-safe token
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String tokenStr = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PasswordResetToken resetToken = new PasswordResetToken(
                tokenStr,
                user,
                OffsetDateTime.now().plusMinutes(EXPIRY_MINUTES)
        );
        tokenRepository.save(resetToken);

        String origin = (requestOrigin != null && !requestOrigin.isBlank()) ? requestOrigin : baseUrl;
        String resetUrl = origin.replaceAll("/+$", "") + "/reset-password?token=" + tokenStr;

        boolean sent = emailService.sendPasswordResetEmail(user.getEmail(), resetUrl);
        if (!sent) {
            logger.info("[DEV MODE] Password reset link for {}: {}", user.getEmail(), resetUrl);
            return new ResetRequestResult(false, resetUrl);
        }
        return new ResetRequestResult(true, null);
    }

    public boolean isValidToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        return tokenRepository.findByToken(token.trim())
                .filter(t -> !t.isUsed() && !t.isExpired())
                .isPresent();
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters long.");
        }

        PasswordResetToken resetToken = tokenRepository.findByToken(token != null ? token.trim() : "")
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset link."));

        if (resetToken.isUsed() || resetToken.isExpired()) {
            throw new IllegalArgumentException("This password reset link has expired or already been used.");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        resetToken.setUsed(true);
        tokenRepository.save(resetToken);
    }
}
