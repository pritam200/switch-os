package com.switchos.mail;

import com.switchos.auth.EmailDeliveryUnavailableException;
import jakarta.mail.MessagingException;
import java.io.UnsupportedEncodingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "spring.mail.host")
public class SmtpMail {

    private static final Logger log = LoggerFactory.getLogger(SmtpMail.class);

    private final JavaMailSender sender;
    private final String from;
    private final String fromName;

    public SmtpMail(JavaMailSender sender,
                    @Value("${switchos.mail.from:}") String from,
                    @Value("${switchos.mail.from-name:SwitchOS}") String fromName) {
        if (from == null || from.isBlank()) {
            throw new IllegalStateException("switchos.mail.from must be set when spring.mail.host is set");
        }
        this.sender = sender;
        this.from = from;
        this.fromName = fromName;
    }

    public void send(String to, String subject, String text) {
        try {
            var message = sender.createMimeMessage();
            var helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(from, fromName);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text);
            sender.send(message);
        } catch (MailException | MessagingException | UnsupportedEncodingException e) {
            log.error("SMTP delivery failed: {}", e.getMessage());
            throw new EmailDeliveryUnavailableException(e);
        }
    }
}
