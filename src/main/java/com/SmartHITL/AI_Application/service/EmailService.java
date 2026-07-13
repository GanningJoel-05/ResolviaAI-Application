package com.SmartHITL.AI_Application.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ResolviaAI — Central Email Service
 *
 * All outgoing emails use branded HTML templates.
 * Emails are sent asynchronously to avoid blocking request threads.
 *
 * Supported email types:
 *  1. Account Created — welcome + verification prompt
 *  2. Account Verified — success confirmation
 *  3. Verification Failed / Resend
 *  4. Password Reset Request
 *  5. Password Reset Success
 *  6. Password Reset Failure / Expired
 *  7. Ticket Submitted — confirmation to user
 *  8. Ticket Resolved — notify user
 *  9. Account Blocked (Temporary)
 * 10. Account Blocked (Permanent)
 * 11. Account Deleted
 * 12. Account Restored / Revived
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.frontend-url:http://127.0.0.1:5500}")
    private String frontendUrl;
        @Value("${app.backend-url:http://127.0.0.1:8080}")
        private String backendUrl;

    private static final String FROM_ADDRESS  = "resolvia.aisupport@gmail.com";
    private static final String FROM_NAME     = "ResolviaAI Support";
    private static final String LOGO_URL      = "https://i.ibb.co/placeholder/resolviaai-logo.png";
    private static final String SUPPORT_EMAIL = "resolvia.aisupport@gmail.com";

    // ─────────────────────────────────────────────────────────────────────────
    // COLOUR CONSTANTS
    // ─────────────────────────────────────────────────────────────────────────
    private static final String COLOR_BRAND   = "#4f46e5";
    private static final String COLOR_SUCCESS = "#059669";
    private static final String COLOR_WARNING = "#d97706";
    private static final String COLOR_DANGER  = "#dc2626";
    private static final String COLOR_INFO    = "#0284c7";

    // ═════════════════════════════════════════════════════════════════════════
    // 1. ACCOUNT CREATED — Welcome + Verification Prompt
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendAccountCreatedEmail(String toEmail, String userName,
                                        String role, String verificationToken) {
        String verifyUrl = backendUrl + "/api/auth/verify-email?token=" + verificationToken;
        String subject   = "Welcome to ResolviaAI — Please Verify Your Account";

        String body = buildEmail(
                userName,
                "Your account has been successfully created",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Thank you for joining <strong>ResolviaAI</strong>. Your " +
                        "<strong>" + (role.equalsIgnoreCase("ADMIN") ? "Administrator" : "User") + "</strong> " +
                        "account has been created and is ready to activate." +
                        "</p>" +
                        "<p style='margin:0 0 24px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "To complete your registration and access the platform, please verify " +
                        "your email address by clicking the button below." +
                        "</p>",
                "Verify Email Address",
                verifyUrl,
                COLOR_BRAND,
                buildInfoBox(
                        "This verification link will expire in <strong>24 hours</strong>. " +
                                "If you did not create this account, you can safely ignore this email."
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // RESEND VERIFICATION — called by EmailVerificationController.resendVerification()
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendVerificationEmail(String toEmail, String userName, String verificationToken) {
        String verifyUrl = backendUrl + "/api/auth/verify-email?token=" + verificationToken;
        String subject   = "Verify Your ResolviaAI Account — New Link";
        String body = buildEmail(
                userName,
                "Verify your email address",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "A new verification link has been generated for your ResolviaAI account. " +
                        "Click the button below to verify your email address and activate your account." +
                        "</p>",
                "Verify Email Address",
                verifyUrl,
                COLOR_BRAND,
                buildInfoBox(
                        "This link will expire in <strong>24 hours</strong>. " +
                                "If you did not request this, you can safely ignore this email."
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 2. ACCOUNT VERIFICATION SUCCESS
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendVerificationSuccessEmail(String toEmail, String userName) {
        String subject = "Account Verified — You're All Set";

        String body = buildEmail(
                userName,
                "Your email address has been verified",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Your ResolviaAI account is now fully activated. You can log in and " +
                        "start submitting support tickets — our AI will handle them instantly." +
                        "</p>" +
                        buildHighlightBox(COLOR_SUCCESS, "#f0fdf4",
                                "<strong>What happens next?</strong><br>" +
                                        "Submit a ticket &rarr; AI classifies and resolves it in under 3 seconds &rarr; " +
                                        "Complex cases escalate to our admin team automatically."
                        ),
                "Go to Dashboard",
                frontendUrl + "/login.html",
                COLOR_SUCCESS,
                ""
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 3. ACCOUNT VERIFICATION FAILED
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendVerificationFailedEmail(String toEmail, String userName,
                                            String newVerificationToken) {
        String verifyUrl = backendUrl + "/api/auth/verify-email?token=" + newVerificationToken;
        String subject   = "Verification Link Expired — New Link Inside";

        String body = buildEmail(
                userName,
                "Your verification link has expired",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "The email verification link you used has expired or is no longer valid. " +
                        "We have generated a fresh link for you below." +
                        "</p>",
                "Verify My Account",
                verifyUrl,
                COLOR_WARNING,
                buildInfoBox(
                        "This new link will expire in <strong>24 hours</strong>. " +
                                "If you continue to experience issues, contact us at " +
                                "<a href='mailto:" + SUPPORT_EMAIL + "' style='color:" + COLOR_BRAND + ";'>" + SUPPORT_EMAIL + "</a>."
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 4. PASSWORD RESET REQUEST
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendPasswordResetEmail(String toEmail, String userName,
                                       String resetToken) {
        String resetUrl = frontendUrl + "/reset-password.html?token=" + resetToken;
        String subject  = "Password Reset Request — ResolviaAI";

        String body = buildEmail(
                userName,
                "We received a request to reset your password",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "A password reset was requested for your ResolviaAI account. " +
                        "If this was you, click the button below to set a new password." +
                        "</p>" +
                        "<p style='margin:0 0 24px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "If you did not make this request, no action is needed — " +
                        "your password will remain unchanged and this link will expire shortly." +
                        "</p>",
                "Reset My Password",
                resetUrl,
                COLOR_DANGER,
                buildInfoBox(
                        "This link will expire in <strong>15 minutes</strong> for your security. " +
                                "Do not share this link with anyone."
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 5. PASSWORD RESET SUCCESS
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendPasswordResetSuccessEmail(String toEmail, String userName) {
        String subject = "Password Reset Successful — ResolviaAI";
        String time    = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")) + " IST";

        String body = buildEmail(
                userName,
                "Your password has been successfully updated",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Your ResolviaAI account password was changed on <strong>" + time + "</strong>. " +
                        "You can now log in with your new password." +
                        "</p>" +
                        buildHighlightBox(COLOR_DANGER, "#fef2f2",
                                "<strong>Was this not you?</strong><br>" +
                                        "If you did not change your password, your account may have been compromised. " +
                                        "Please contact us immediately at <a href='mailto:" + SUPPORT_EMAIL +
                                        "' style='color:" + COLOR_DANGER + ";'>" + SUPPORT_EMAIL + "</a>."
                        ),
                "Log In Now",
                frontendUrl + "/login.html",
                COLOR_SUCCESS,
                ""
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 6. PASSWORD RESET FAILED / TOKEN EXPIRED
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendPasswordResetFailedEmail(String toEmail, String userName) {
        String subject = "Password Reset Failed — Link Expired";

        String body = buildEmail(
                userName,
                "Your password reset link has expired",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "The password reset link you used has expired. Reset links are valid " +
                        "for <strong>15 minutes</strong> from the time they are requested." +
                        "</p>" +
                        "<p style='margin:0 0 24px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Please return to the login page and request a new reset link." +
                        "</p>",
                "Request New Reset Link",
                frontendUrl + "/forgot-password.html",
                COLOR_WARNING,
                buildInfoBox("Your current password has not been changed.")
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 7. TICKET SUBMITTED — Confirmation
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendTicketSubmittedEmail(String toEmail, String userName,
                                         String ticketNumber, String ticketTitle,
                                         String category, String priority) {
        String subject = "Ticket Received: " + ticketTitle + " [" + ticketNumber + "]";

        String body = buildEmail(
                userName,
                "Your support ticket has been received",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "We have received your support request. Our AI system is analysing it now " +
                        "and will generate a resolution shortly." +
                        "</p>" +
                        buildTicketCard(ticketNumber, ticketTitle, category, priority, "Under Review") +
                        "<p style='margin:20px 0 0;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "High-confidence tickets are resolved automatically in seconds. " +
                        "Complex cases are escalated to our admin team for review." +
                        "</p>",
                "View Ticket Status",
                frontendUrl + "/dashboard.html",
                COLOR_BRAND,
                buildInfoBox("You will receive another email once your ticket has been resolved.")
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 8. TICKET RESOLVED — Notify User (NO solution in email)
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendTicketResolvedEmail(String toEmail, String userName,
                                        String ticketNumber, String ticketTitle,
                                        String category, String resolvedBy) {
        String subject = "Ticket Resolved: " + ticketTitle + " [" + ticketNumber + "]";
        String resolvedByText = (resolvedBy != null && !resolvedBy.isBlank())
                ? resolvedBy : "AI System";

        String body = buildEmail(
                userName,
                "Your support ticket has been resolved",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Good news — your support ticket has been resolved. " +
                        "Log in to ResolviaAI to view the full step-by-step solution and rate your experience." +
                        "</p>" +
                        buildTicketCard(ticketNumber, ticketTitle, category, null, "Resolved") +
                        "<p style='margin:20px 0 0;color:#6b7280;font-size:13px;'>" +
                        "Resolved by: <strong>" + resolvedByText + "</strong>" +
                        "</p>",
                "View Full Solution",
                frontendUrl + "/dashboard.html",
                COLOR_SUCCESS,
                buildInfoBox(
                        "Please log in to view the complete solution and rate your experience. " +
                                "Your feedback helps us improve our AI system."
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 9. ACCOUNT BLOCKED — Temporary
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendAccountTemporaryBlockEmail(String toEmail, String userName,
                                               String reason, String blockedByAdmin,
                                               String expiresAt) {
        String subject = "Account Access Restricted — ResolviaAI";

        String body = buildEmail(
                userName,
                "Your account has been temporarily restricted",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Your ResolviaAI account has been temporarily restricted by an administrator. " +
                        "You will regain access automatically when the restriction period ends." +
                        "</p>" +
                        buildDetailRows(new String[][]{
                                {"Reason",        reason != null ? reason : "Violation of usage policy"},
                                {"Restricted By", "Administrator — " + (blockedByAdmin != null ? blockedByAdmin : "ResolviaAI Team")},
                                {"Access Restored", expiresAt != null ? expiresAt : "Automatically when restriction lifts"}
                        }) +
                        "<p style='margin:20px 0 0;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "If you believe this action was taken in error, you may appeal by logging " +
                        "into your account and sending a message to the administrator." +
                        "</p>",
                "Log In and Appeal",
                frontendUrl + "/login.html",
                COLOR_WARNING,
                buildInfoBox(
                        "During this restriction period, you may still log in to view your account " +
                                "status and send an appeal message to the administrator."
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 10. ACCOUNT BLOCKED — Permanent
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendAccountPermanentBlockEmail(String toEmail, String userName,
                                               String reason, String blockedByAdmin) {
        String subject = "Account Permanently Blocked — ResolviaAI";

        String body = buildEmail(
                userName,
                "Your account access has been permanently revoked",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Your ResolviaAI account has been permanently restricted by an administrator " +
                        "following a review of your account activity." +
                        "</p>" +
                        buildDetailRows(new String[][]{
                                {"Reason",        reason != null ? reason : "Serious violation of usage policy"},
                                {"Actioned By",   "Administrator — " + (blockedByAdmin != null ? blockedByAdmin : "ResolviaAI Team")},
                                {"Status",        "Permanent — requires administrator review to reverse"}
                        }) +
                        "<p style='margin:20px 0 0;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "If you believe this is an error, please contact our support team directly." +
                        "</p>",
                "Contact Support",
                "mailto:" + SUPPORT_EMAIL,
                COLOR_DANGER,
                buildInfoBox(
                        "To appeal this decision, please write to us at " +
                                "<a href='mailto:" + SUPPORT_EMAIL + "' style='color:" + COLOR_DANGER + ";'>" +
                                SUPPORT_EMAIL + "</a> with your account email and the reason for appeal."
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 11. ACCOUNT DELETED
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendAccountDeletedEmail(String toEmail, String userName,
                                        String reason, String deletedByAdmin) {
        String subject = "Account Removed — ResolviaAI";

        String body = buildEmail(
                userName,
                "Your ResolviaAI account has been removed",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Your ResolviaAI account has been permanently deleted by an administrator. " +
                        "Your account data is retained for audit purposes as per our data retention policy." +
                        "</p>" +
                        buildDetailRows(new String[][]{
                                {"Reason",      reason != null ? reason : "Account removed by administrator"},
                                {"Actioned By", "Administrator — " + (deletedByAdmin != null ? deletedByAdmin : "ResolviaAI Team")}
                        }) +
                        "<p style='margin:20px 0 0;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "If you believe this was done in error, contact our support team and we will review your case." +
                        "</p>",
                "Contact Support",
                "mailto:" + SUPPORT_EMAIL,
                COLOR_DANGER,
                buildInfoBox(
                        "Contact: <a href='mailto:" + SUPPORT_EMAIL +
                                "' style='color:" + COLOR_DANGER + ";'>" + SUPPORT_EMAIL + "</a>"
                )
        );
        send(toEmail, subject, body);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // 12. ACCOUNT RESTORED / REVIVED
    // ═════════════════════════════════════════════════════════════════════════
    @Async
    public void sendAccountRestoredEmail(String toEmail, String userName,
                                         String restoredByAdmin) {
        String subject = "Account Access Restored — ResolviaAI";

        String body = buildEmail(
                userName,
                "Your account has been fully restored",
                "<p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.7;'>" +
                        "Your ResolviaAI account restrictions have been lifted. " +
                        "You now have full access to the platform and can submit support tickets as normal." +
                        "</p>" +
                        buildHighlightBox(COLOR_SUCCESS, "#f0fdf4",
                                "<strong>Restored by:</strong> Administrator — " +
                                        (restoredByAdmin != null ? restoredByAdmin : "ResolviaAI Team") +
                                        "<br>Your account is now in <strong>Active</strong> status."
                        ),
                "Log In Now",
                frontendUrl + "/login.html",
                COLOR_SUCCESS,
                buildInfoBox(
                        "Please ensure your account usage complies with our terms of service " +
                                "to avoid future restrictions."
                )
        );
        send(toEmail, subject, body);
    }


    // ═════════════════════════════════════════════════════════════════════════
    // PRIVATE — Core mail sender
    // ═════════════════════════════════════════════════════════════════════════
    private void send(String to, String subject, String htmlBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(FROM_ADDRESS, FROM_NAME);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            mailSender.send(message);
            log.info("[EmailService] Sent '{}' to {}", subject, to);
        } catch (Exception e) {
            log.error("[EmailService] Failed to send '{}' to {}: {}", subject, to, e.getMessage());
        }
    }


    // ═════════════════════════════════════════════════════════════════════════
    // PRIVATE — HTML Template Builder
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Builds a complete branded HTML email.
     * @param userName      Recipient first/full name
     * @param headline      Short bold headline below greeting
     * @param contentHtml   Main body HTML (paragraphs, cards, etc.)
     * @param ctaText       Call-to-action button text (null to omit)
     * @param ctaUrl        URL for the CTA button
     * @param ctaColor      Hex colour for the CTA button
     * @param footerNote    Small note below CTA (null to omit)
     */
    private String buildEmail(String userName, String headline,
                              String contentHtml, String ctaText,
                              String ctaUrl, String ctaColor,
                              String footerNote) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang='en'><head>")
                .append("<meta charset='UTF-8'>")
                .append("<meta name='viewport' content='width=device-width,initial-scale=1.0'>")
                .append("<title>ResolviaAI</title>")
                .append("</head>")
                .append("<body style='margin:0;padding:0;background:#f1f5f9;font-family:\"Inter\",-apple-system,BlinkMacSystemFont,\"Segoe UI\",sans-serif;-webkit-font-smoothing:antialiased;'>")

                // Outer wrapper
                .append("<table width='100%' cellpadding='0' cellspacing='0' border='0' style='background:#f1f5f9;padding:40px 16px;'>")
                .append("<tr><td align='center'>")
                .append("<table width='100%' cellpadding='0' cellspacing='0' border='0' style='max-width:580px;'>")

                // ── Header band
                .append("<tr><td style='background:linear-gradient(135deg,#3730a3 0%,#4f46e5 50%,#4338ca 100%);")
                .append("border-radius:12px 12px 0 0;padding:32px 40px;text-align:center;'>")
                .append("<p style='margin:0;font-size:22px;font-weight:800;color:#ffffff;letter-spacing:-0.5px;'>")
                .append("Resolvia<span style='color:#a5b4fc;'>AI</span>")
                .append("</p>")
                .append("<p style='margin:4px 0 0;font-size:11px;color:rgba(255,255,255,0.6);letter-spacing:1.5px;text-transform:uppercase;'>")
                .append("Smart Automation. Human Connection.")
                .append("</p>")
                .append("</td></tr>")

                // ── White card body
                .append("<tr><td style='background:#ffffff;padding:40px 40px 32px;'>")

                // Greeting
                .append("<p style='margin:0 0 6px;font-size:22px;font-weight:700;color:#0f172a;letter-spacing:-0.3px;'>")
                .append("Hi ").append(escHtml(userName)).append(",")
                .append("</p>")

                // Headline
                .append("<p style='margin:0 0 28px;font-size:15px;color:#6b7280;line-height:1.5;'>")
                .append(escHtml(headline))
                .append("</p>")

                // Divider
                .append("<hr style='border:none;border-top:1px solid #e2e8f0;margin:0 0 28px;'>")

                // Content
                .append(contentHtml);

        // CTA Button
        if (ctaText != null && !ctaText.isBlank()) {
            sb.append("<div style='margin:32px 0;text-align:center;'>")
                    .append("<a href='").append(ctaUrl).append("' ")
                    .append("style='display:inline-block;padding:14px 36px;background:").append(ctaColor).append(";")
                    .append("color:#ffffff;text-decoration:none;border-radius:8px;font-size:15px;")
                    .append("font-weight:700;letter-spacing:0.1px;'>")
                    .append(ctaText)
                    .append("</a>")
                    .append("</div>");
        }

        // Footer note
        if (footerNote != null && !footerNote.isBlank()) {
            sb.append("<div style='background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;")
                    .append("padding:16px 20px;margin-top:8px;'>")
                    .append("<p style='margin:0;font-size:13px;color:#6b7280;line-height:1.6;'>")
                    .append(footerNote)
                    .append("</p></div>");
        }

        sb.append("</td></tr>")

                // ── Footer strip
                .append("<tr><td style='background:#f8fafc;border-top:1px solid #e2e8f0;")
                .append("border-radius:0 0 12px 12px;padding:24px 40px;'>")
                .append("<p style='margin:0 0 8px;font-size:13px;color:#94a3b8;line-height:1.6;'>")
                .append("This email was sent from <strong>ResolviaAI</strong> to ").append(escHtml(userName)).append(". ")
                .append("If you have questions, contact us at ")
                .append("<a href='mailto:").append(SUPPORT_EMAIL).append("' style='color:#4f46e5;text-decoration:none;'>")
                .append(SUPPORT_EMAIL).append("</a>.")
                .append("</p>")
                .append("<p style='margin:0;font-size:12px;color:#cbd5e1;'>")
                .append("&copy; 2026 ResolviaAI &nbsp;&middot;&nbsp; AI-Powered IT Support Platform")
                .append("</p>")
                .append("</td></tr>")

                .append("</table>")
                .append("</td></tr></table>")
                .append("</body></html>");

        return sb.toString();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Component Builders
    // ─────────────────────────────────────────────────────────────────────────

    private String buildInfoBox(String html) {
        return "<div style='background:#eff6ff;border-left:4px solid #4f46e5;border-radius:0 6px 6px 0;" +
                "padding:14px 18px;margin-top:4px;'>" +
                "<p style='margin:0;font-size:13px;color:#1e40af;line-height:1.6;'>" +
                html + "</p></div>";
    }

    private String buildHighlightBox(String borderColor, String bgColor, String html) {
        return "<div style='background:" + bgColor + ";border:1px solid " + borderColor + "30;" +
                "border-left:4px solid " + borderColor + ";border-radius:0 6px 6px 0;" +
                "padding:16px 20px;margin:4px 0;'>" +
                "<p style='margin:0;font-size:14px;color:#374151;line-height:1.6;'>" +
                html + "</p></div>";
    }

    private String buildTicketCard(String number, String title,
                                   String category, String priority, String status) {
        String statusColor = "Resolved".equalsIgnoreCase(status) ? "#059669" : "#d97706";
        String statusBg    = "Resolved".equalsIgnoreCase(status) ? "#ecfdf5"  : "#fffbeb";

        StringBuilder card = new StringBuilder();
        card.append("<div style='border:1px solid #e2e8f0;border-radius:8px;overflow:hidden;margin:4px 0;'>")
                .append("<div style='background:#f8fafc;padding:10px 18px;border-bottom:1px solid #e2e8f0;'>")
                .append("<span style='font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:1.2px;color:#6b7280;'>")
                .append("Support Ticket").append("</span>")
                .append("</div>")
                .append("<div style='padding:18px;'>")
                .append("<p style='margin:0 0 4px;font-size:16px;font-weight:700;color:#0f172a;'>").append(escHtml(title)).append("</p>")
                .append("<p style='margin:0 0 14px;font-size:13px;color:#94a3b8;'>Ref: ").append(escHtml(number)).append("</p>")
                .append("<table width='100%' cellpadding='0' cellspacing='0'><tr>");

        if (category != null) {
            card.append("<td style='font-size:12px;color:#6b7280;'>Category: <strong style='color:#374151;'>")
                    .append(escHtml(category)).append("</strong></td>");
        }
        if (priority != null) {
            card.append("<td style='font-size:12px;color:#6b7280;'>Priority: <strong style='color:#374151;'>")
                    .append(escHtml(priority)).append("</strong></td>");
        }
        card.append("<td align='right'><span style='display:inline-block;padding:3px 12px;border-radius:99px;")
                .append("font-size:12px;font-weight:700;background:").append(statusBg)
                .append(";color:").append(statusColor).append(";'>")
                .append(escHtml(status)).append("</span></td>")
                .append("</tr></table>")
                .append("</div></div>");

        return card.toString();
    }

    private String buildDetailRows(String[][] rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("<table width='100%' cellpadding='0' cellspacing='0' style='margin:4px 0;border:1px solid #e2e8f0;border-radius:8px;overflow:hidden;'>");
        for (int i = 0; i < rows.length; i++) {
            String bg = i % 2 == 0 ? "#f8fafc" : "#ffffff";
            sb.append("<tr style='background:").append(bg).append(";'>")
                    .append("<td style='padding:12px 18px;font-size:13px;font-weight:600;color:#6b7280;width:40%;border-bottom:1px solid #e2e8f0;'>")
                    .append(escHtml(rows[i][0])).append("</td>")
                    .append("<td style='padding:12px 18px;font-size:13px;color:#374151;border-bottom:1px solid #e2e8f0;'>")
                    .append(rows[i][1]).append("</td></tr>");
        }
        sb.append("</table>");
        return sb.toString();
    }

    private String escHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}