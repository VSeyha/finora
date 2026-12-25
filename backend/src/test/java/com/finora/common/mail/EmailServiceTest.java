package com.finora.common.mail;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class EmailServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void prioritizesGoogleAppsScriptWebhookWhenConfigured() {
        EmailService svc = new EmailService(
                Optional.of(mock(JavaMailSender.class)), objectMapper, "no-reply@finora.app", "Finora",
                "https://script.google.com/macros/s/test-id/exec", "my-secret",
                "re_test_123", "xkeysib-123", "smtp.resend.com", "re_old"
        );
        assertThat(svc.resolveProvider()).isEqualTo(EmailService.Provider.GOOGLE_APPS_SCRIPT);
    }

    @Test
    void selectsResendApiWhenResendKeyConfigured() {
        EmailService svc = new EmailService(
                Optional.empty(), objectMapper, "no-reply@finora.app", "Finora",
                "", "", "re_test_123", "", "", ""
        );
        assertThat(svc.resolveProvider()).isEqualTo(EmailService.Provider.RESEND_API);
    }

    @Test
    void autoUpgradesLegacyResendSmtpConfigToHttpsApi() {
        EmailService svc = new EmailService(
                Optional.of(mock(JavaMailSender.class)), objectMapper, "onboarding@resend.dev", "Finora",
                "", "", "", "", "smtp.resend.com", "re_live_legacy_key"
        );
        assertThat(svc.resolveProvider()).isEqualTo(EmailService.Provider.RESEND_API);
    }

    @Test
    void selectsBrevoApiWhenBrevoKeyConfigured() {
        EmailService svc = new EmailService(
                Optional.empty(), objectMapper, "me@gmail.com", "Finora",
                "", "", "", "xkeysib-test-123", "", ""
        );
        assertThat(svc.resolveProvider()).isEqualTo(EmailService.Provider.BREVO_API);
    }

    @Test
    void fallsBackToSmtpWhenOnlySmtpHostConfigured() {
        EmailService svc = new EmailService(
                Optional.of(mock(JavaMailSender.class)), objectMapper, "no-reply@finora.local", "Finora",
                "", "", "", "", "localhost", ""
        );
        assertThat(svc.resolveProvider()).isEqualTo(EmailService.Provider.SMTP);
    }

    @Test
    void returnsNoneWhenNoProviderConfigured() {
        EmailService svc = new EmailService(
                Optional.empty(), objectMapper, "no-reply@finora.local", "Finora",
                "", "", "", "", "", ""
        );
        assertThat(svc.resolveProvider()).isEqualTo(EmailService.Provider.NONE);
    }
}
