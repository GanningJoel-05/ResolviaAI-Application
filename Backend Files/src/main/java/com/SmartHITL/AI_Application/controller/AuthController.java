package com.SmartHITL.AI_Application.controller;

import com.SmartHITL.AI_Application.config.LoginRateLimiter;
import com.SmartHITL.AI_Application.dto.AuthResponseDTO;
import com.SmartHITL.AI_Application.dto.LoginRequestDTO;
import com.SmartHITL.AI_Application.dto.RegisterRequestDTO;
import com.SmartHITL.AI_Application.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService      authService;
    private final LoginRateLimiter rateLimiter;

    @PostMapping("/register")
    public AuthResponseDTO register(@Valid @RequestBody RegisterRequestDTO request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequestDTO request,
                                   HttpServletRequest httpRequest) {
        String ip = getClientIp(httpRequest);
        try {
            // Check rate limit BEFORE attempting login
            rateLimiter.checkLimit(ip);

            AuthResponseDTO response = authService.login(request);

            // Successful login → clear failure counter
            rateLimiter.recordSuccess(ip);
            return ResponseEntity.ok(response);

        } catch (RuntimeException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";

            // Rate limit exception — return 429
            if (msg.startsWith("TOO_MANY_ATTEMPTS")) {
                String userMsg = msg.replace("TOO_MANY_ATTEMPTS: ", "");
                return ResponseEntity.status(429).body(Map.of("message", userMsg));
            }

            // Wrong password / user not found → record failure
            if (msg.contains("Invalid password") || msg.contains("User not found")) {
                rateLimiter.recordFailure(ip);
            }

            // EMAIL_NOT_VERIFIED — don't count as a brute-force attempt
            return ResponseEntity.status(401).body(Map.of("message", msg));
        }
    }

    // Extract real IP even behind a proxy / nginx
    private String getClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}