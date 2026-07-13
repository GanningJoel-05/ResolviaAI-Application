package com.SmartHITL.AI_Application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO returned by GET /api/admin/users/{id}
 * Safe version — uses TicketSummaryDTO instead of raw Ticket entity.
 * No circular reference, no password hash exposure.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserProfileDTO {

    private Long   id;
    private String name;
    private String username;
    private String email;
    private String role;
    private LocalDateTime createdAt;

    // Ticket summary counts
    private long totalTickets;
    private long resolvedTickets;
    private long pendingTickets;

    // Last 5 tickets — safe slim DTO, no User embedded
    private List<TicketSummaryDTO> recentTickets;

    // Block Status (visible to admin only)
    private String        accountStatus;
    private String        blockReason;
    private LocalDateTime blockedAt;
    private LocalDateTime blockExpiresAt;
    private Long          blockedByAdminId;
    private String        blockedByAdminName;
}