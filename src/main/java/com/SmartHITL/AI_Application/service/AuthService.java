package com.SmartHITL.AI_Application.service;

import com.SmartHITL.AI_Application.dto.AuthResponseDTO;
import com.SmartHITL.AI_Application.dto.LoginRequestDTO;
import com.SmartHITL.AI_Application.dto.RegisterRequestDTO;
import com.SmartHITL.AI_Application.entity.EmailVerificationToken;
import com.SmartHITL.AI_Application.entity.Role;
import com.SmartHITL.AI_Application.entity.User;
import com.SmartHITL.AI_Application.repository.EmailVerificationTokenRepository;
import com.SmartHITL.AI_Application.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository                   userRepository;
    private final BCryptPasswordEncoder            passwordEncoder;
    private final JwtService                       jwtService;
    private final EmailService                     emailService;
    private final EmailVerificationTokenRepository verificationTokenRepository;

    // Admin passkey — stored in application.properties, never exposed to frontend
    @Value("${admin.registration.passkey}")
    private String adminPasskey;

    @Transactional
    public AuthResponseDTO register(RegisterRequestDTO request) {

        if (userRepository.findByEmail(request.email()).isPresent()) {
            throw new RuntimeException("Email already registered");
        }

        // Validate and check username uniqueness
        String usernameClean = (request.username() != null)
                ? request.username().toLowerCase().trim() : null;
        if (usernameClean == null || usernameClean.isBlank()) {
            throw new RuntimeException("Username is required.");
        }
        if (!usernameClean.matches("^[a-z0-9_]{3,20}$")) {
            throw new RuntimeException(
                    "Username must be 3-20 characters: lowercase letters, numbers, underscores only.");
        }
        if (userRepository.findByUsername(usernameClean).isPresent()) {
            throw new RuntimeException("Username already taken. Please choose a different one.");
        }

        String email         = request.email().toLowerCase().trim();
        String requestedRole = getString(request, email);

        Role role = Role.valueOf(requestedRole);

        User user = User.builder()
                .name(request.name())
                .username(usernameClean)
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .role(role)
                .emailVerified(false)
                .accountStatus("ACTIVE")
                .build();

        userRepository.save(user);

        // ── CRITICAL: Save verification token to DB before sending email ───
        // Without this the verification link always returns "invalid".
        String rawToken = UUID.randomUUID().toString();
        EmailVerificationToken vToken = EmailVerificationToken.builder()
                .token(rawToken)
                .user(user)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .used(false)
                .build();
        verificationTokenRepository.save(vToken);

        // Send welcome + verification email (failure must NOT break registration)
        try {
            emailService.sendAccountCreatedEmail(
                    user.getEmail(), user.getName(),
                    role.name(), rawToken
            );
        } catch (Exception e) {
            // Email failure is non-fatal — user can resend from login page
        }

        String jwtToken = jwtService.generateToken(user.getEmail(), role.name());
        return new AuthResponseDTO(jwtToken, role.name(), "Registration successful");
    }

    private String getString(RegisterRequestDTO request, String email) {
        String requestedRole = request.role().toUpperCase();
        String emailDomain   = email.substring(email.indexOf("@") + 1);

        // Typo / fake domain guard
        if (emailDomain.equals("ggmail.com") || emailDomain.equals("gamil.com") ||
                emailDomain.equals("gmaill.com") || emailDomain.equals("gmail.co") ||
                emailDomain.startsWith("gggg")) {
            throw new RuntimeException("Invalid email domain. Please enter a valid email address.");
        }

        // Enforce correct domain per role
        // USER  → must use @gmail.com
        // ADMIN → must use @psnacet.edu.in
        if (requestedRole.equals("USER") && !emailDomain.equals("gmail.com")) {
            throw new RuntimeException("User accounts must use a @gmail.com email address.");
        }
        if (requestedRole.equals("ADMIN") && !emailDomain.equals("psnacet.edu.in")) {
            throw new RuntimeException("Admin accounts must use a @psnacet.edu.in email address.");
        }

        // ── ADMIN PASSKEY — validated on backend, never trust frontend-only checks ──
        if (requestedRole.equals("ADMIN")) {
            String submittedPasskey = request.passkey() != null ? request.passkey().trim() : "";
            if (submittedPasskey.isEmpty()) {
                throw new RuntimeException("Admin passkey is required.");
            }
            if (!submittedPasskey.equals(adminPasskey)) {
                throw new RuntimeException("Invalid admin passkey. Contact your system administrator.");
            }
        }
        return requestedRole;
    }

    public AuthResponseDTO login(LoginRequestDTO request) {

        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new RuntimeException("Invalid password");
        }

        // ── EMAIL VERIFICATION GATE ────────────────────────────────────────
        // Admins are exempt (they register via institutional email and are trusted).
        // Users must verify their email before logging in.
        if (user.getRole() == Role.USER && !user.isEmailVerified()) {
            throw new RuntimeException("EMAIL_NOT_VERIFIED: Please verify your email before logging in.");
        }

        // ── BLOCK / DELETE CHECK ───────────────────────────────────────────
        // We issue a JWT and let the dashboard detect accountStatus + show blur overlay.
        // Auto-restore expired temporary blocks transparently.
        String status = user.getAccountStatus();
        if ("TEMPORARY".equals(status)) {
            LocalDateTime expires = user.getBlockExpiresAt();
            if (expires != null && LocalDateTime.now().isAfter(expires)) {
                user.setAccountStatus("ACTIVE");
                user.setBlockReason(null);
                user.setBlockedAt(null);
                user.setBlockExpiresAt(null);
                user.setBlockedByAdminId(null);
                userRepository.save(user);
            }
        }

        String token = jwtService.generateToken(user.getEmail(), user.getRole().name());
        return new AuthResponseDTO(token, user.getRole().name(), "Login successful");
    }
}