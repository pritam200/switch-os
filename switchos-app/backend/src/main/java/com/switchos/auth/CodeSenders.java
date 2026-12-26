package com.switchos.auth;

import com.switchos.mail.SmtpMail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
class CodeSenders {

    private static final Logger log = LoggerFactory.getLogger(CodeSenders.class);

    @Bean
    @Profile("dev")
    @ConditionalOnProperty(name = "switchos.auth.code-sender", havingValue = "log")
    CodeSender devConsoleCodeSender() {
        return (email, code) -> log.warn("DEV ONLY sign-in code {} (never enable outside local development)", code);
    }

    @Bean
    @ConditionalOnProperty(name = "switchos.auth.code-sender", havingValue = "smtp")
    CodeSender smtpCodeSender(SmtpMail mail) {
        return (email, code) -> mail.send(email, "Your SwitchOS sign-in code: " + code,
                "Your SwitchOS sign-in code is " + code + ".\n\n"
                        + "It expires in 10 minutes. If you did not ask for it, you can ignore this email.\n");
    }

    @Bean
    @ConditionalOnProperty(name = "switchos.auth.code-sender", havingValue = "none", matchIfMissing = true)
    CodeSender unconfiguredCodeSender() {
        return (email, code) -> {
            throw new EmailDeliveryUnavailableException();
        };
    }
}
