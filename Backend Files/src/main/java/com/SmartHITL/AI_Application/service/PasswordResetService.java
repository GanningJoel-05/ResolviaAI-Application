package com.SmartHITL.AI_Application.service;

import com.SmartHITL.AI_Application.entity.User;
import com.SmartHITL.AI_Application.repository.PasswordResetTokenRepository;
import com.SmartHITL.AI_Application.repository.UserRepository;
import com.SmartHITL.AI_Application.token.PasswordResetToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private final UserRepository             userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder            passwordEncoder;
    private final EmailService               emailService;

    /**
     * Initiates password reset: validates email, creates token, sends email.
     * Throws RuntimeException with coded message for specific failure cases.
     */
    public void initiatePasswordReset(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            log.info("[PasswordReset] No account found for {}", email);
            throw new RuntimeException("EMAIL_NOT_FOUND");
        }
        if (!user.isEmailVerified()) {
            throw new RuntimeException("EMAIL_NOT_VERIFIED");
        }

        // Invalidate any existing tokens for this user (safe — no-op if none exist)
        try {
            tokenRepository.deleteByUserId(user.getId());
        } catch (Exception e) {
            log.warn("[PasswordReset] Could not clear old tokens for {}: {}", email, e.getMessage());
        }

        String token = UUID.randomUUID().toString();

        PasswordResetToken resetToken = PasswordResetToken.builder()
                .token(token)
                .user(user)
                .expiryDate(LocalDateTime.now().plusMinutes(15))
                .used(false)
                .createdAt(LocalDateTime.now())
                .build();

        tokenRepository.save(resetToken);

        // Send professional reset email (non-fatal if email fails)
        try {
            emailService.sendPasswordResetEmail(user.getEmail(), user.getName(), token);
            log.info("[PasswordReset] Reset email sent to {}", email);
        } catch (Exception e) {
            log.error("[PasswordReset] Failed to send reset email to {}: {}", email, e.getMessage());
            // Do NOT rethrow — token is saved, user can still use the link if email arrives later
        }
    }

    /**
     * Validates token without consuming it — used by reset-password page on load.
     */
    public void validateResetToken(String token) {
        PasswordResetToken resetToken = tokenRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Invalid or expired reset link."));
        if (resetToken.isUsed())
            throw new RuntimeException("This reset link has already been used.");
        if (resetToken.getExpiryDate().isBefore(LocalDateTime.now()))
            throw new RuntimeException("This reset link has expired. Please request a new one.");
    }

    public boolean checkEmailExists(String email) {
        return userRepository.findByEmail(email).isPresent();
    }

    /**
     * Validates the reset token, updates the password, and sends confirmation email.
     */
    public void resetPasswordWithToken(String token, String newPassword) {
        PasswordResetToken resetToken = tokenRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Invalid or expired reset link."));

        if (resetToken.isUsed()) {
            throw new RuntimeException("This reset link has already been used.");
        }
        if (resetToken.getExpiryDate().isBefore(LocalDateTime.now())) {
            User user = resetToken.getUser();
            try {
                emailService.sendPasswordResetFailedEmail(user.getEmail(), user.getName());
            } catch (Exception e) { /* non-critical */ }
            throw new RuntimeException("This reset link has expired. Please request a new one.");
        }

        User user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        resetToken.setUsed(true);
        tokenRepository.save(resetToken);

        // Send success email
        try {
            emailService.sendPasswordResetSuccessEmail(user.getEmail(), user.getName());
            log.info("[PasswordReset] Success email sent to {}", user.getEmail());
        } catch (Exception e) {
            log.error("[PasswordReset] Failed to send success email: {}", e.getMessage());
        }
    }

    /** Legacy method — kept for backward compatibility with direct email reset */
    public void resetPassword(String email, String newPassword) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        try {
            emailService.sendPasswordResetSuccessEmail(user.getEmail(), user.getName());
        } catch (Exception e) { /* non-critical */ }
    }
}