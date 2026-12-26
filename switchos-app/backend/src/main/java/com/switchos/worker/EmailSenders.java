package com.switchos.worker;

import com.switchos.mail.SmtpMail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class EmailSenders {

    private static final Logger log = LoggerFactory.getLogger(EmailSenders.class);

    @Bean
    @ConditionalOnExpression("'${spring.mail.host:}' != ''")
    EmailSender smtpEmailSender(SmtpMail mail) {
        return mail::send;
    }

    @Bean
    @ConditionalOnExpression("'${spring.mail.host:}' == ''")
    EmailSender loggingEmailSender() {
        return (to, subject, text) -> log.info("Email delivery not configured; skipped reminder \"{}\"", subject);
    }
}
