package com.falcon.booking.common.email;

import com.falcon.booking.config.ResendConfig;
import com.resend.Resend;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class EmailProviderConditionalTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ResendConfig.class, ResendEmailService.class, SmtpEmailService.class)
            .withPropertyValues(
                    "resend.api-key=test-key",
                    "mail.from-address=noreply@falconbooking.org",
                    "mail.from-name=Falcon Booking",
                    "spring.mail.username=test@falcon.com"
            );

    @Test
    void shouldRegisterSmtpEmailServiceByDefault() {
        contextRunner
                .withBean(JavaMailSender.class, () -> mock(JavaMailSender.class))
                .run(context -> {
                    assertThat(context).hasSingleBean(EmailService.class);
                    assertThat(context).hasSingleBean(SmtpEmailService.class);
                    assertThat(context).doesNotHaveBean(ResendEmailService.class);
                    assertThat(context).doesNotHaveBean(Resend.class);
                });
    }

    @Test
    void shouldRegisterResendEmailServiceWhenProviderIsResend() {
        contextRunner
                .withPropertyValues("app.mail.provider=resend")
                .run(context -> {
                    assertThat(context).hasSingleBean(EmailService.class);
                    assertThat(context).hasSingleBean(ResendEmailService.class);
                    assertThat(context).hasSingleBean(Resend.class);
                    assertThat(context).doesNotHaveBean(SmtpEmailService.class);
                });
    }

    @Test
    void shouldRegisterSmtpEmailServiceWhenProviderIsSmtp() {
        contextRunner
                .withBean(JavaMailSender.class, () -> mock(JavaMailSender.class))
                .withPropertyValues("app.mail.provider=smtp")
                .run(context -> {
                    assertThat(context).hasSingleBean(EmailService.class);
                    assertThat(context).hasSingleBean(SmtpEmailService.class);
                    assertThat(context).doesNotHaveBean(ResendEmailService.class);
                    assertThat(context).doesNotHaveBean(Resend.class);
                });
    }
}
