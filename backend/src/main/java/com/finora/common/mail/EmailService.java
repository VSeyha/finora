package com.finora.common.mail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Multi-provider transactional email service.
 *
 * <p>Provider priority (automatic):
 * <ol>
 *   <li><b>Google Apps Script Gmail Webhook</b> ({@code GOOGLE_MAIL_WEBHOOK_URL}) — 100% free via your own Gmail
 *       over HTTPS port 443, works on Render Free without a custom domain.</li>
 *   <li><b>Resend HTTPS API</b> ({@code RESEND_API_KEY}, or auto-upgraded when {@code MAIL_HOST=smtp.resend.com}
 *       and {@code MAIL_PASSWORD} starts with {@code re_}).</li>
 *   <li><b>Brevo HTTPS API</b> ({@code BREVO_API_KEY}) — free tier (300/day).</li>
 *   <li><b>SMTP via Spring JavaMailSender</b> — works locally (Mailhog) or on hosts with outbound SMTP access.</li>
 * </ol>
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final URI RESEND_ENDPOINT = URI.create("https://api.resend.com/emails");
    private static final URI BREVO_ENDPOINT = URI.create("https://api.brevo.com/v3/smtp/email");

    private final Optional<JavaMailSender> mailSender;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String mailFrom;
    private final String mailFromName;
    private final String gasWebhookUrl;
    private final String gasWebhookSecret;
    private final String resendApiKey;
    private final String brevoApiKey;
    private final String smtpHost;
    private final String smtpPassword;

    public EmailService(
            Optional<JavaMailSender> mailSender,
            ObjectMapper objectMapper,
            @Value("${finora.mail.from:no-reply@finora.local}") String mailFrom,
            @Value("${finora.mail.from-name:Finora}") String mailFromName,
            @Value("${finora.mail.gas-webhook-url:}") String gasWebhookUrl,
            @Value("${finora.mail.gas-webhook-secret:}") String gasWebhookSecret,
            @Value("${finora.mail.resend-api-key:}") String resendApiKey,
            @Value("${finora.mail.brevo-api-key:}") String brevoApiKey,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${spring.mail.password:}") String smtpPassword
    ) {
        this.mailSender = mailSender;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.mailFrom = mailFrom;
        this.mailFromName = mailFromName;
        this.gasWebhookUrl = gasWebhookUrl != null ? gasWebhookUrl.trim() : "";
        this.gasWebhookSecret = gasWebhookSecret != null ? gasWebhookSecret.trim() : "";
        this.resendApiKey = resendApiKey != null ? resendApiKey.trim() : "";
        this.brevoApiKey = brevoApiKey != null ? brevoApiKey.trim() : "";
        this.smtpHost = smtpHost != null ? smtpHost.trim() : "";
        this.smtpPassword = smtpPassword != null ? smtpPassword.trim() : "";
    }

    public enum Provider {
        GOOGLE_APPS_SCRIPT,
        RESEND_API,
        BREVO_API,
        SMTP,
        NONE
    }

    public Provider resolveProvider() {
        if (!gasWebhookUrl.isBlank()) {
            return Provider.GOOGLE_APPS_SCRIPT;
        }
        if (!resolveResendApiKey().isBlank()) {
            return Provider.RESEND_API;
        }
        if (!brevoApiKey.isBlank()) {
            return Provider.BREVO_API;
        }
        if (mailSender.isPresent() && !smtpHost.isBlank()) {
            return Provider.SMTP;
        }
        return Provider.NONE;
    }

    public boolean sendPasswordResetEmail(String recipientEmail, String recipientName, String resetUrl) {
        String subject = "Finora — Reset Your Password";
        String safeName = (recipientName == null || recipientName.isBlank()) ? "there" : recipientName.trim();
        String textBody = buildResetText(safeName, resetUrl);
        String htmlBody = buildResetHtml(safeName, resetUrl);
        return sendEmail(recipientEmail, subject, textBody, htmlBody);
    }

    public boolean sendEmail(String recipientEmail, String subject, String textBody, String htmlBody) {
        Provider provider = resolveProvider();
        return switch (provider) {
            case GOOGLE_APPS_SCRIPT -> sendViaGoogleAppsScript(recipientEmail, subject, textBody, htmlBody);
            case RESEND_API -> sendViaResendApi(recipientEmail, subject, textBody, htmlBody);
            case BREVO_API -> sendViaBrevoApi(recipientEmail, subject, textBody, htmlBody);
            case SMTP -> sendViaSmtp(recipientEmail, subject, textBody, htmlBody);
            case NONE -> {
                log.warn("Email to {} skipped: no email provider configured (set GOOGLE_MAIL_WEBHOOK_URL, RESEND_API_KEY, BREVO_API_KEY, or MAIL_HOST).", recipientEmail);
                yield false;
            }
        };
    }

    private String resolveResendApiKey() {
        if (!resendApiKey.isBlank()) {
            return resendApiKey;
        }
        if (smtpHost.equalsIgnoreCase("smtp.resend.com") && smtpPassword.startsWith("re_")) {
            return smtpPassword;
        }
        return "";
    }

    private boolean sendViaGoogleAppsScript(String recipientEmail, String subject, String textBody, String htmlBody) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            if (!gasWebhookSecret.isBlank()) {
                payload.put("secret", gasWebhookSecret);
            }
            payload.put("to", recipientEmail);
            payload.put("subject", subject);
            payload.put("text", textBody);
            payload.put("html", htmlBody);
            payload.put("fromName", mailFromName);

            String json = objectMapper.writeValueAsString(payload);
            HttpRequest req = HttpRequest.newBuilder(URI.create(gasWebhookUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            String body = res.body() != null ? res.body().trim() : "";

            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                log.error("Google Apps Script webhook failed for {} (HTTP {}): {}", recipientEmail, res.statusCode(), truncate(body));
                return false;
            }
            if (body.startsWith("<!DOCTYPE") || body.startsWith("<html") || body.contains("accounts.google.com")) {
                log.error("Google Apps Script webhook returned HTML login/error page for {}. Ensure Web App 'Who has access' is set to 'Anyone'.", recipientEmail);
                return false;
            }
            if (body.startsWith("{")) {
                JsonNode node = objectMapper.readTree(body);
                if (node.has("ok") && !node.get("ok").asBoolean()) {
                    log.error("Google Apps Script webhook rejected email to {}: {}", recipientEmail, truncate(body));
                    return false;
                }
            }
            log.info("Email delivered to {} via Google Apps Script Gmail webhook (HTTP {}).", recipientEmail, res.statusCode());
            return true;
        } catch (Exception ex) {
            log.error("Google Apps Script webhook error for {}: {}", recipientEmail, ex.getMessage());
            return false;
        }
    }

    private boolean sendViaResendApi(String recipientEmail, String subject, String textBody, String htmlBody) {
        try {
            String fromHeader = mailFrom.contains("<")
                    ? mailFrom
                    : String.format("%s <%s>", mailFromName, mailFrom);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", fromHeader);
            payload.put("to", List.of(recipientEmail));
            payload.put("subject", subject);
            payload.put("html", htmlBody);
            payload.put("text", textBody);

            String json = objectMapper.writeValueAsString(payload);
            HttpRequest req = HttpRequest.newBuilder(RESEND_ENDPOINT)
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + resolveResendApiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                log.info("Email delivered to {} via Resend HTTPS API (HTTP {}).", recipientEmail, res.statusCode());
                return true;
            }
            log.error("Resend HTTPS API failed for {} (HTTP {}): {}", recipientEmail, res.statusCode(), res.body());
            return false;
        } catch (Exception ex) {
            log.error("Resend HTTPS API error for {}: {}", recipientEmail, ex.getMessage());
            return false;
        }
    }

    private boolean sendViaBrevoApi(String recipientEmail, String subject, String textBody, String htmlBody) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sender", Map.of("name", mailFromName, "email", extractEmailAddress(mailFrom)));
            payload.put("to", List.of(Map.of("email", recipientEmail)));
            payload.put("subject", subject);
            payload.put("htmlContent", htmlBody);
            payload.put("textContent", textBody);

            String json = objectMapper.writeValueAsString(payload);
            HttpRequest req = HttpRequest.newBuilder(BREVO_ENDPOINT)
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", brevoApiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                log.info("Email delivered to {} via Brevo HTTPS API (HTTP {}).", recipientEmail, res.statusCode());
                return true;
            }
            log.error("Brevo HTTPS API failed for {} (HTTP {}): {}", recipientEmail, res.statusCode(), res.body());
            return false;
        } catch (Exception ex) {
            log.error("Brevo HTTPS API error for {}: {}", recipientEmail, ex.getMessage());
            return false;
        }
    }

    private boolean sendViaSmtp(String recipientEmail, String subject, String textBody, String htmlBody) {
        if (mailSender.isEmpty()) {
            return false;
        }
        try {
            JavaMailSender sender = mailSender.get();
            MimeMessage mime = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
            helper.setFrom(extractEmailAddress(mailFrom), mailFromName);
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(textBody, htmlBody);
            sender.send(mime);
            log.info("Email delivered to {} via SMTP ({}).", recipientEmail, smtpHost);
            return true;
        } catch (Exception ex) {
            log.error("SMTP delivery failed for {} via {}: {}", recipientEmail, smtpHost, ex.getMessage());
            return false;
        }
    }

    private static String truncate(String s) {
        if (s == null) return "";
        return s.length() <= 300 ? s : s.substring(0, 300) + "...";
    }

    private static String extractEmailAddress(String rawFrom) {
        if (rawFrom == null) return "no-reply@finora.local";
        int lt = rawFrom.indexOf('<');
        int gt = rawFrom.indexOf('>');
        if (lt >= 0 && gt > lt) {
            return rawFrom.substring(lt + 1, gt).trim();
        }
        return rawFrom.trim();
    }

    private static String buildResetText(String name, String resetUrl) {
        return "Hi " + name + ",\n\n"
                + "We received a request to reset the password for your Finora account.\n\n"
                + "Use the link below to choose a new password (this link expires in 30 minutes):\n"
                + resetUrl + "\n\n"
                + "If you did not request a password reset, you can safely ignore this email — your password will remain unchanged.\n\n"
                + "— Finora Personal Finance";
    }

    private static String buildResetHtml(String name, String resetUrl) {
        String escapedName = escapeHtml(name);
        String escapedUrl = escapeHtml(resetUrl);
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>Reset Your Finora Password</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0f172a;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:520px;background-color:#ffffff;border:1px solid #e2e8f0;border-radius:16px;overflow:hidden;">
                          <tr>
                            <td style="padding:24px 28px 16px 28px;border-bottom:1px solid #f1f5f9;">
                              <table role="presentation" cellspacing="0" cellpadding="0">
                                <tr>
                                  <td style="width:36px;height:36px;background-color:#059669;border-radius:10px;text-align:center;vertical-align:middle;color:#ffffff;font-weight:700;font-size:18px;">
                                    F
                                  </td>
                                  <td style="padding-left:12px;">
                                    <div style="font-size:17px;font-weight:700;color:#0f172a;line-height:1.2;">Finora</div>
                                    <div style="font-size:12px;color:#64748b;">Personal Finance</div>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:28px;">
                              <h1 style="margin:0 0 12px 0;font-size:20px;font-weight:700;color:#0f172a;">Reset your password</h1>
                              <p style="margin:0 0 16px 0;font-size:14px;line-height:1.6;color:#334155;">
                                Hi %s,
                              </p>
                              <p style="margin:0 0 24px 0;font-size:14px;line-height:1.6;color:#334155;">
                                We received a request to reset the password for your Finora account. Click the button below to choose a new password.
                              </p>
                              <table role="presentation" cellspacing="0" cellpadding="0" style="margin:0 0 24px 0;">
                                <tr>
                                  <td style="border-radius:10px;background-color:#059669;">
                                    <a href="%s" target="_blank" style="display:inline-block;padding:12px 24px;font-size:14px;font-weight:600;color:#ffffff;text-decoration:none;border-radius:10px;">
                                      Reset Password
                                    </a>
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0 0 12px 0;font-size:12px;line-height:1.6;color:#64748b;">
                                This link expires in <strong>30 minutes</strong> and can only be used once.
                              </p>
                              <p style="margin:0 0 8px 0;font-size:12px;line-height:1.5;color:#64748b;">
                                If the button doesn't work, copy and paste this URL into your browser:
                              </p>
                              <p style="margin:0 0 20px 0;font-size:12px;line-height:1.5;word-break:break-all;color:#059669;">
                                <a href="%s" style="color:#059669;text-decoration:underline;">%s</a>
                              </p>
                              <hr style="border:none;border-top:1px solid #e2e8f0;margin:20px 0;" />
                              <p style="margin:0;font-size:12px;line-height:1.5;color:#94a3b8;">
                                If you didn't request a password reset, you can safely ignore this email. Your password will remain unchanged.
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(escapedName, escapedUrl, escapedUrl, escapedUrl);
    }

    private static String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
