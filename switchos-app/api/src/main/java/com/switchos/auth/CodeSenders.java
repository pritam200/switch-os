package com.switchos.auth;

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
    @ConditionalOnProperty(name = "switchos.auth.code-sender", havingValue = "none", matchIfMissing = true)
    CodeSender unconfiguredCodeSender() {
        return (email, code) -> {
            throw new EmailDeliveryUnavailableException();
        };
    }
}
