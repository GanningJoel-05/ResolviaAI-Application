package com.SmartHITL.AI_Application.service;

import com.SmartHITL.AI_Application.ai.AiClassificationResult;
import com.SmartHITL.AI_Application.ai.AiClassifierService;
import com.SmartHITL.AI_Application.ai.AiRoutingService;
import com.SmartHITL.AI_Application.ai.AiSolutionService;
import com.SmartHITL.AI_Application.entity.Ticket;
import com.SmartHITL.AI_Application.entity.User;
import com.SmartHITL.AI_Application.repository.TicketRepository;
import com.SmartHITL.AI_Application.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository    ticketRepository;
    private final UserRepository      userRepository;
    private final AiClassifierService aiClassifierService;
    private final AiRoutingService    aiRoutingService;
    private final AiSolutionService   aiSolutionService;
    private final EmailService        emailService;

    // ══════════════════════════════════════════════════════
    // CREATE TICKET — Full AI pipeline + email notifications
    // ══════════════════════════════════════════════════════
    public Ticket createTicket(Ticket ticketRequest) {

        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // ── INPUT VALIDATION ──────────────────────────────────────────────────
        String rawTitle = ticketRequest.getTitle();
        String rawDesc  = ticketRequest.getDescription();

        if (rawTitle == null || rawTitle.isBlank()) {
            throw new RuntimeException("Ticket title is required.");
        }
        if (rawTitle.trim().length() > 150) {
            throw new RuntimeException("Ticket title must be 150 characters or fewer.");
        }
        if (rawDesc == null || rawDesc.isBlank()) {
            throw new RuntimeException("Ticket description is required.");
        }
        if (rawDesc.trim().length() > 2000) {
            throw new RuntimeException("Ticket description must be 2000 characters or fewer.");
        }

        // Build ticket entity
        Ticket ticket = new Ticket();
        ticket.setTitle(rawTitle.trim());
        ticket.setDescription(rawDesc.trim());
        ticket.setCategory(ticketRequest.getCategory());
        ticket.setStatus("OPEN");
        ticket.setUser(user);
        ticket.setCreatedAt(LocalDateTime.now());
        ticket.setTicketNumber(
                "SR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());

        // Save first to get ID
        ticket = ticketRepository.save(ticket);

        // AI Classification
        AiClassificationResult classification =
                aiClassifierService.classify(ticket.getTitle(), ticket.getDescription());
        int confidence = classification.getConfidence();

        // ── AI UNAVAILABLE (confidence == -1) ────────────────────────────────
        // Gemini was unreachable or returned an error.
        // Forward to admin for manual resolution — clearly marked.
        if (confidence == -1) {
            ticket.setAiConfidence(null);          // null = AI never ran
            ticket.setPriority("MEDIUM");
            ticket.setAiResolutionType("MANUAL");  // admin must resolve
            ticket.setStatus("IN_PROGRESS");
            ticket.setSolution(null);              // no AI solution available
            Ticket saved = ticketRepository.save(ticket);
            // Email: submission only (no resolved email since it's going to admin)
            try {
                emailService.sendTicketSubmittedEmail(
                        user.getEmail(), user.getName(),
                        saved.getTicketNumber(), saved.getTitle(),
                        saved.getCategory() != null ? saved.getCategory() : "General",
                        saved.getPriority()
                );
            } catch (Exception e) {
                log.warn("[TicketService] Submission email failed for {}: {}", saved.getTicketNumber(), e.getMessage());
            }
            return saved;
        }

        ticket.setAiConfidence(confidence);

        // Priority
        if      (confidence >= 85) ticket.setPriority("HIGH");
        else if (confidence >= 50) ticket.setPriority("MEDIUM");
        else                       ticket.setPriority("LOW");

        // AI Solution
        String aiResponse = aiSolutionService.generateSolution(
                ticket.getTitle() + "\n" + ticket.getDescription());

        boolean isNonTechnical = aiResponse != null &&
                aiResponse.trim().toUpperCase().startsWith(AiSolutionService.NON_TECHNICAL_MARKER);

        if (isNonTechnical) {
            // ── NON-TECHNICAL: auto-close, NEVER send to admin queue ─────────
            // Set aiResolutionType = "NON_TECHNICAL" so frontend can detect it.
            // Status = RESOLVED so it does NOT appear in admin ticket management.
            ticket.setSolution("Your request does not appear to be a technical IT issue. " +
                    "This support system handles only IT-related problems such as hardware, " +
                    "software, network, and system issues. Please submit only genuine IT requests.");
            ticket.setAiConfidence(0);
            ticket.setPriority("LOW");
            ticket.setAiResolutionType("NON_TECHNICAL");
            ticket.setStatus("RESOLVED");
            ticket.setResolvedAt(LocalDateTime.now());
        } else {
            String resolutionType = aiRoutingService.route(confidence);
            ticket.setAiResolutionType(resolutionType);
            ticket.setSolution(aiResponse);
            if ("AUTO".equals(resolutionType)) {
                ticket.setStatus("RESOLVED");
                ticket.setResolvedAt(LocalDateTime.now());
            } else {
                ticket.setStatus("IN_PROGRESS");
            }
        }

        Ticket saved = ticketRepository.save(ticket);

        // Email: Ticket Submitted confirmation
        try {
            emailService.sendTicketSubmittedEmail(
                    user.getEmail(), user.getName(),
                    saved.getTicketNumber(), saved.getTitle(),
                    saved.getCategory() != null ? saved.getCategory() : "General",
                    saved.getPriority() != null ? saved.getPriority() : "Medium"
            );
        } catch (Exception e) {
            log.warn("[TicketService] Submission email failed for {}: {}", saved.getTicketNumber(), e.getMessage());
        }

        // Email: Ticket Resolved — only for genuine AI auto-resolutions, NOT non-technical rejections
        if ("RESOLVED".equals(saved.getStatus()) && !"NON_TECHNICAL".equals(saved.getAiResolutionType())) {
            sendTicketResolvedEmailSafe(user, saved, null);
        }

        return saved;
    }

    // ══════════════════════════════════════════════════════
    // RATE TICKET
    // ══════════════════════════════════════════════════════
    public Ticket rateTicket(Long ticketId, int rating, String comment) {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket not found: " + ticketId));

        if (!ticket.getUser().getId().equals(user.getId()))
            throw new RuntimeException("You can only rate your own tickets");
        if (!"RESOLVED".equals(ticket.getStatus()))
            throw new RuntimeException("Only resolved tickets can be rated");
        if (rating < 1 || rating > 5)
            throw new RuntimeException("Rating must be between 1 and 5");

        ticket.setSatisfactionRating(rating);
        ticket.setSatisfactionComment(comment != null ? comment.trim() : null);
        return ticketRepository.save(ticket);
    }

    // ══════════════════════════════════════════════════════
    // GET CURRENT USER'S TICKETS
    // ══════════════════════════════════════════════════════
    public List<Ticket> getUserTickets() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return ticketRepository.findByUserOrderByCreatedAtDesc(user);
    }

    // ══════════════════════════════════════════════════════
    // GET TICKET BY ID
    // ══════════════════════════════════════════════════════
    public Ticket getTicket(Long id) {
        return getTicketById(id);
    }

    public Ticket getTicketById(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Ticket not found: " + id));
    }

    // ══════════════════════════════════════════════════════
    // SHARED HELPER — send resolved email safely
    // ══════════════════════════════════════════════════════
    public void sendTicketResolvedEmailSafe(User user, Ticket ticket, String resolvedByAdmin) {
        try {
            emailService.sendTicketResolvedEmail(
                    user.getEmail(), user.getName(),
                    ticket.getTicketNumber(), ticket.getTitle(),
                    ticket.getCategory() != null ? ticket.getCategory() : "General",
                    resolvedByAdmin
            );
        } catch (Exception e) {
            log.warn("[TicketService] Resolved email failed for {}: {}", ticket.getTicketNumber(), e.getMessage());
        }
    }
}