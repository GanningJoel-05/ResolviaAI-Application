package com.SmartHITL.AI_Application.service;

import com.SmartHITL.AI_Application.dto.AdminStatsDTO;
import com.SmartHITL.AI_Application.dto.TicketSummaryDTO;
import com.SmartHITL.AI_Application.dto.ResolveTicketRequestDTO;
import com.SmartHITL.AI_Application.dto.UserProfileDTO;
import com.SmartHITL.AI_Application.entity.AdminActivityLog;
import com.SmartHITL.AI_Application.entity.Ticket;
import com.SmartHITL.AI_Application.entity.User;
import com.SmartHITL.AI_Application.repository.AdminActivityLogRepository;
import com.SmartHITL.AI_Application.repository.TicketRepository;
import com.SmartHITL.AI_Application.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final TicketRepository ticketRepository;
    private final UserRepository   userRepository;
    private final EmailService     emailService;
    private final TicketService    ticketService;
    private final AdminActivityLogRepository activityLogRepository;

    public List<Ticket> getAllTickets() {
        return ticketRepository.findAll();
    }

    public AdminStatsDTO getStats() {
        long total      = ticketRepository.count();
        long open       = ticketRepository.countByStatus("OPEN")
                + ticketRepository.countByStatus("IN_PROGRESS");
        long resolved   = ticketRepository.countByStatus("RESOLVED");
        long aiResolved = ticketRepository.countByAiResolutionType("AUTO");
        long thisMonth  = ticketRepository.countByCreatedAtAfter(
                LocalDate.now().withDayOfMonth(1).atStartOfDay());

        List<Ticket> all = ticketRepository.findAll();

        // AI tickets resolve in seconds (same HTTP request), so use toSeconds()
        // The DTO field avgResolutionMinutesAI actually stores SECONDS for AI
        // The frontend formatDuration() handles the unit difference
        double avgAI = all.stream()
                .filter(t -> "AUTO".equals(t.getAiResolutionType())
                        && t.getCreatedAt() != null && t.getResolvedAt() != null)
                .mapToLong(t -> Duration.between(t.getCreatedAt(), t.getResolvedAt()).toSeconds())
                .average().orElse(-1);

        // Human resolution is measured in minutes
        double avgHuman = all.stream()
                .filter(t -> ("MANUAL".equals(t.getAiResolutionType())
                        || "AI_HUMAN".equals(t.getAiResolutionType()))
                        && t.getCreatedAt() != null && t.getResolvedAt() != null)
                .mapToLong(t -> Duration.between(t.getCreatedAt(), t.getResolvedAt()).toMinutes())
                .average().orElse(-1);

        return new AdminStatsDTO(total, open, resolved, aiResolved, thisMonth,
                avgAI, avgHuman);
    }

    public Ticket resolveTicket(Long ticketId, ResolveTicketRequestDTO request) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket not found: " + ticketId));
        if ("RESOLVED".equals(ticket.getStatus()))
            throw new RuntimeException("Ticket is already resolved");
        ticket.setStatus("RESOLVED");
        ticket.setSolution(request.getSolution());
        ticket.setAiResolutionType(request.getAiResolutionType());
        ticket.setResolvedAt(LocalDateTime.now());
        return ticketRepository.save(ticket);
    }

    // BATCH 5A: resolveTicket with admin tracking
    public Ticket resolveTicketByAdmin(Long ticketId, ResolveTicketRequestDTO request,
                                       Long adminId, String adminName) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket not found: " + ticketId));
        if ("RESOLVED".equals(ticket.getStatus()))
            throw new RuntimeException("Ticket is already resolved");
        ticket.setStatus("RESOLVED");
        ticket.setSolution(request.getSolution());
        ticket.setAiResolutionType(request.getAiResolutionType());
        ticket.setResolvedAt(LocalDateTime.now());
        if (!"AUTO".equals(request.getAiResolutionType())) {
            ticket.setResolvedByAdminId(adminId);
            ticket.setResolvedByAdminName(adminName);
        }
        Ticket saved = ticketRepository.save(ticket);

        // Send resolved email to the ticket owner
        try {
            User ticketOwner = saved.getUser();
            if (ticketOwner != null) {
                ticketService.sendTicketResolvedEmailSafe(ticketOwner, saved, adminName);
            }
        } catch (Exception e) { /* non-critical */ }

        return saved;
    }

    // BATCH 5A: Get all admins for admin-list page
    public List<User> getAllAdmins() {
        return userRepository.findAll().stream()
                .filter(u -> u.getRole() != null && "ADMIN".equals(u.getRole().name()))
                .collect(Collectors.toList());
    }

    public UserProfileDTO getUserProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));
        List<Ticket> tickets = ticketRepository.findByUserId(userId);
        long total    = tickets.size();
        long resolved = tickets.stream().filter(t -> "RESOLVED".equals(t.getStatus())).count();
        long pending  = tickets.stream()
                .filter(t -> "OPEN".equals(t.getStatus()) || "IN_PROGRESS".equals(t.getStatus())).count();
        List<TicketSummaryDTO> recent = tickets.stream()
                .sorted(Comparator.comparing(Ticket::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .map(TicketSummaryDTO::from)
                .collect(Collectors.toList());

        String blockedByName = null;
        if (user.getBlockedByAdminId() != null) {
            blockedByName = userRepository.findById(user.getBlockedByAdminId())
                    .map(User::getName).orElse("Admin #" + user.getBlockedByAdminId());
        }

        UserProfileDTO dto = new UserProfileDTO();
        dto.setId(user.getId());
        dto.setName(user.getName());
        dto.setUsername(user.getUsername());   // BATCH 5B fix — include username
        dto.setEmail(user.getEmail());
        dto.setRole(user.getRole().name());
        dto.setCreatedAt(user.getCreatedAt());
        dto.setTotalTickets(total);
        dto.setResolvedTickets(resolved);
        dto.setPendingTickets(pending);
        dto.setRecentTickets(recent);
        dto.setAccountStatus(user.getAccountStatus() != null ? user.getAccountStatus() : "ACTIVE");
        dto.setBlockReason(user.getBlockReason());
        dto.setBlockedAt(user.getBlockedAt());
        dto.setBlockExpiresAt(user.getBlockExpiresAt());
        dto.setBlockedByAdminId(user.getBlockedByAdminId());
        dto.setBlockedByAdminName(blockedByName);
        return dto;
    }

    // ── Batch 3: Admin Notes ──────────────────────────────────────────────
    public Ticket saveAdminNotes(Long ticketId, String notes) {
        Ticket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket not found: " + ticketId));
        t.setAdminNotes(notes);
        return ticketRepository.save(t);
    }

    // ── Batch 3: Priority Override ────────────────────────────────────────
    public Ticket overridePriority(Long ticketId, String priority, String reason) {
        Ticket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket not found: " + ticketId));
        if (!priority.equals("HIGH") && !priority.equals("MEDIUM") && !priority.equals("LOW"))
            throw new RuntimeException("Invalid priority: " + priority);
        t.setPriority(priority);
        t.setPriorityOverrideReason(reason);
        return ticketRepository.save(t);
    }

    // ── Batch 3: Similar Tickets ──────────────────────────────────────────
    public List<Ticket> getSimilarTickets(Long ticketId) {
        Ticket current = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket not found: " + ticketId));
        return ticketRepository
                .findByCategoryAndStatusOrderByCreatedAtDesc(current.getCategory(), "RESOLVED")
                .stream().filter(t -> !t.getId().equals(ticketId))
                .limit(5).collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════════════════
    // BATCH 3 EXTRA: USER BLOCK / DELETE SYSTEM
    // ══════════════════════════════════════════════════════════════════════

    private User findNonAdminUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));
        if ("ADMIN".equals(user.getRole().name()))
            throw new RuntimeException("Cannot modify another admin account.");
        return user;
    }

    /** Temporarily block user for N hours. Reason mandatory. */
    public User temporaryBlockUser(Long userId, Long adminId, String reason, int hours) {
        if (reason == null || reason.isBlank())
            throw new RuntimeException("A reason is required to block a user.");
        if (hours < 1)
            throw new RuntimeException("Block duration must be at least 1 hour.");
        User user = findNonAdminUser(userId);
        user.setAccountStatus("TEMPORARY");
        user.setBlockReason(reason.trim());
        user.setBlockedAt(LocalDateTime.now());
        user.setBlockExpiresAt(LocalDateTime.now().plusHours(hours));
        user.setBlockedByAdminId(adminId);
        User saved = userRepository.save(user);

        // Email notification
        String adminName = userRepository.findById(adminId).map(User::getName).orElse("Administrator");
        String expiresAt = saved.getBlockExpiresAt()
                .format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")) + " IST";
        try { emailService.sendAccountTemporaryBlockEmail(
                user.getEmail(), user.getName(), reason, adminName, expiresAt);
        } catch (Exception e) { /* non-critical */ }

        return saved;
    }

    /** Permanently block user. Reason mandatory. */
    public User permanentBlockUser(Long userId, Long adminId, String reason) {
        if (reason == null || reason.isBlank())
            throw new RuntimeException("A reason is required to permanently block a user.");
        User user = findNonAdminUser(userId);
        user.setAccountStatus("PERMANENT");
        user.setBlockReason(reason.trim());
        user.setBlockedAt(LocalDateTime.now());
        user.setBlockExpiresAt(null);
        user.setBlockedByAdminId(adminId);
        User saved = userRepository.save(user);

        // Email notification
        String adminName = userRepository.findById(adminId).map(User::getName).orElse("Administrator");
        try { emailService.sendAccountPermanentBlockEmail(
                user.getEmail(), user.getName(), reason, adminName);
        } catch (Exception e) { /* non-critical */ }

        return saved;
    }

    /** Unblock / restore user to ACTIVE. */
    public User unblockUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));
        user.setAccountStatus("ACTIVE");
        user.setBlockReason(null);
        user.setBlockedAt(null);
        user.setBlockExpiresAt(null);
        user.setBlockedByAdminId(null);
        User saved = userRepository.save(user);

        // Email notification
        try { emailService.sendAccountRestoredEmail(user.getEmail(), user.getName(), null);
        } catch (Exception e) { /* non-critical */ }

        return saved;
    }

    /** Soft-delete — user record kept for audit, login blocked. Reason mandatory. */
    public User deleteUserAccount(Long userId, Long adminId, String reason) {
        if (reason == null || reason.isBlank())
            throw new RuntimeException("A reason is required to delete a user account.");
        User user = findNonAdminUser(userId);
        user.setAccountStatus("DELETED");
        user.setBlockReason(reason.trim());
        user.setBlockedAt(LocalDateTime.now());
        user.setBlockExpiresAt(null);
        user.setBlockedByAdminId(adminId);
        User saved = userRepository.save(user);

        // Email notification
        String adminName = userRepository.findById(adminId).map(User::getName).orElse("Administrator");
        try { emailService.sendAccountDeletedEmail(
                user.getEmail(), user.getName(), reason, adminName);
        } catch (Exception e) { /* non-critical */ }

        return saved;
    }

    /** All users blocked/deleted by a given admin (for admin profile page). */
    public List<User> getBlockedUsersByAdmin(Long adminId) {
        return userRepository.findAll().stream()
                .filter(u -> adminId.equals(u.getBlockedByAdminId())
                        && !"ACTIVE".equals(u.getAccountStatus()))
                .sorted(Comparator.comparing(User::getBlockedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    // ── BATCH 5B: Admin profile stats ─────────────────────────────────────

    /** Count tickets resolved by a specific admin (resolvedByAdminId). */
    public long countTicketsSolvedByAdmin(Long adminId) {
        return ticketRepository.findAll().stream()
                .filter(t -> adminId.equals(t.getResolvedByAdminId()))
                .count();
    }

    /** Count users blocked/deleted by a specific admin. */
    public long countUsersBlockedByAdmin(Long adminId) {
        return userRepository.findAll().stream()
                .filter(u -> adminId.equals(u.getBlockedByAdminId()))
                .count();
    }

    /** Check if admin was active within last 15 minutes using DB lastSeenAt.
     *  lastSeenAt is updated on every /user/profile GET call, so any admin
     *  page load counts as activity — works across all devices and browsers. */
    public boolean isAdminOnline(Long adminId) {
        return userRepository.findById(adminId)
                .map(u -> u.getLastSeenAt() != null &&
                        u.getLastSeenAt().isAfter(java.time.LocalDateTime.now().minusMinutes(15)))
                .orElse(false);
    }

    /** All admins with their stats — for admin list / inter-admin view. */
    public java.util.List<java.util.Map<String, Object>> getAllAdminsStats() {
        return userRepository.findAll().stream()
                .filter(u -> u.getRole() != null && "ADMIN".equals(u.getRole().name())
                        && !"DELETED".equals(u.getAccountStatus()))
                .map(admin -> {
                    java.util.Map<String, Object> m = new java.util.HashMap<>();
                    m.put("id",           admin.getId());
                    m.put("name",         admin.getName());
                    m.put("username",     admin.getUsername());
                    m.put("email",        admin.getEmail());
                    m.put("createdAt",    admin.getCreatedAt());
                    m.put("lastSeenAt",   admin.getLastSeenAt());
                    m.put("isOnline",     isAdminOnline(admin.getId()));
                    m.put("ticketsSolved",countTicketsSolvedByAdmin(admin.getId()));
                    m.put("usersBlocked", countUsersBlockedByAdmin(admin.getId()));
                    return m;
                })
                .collect(Collectors.toList());
    }

    // ── BATCH 5C: Ticket lock (concurrent resolve protection) ─────────────
    // Stored in-memory: ticketId → adminId currently resolving
    private final java.util.concurrent.ConcurrentHashMap<Long, Long> ticketLocks =
            new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<Long, String> ticketLockNames =
            new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<Long, Long> ticketLockTimestamps =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static final long LOCK_TTL_MS = 5 * 60 * 1000; // 5 minutes

    /** Admin opens a ticket to resolve — acquires a soft lock. */
    public java.util.Map<String, Object> acquireTicketLock(Long ticketId, Long adminId, String adminName) {
        Long lockHolder = ticketLocks.get(ticketId);
        long now = System.currentTimeMillis();

        // Check if existing lock is expired
        Long ts = ticketLockTimestamps.get(ticketId);
        if (lockHolder != null && ts != null && (now - ts) > LOCK_TTL_MS) {
            ticketLocks.remove(ticketId);
            lockHolder = null;
        }

        java.util.Map<String, Object> result = new java.util.HashMap<>();
        if (lockHolder == null || lockHolder.equals(adminId)) {
            ticketLocks.put(ticketId, adminId);
            ticketLockNames.put(ticketId, adminName);
            ticketLockTimestamps.put(ticketId, now);
            result.put("locked", true);
            result.put("lockedByMe", true);
            result.put("adminName", adminName);
        } else {
            result.put("locked", true);
            result.put("lockedByMe", false);
            result.put("adminName", ticketLockNames.getOrDefault(ticketId, "Another admin"));
        }
        return result;
    }

    /** Admin pings to keep their lock alive (heartbeat). */
    public void refreshTicketLock(Long ticketId, Long adminId) {
        if (adminId.equals(ticketLocks.get(ticketId))) {
            ticketLockTimestamps.put(ticketId, System.currentTimeMillis());
        }
    }

    /** Release lock when admin finishes or leaves. */
    public void releaseTicketLock(Long ticketId, Long adminId) {
        if (adminId.equals(ticketLocks.get(ticketId))) {
            ticketLocks.remove(ticketId);
            ticketLockNames.remove(ticketId);
            ticketLockTimestamps.remove(ticketId);
        }
    }

    /** Get current lock holder for a ticket. */
    public java.util.Map<String, Object> getTicketLock(Long ticketId) {
        Long lockHolder = ticketLocks.get(ticketId);
        long now = System.currentTimeMillis();
        Long ts  = ticketLockTimestamps.get(ticketId);

        java.util.Map<String, Object> result = new java.util.HashMap<>();
        if (lockHolder != null && ts != null && (now - ts) <= LOCK_TTL_MS) {
            result.put("locked", true);
            result.put("adminId", lockHolder);
            result.put("adminName", ticketLockNames.getOrDefault(ticketId, "An admin"));
        } else {
            if (lockHolder != null) {
                ticketLocks.remove(ticketId); // expired
                ticketLockNames.remove(ticketId);
            }
            result.put("locked", false);
        }
        return result;
    }

    // ── Feature 3: Activity Log ────────────────────────────────────────────

    /** All system-wide activity logs, newest first (max 200). */
    public List<AdminActivityLog> getAllActivityLogs() {
        return activityLogRepository.findAllByOrderByCreatedAtDesc()
                .stream().limit(200).collect(Collectors.toList());
    }

    /** Activity logs for a specific admin, newest first. */
    public List<AdminActivityLog> getActivityLogsByAdmin(Long adminId) {
        return activityLogRepository.findByAdminIdOrderByCreatedAtDesc(adminId);
    }
}