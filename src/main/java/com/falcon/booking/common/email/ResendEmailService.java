package com.falcon.booking.common.email;

import com.falcon.booking.common.email.dto.EmailAttachment;
import com.falcon.booking.common.email.dto.EmailInlineImage;
import com.falcon.booking.common.email.dto.EmailRequest;
import com.falcon.booking.common.email.exception.EmailSendingException;
import com.resend.*;
import com.resend.services.emails.model.Attachment;
import com.resend.services.emails.model.CreateEmailOptions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Base64;

@Service("resendEmailService")
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "resend")
@RequiredArgsConstructor
@Slf4j
public class ResendEmailService implements EmailService {

    private final Resend resend;

    @Value("${mail.from-address:noreply@falconbooking.org}")
    private String fromAddress;

    @Value("${mail.from-name:Falcon Booking}")
    private String fromName;

    @Override
    @Async("emailExecutor")
    public void send(EmailRequest request) {

        try {
            String formattedFrom = (fromName != null && !fromName.isBlank())
                    ? fromName + " <" + fromAddress + ">"
                    : fromAddress;
            CreateEmailOptions.Builder builder = CreateEmailOptions.builder()
                    .from(formattedFrom)
                    .to(request.to())
                    .subject(request.subject())
                    .html(request.body());

            if (request.attachments() != null) {

                for (EmailAttachment attachment : request.attachments()) {
                    builder.addAttachment(Attachment.builder()
                                    .fileName(attachment.fileName())
                                    .content(Base64.getEncoder().encodeToString(attachment.data()))
                                    .build());
                }

            }

            if (request.inlineImages() != null) {

                for (EmailInlineImage inline : request.inlineImages()) {
                    builder.addAttachment(Attachment.builder()
                            .fileName(inline.contentId())
                            .content(Base64.getEncoder().encodeToString(inline.data()))
                            .contentType(inline.contentType())
                            .contentId(inline.contentId())
                            .build());
                }

            }

            resend.emails().send(builder.build());

            log.info("Email sent successfully to {}", request.to());

        } catch (Exception ex) {
            log.error("Failed to send email to {}", request.to(), ex);
            throw new EmailSendingException("Unable to send email.", ex);
        }
    }
}