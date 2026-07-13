package com.SmartHITL.AI_Application.dto;

import com.SmartHITL.AI_Application.entity.Ticket;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Safe, slim ticket representation for use inside UserProfileDTO.
 * Never serializes the full User object — no password exposure risk.
 */
@Data
public class TicketSummaryDTO {

    private Long          id;
    private String        ticketNumber;
    private String        title;
    private String        category;
    private String        status;
    private String        priority;
    private String        aiResolutionType;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;

    public static TicketSummaryDTO from(Ticket t) {
        TicketSummaryDTO dto = new TicketSummaryDTO();
        dto.setId(t.getId());
        dto.setTicketNumber(t.getTicketNumber());
        dto.setTitle(t.getTitle());
        dto.setCategory(t.getCategory());
        dto.setStatus(t.getStatus());
        dto.setPriority(t.getPriority());
        dto.setAiResolutionType(t.getAiResolutionType());
        dto.setCreatedAt(t.getCreatedAt());
        dto.setResolvedAt(t.getResolvedAt());
        return dto;
    }
}