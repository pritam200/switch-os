package com.switchos.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.switchos.auth.EmailDeliveryUnavailableException;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class SmtpMailTest {

    static class CapturingSender extends JavaMailSenderImpl {
        final List<MimeMessage> sent = new ArrayList<>();
        boolean fail;

        @Override
        public void send(MimeMessage message) {
            if (fail) {
                throw new MailSendException("connection refused");
            }
            sent.add(message);
        }
    }

    @Test
    void sendsPlainTextFromConfiguredSender() throws Exception {
        CapturingSender sender = new CapturingSender();
        new SmtpMail(sender, "no-reply@switchos.in", "SwitchOS").send("asha@example.com", "Your code: 123456", "Code 123456");
        MimeMessage message = sender.sent.getFirst();
        InternetAddress from = (InternetAddress) message.getFrom()[0];
        assertThat(from.getAddress()).isEqualTo("no-reply@switchos.in");
        assertThat(from.getPersonal()).isEqualTo("SwitchOS");
        assertThat(message.getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo("asha@example.com");
        assertThat(message.getSubject()).isEqualTo("Your code: 123456");
        assertThat(message.getContent().toString()).isEqualTo("Code 123456");
    }

    @Test
    void deliveryFailureBecomesUnavailable() {
        CapturingSender sender = new CapturingSender();
        sender.fail = true;
        SmtpMail mail = new SmtpMail(sender, "no-reply@switchos.in", "SwitchOS");
        assertThatThrownBy(() -> mail.send("asha@example.com", "s", "t")).isInstanceOf(EmailDeliveryUnavailableException.class);
    }

    @Test
    void refusesToStartWithoutFromAddress() {
        assertThatThrownBy(() -> new SmtpMail(new CapturingSender(), "", "SwitchOS")).isInstanceOf(IllegalStateException.class);
    }
}
