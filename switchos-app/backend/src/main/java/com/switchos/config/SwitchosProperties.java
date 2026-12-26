package com.switchos.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("switchos")
public record SwitchosProperties(@NotBlank String webBaseUrl, @Valid @NotNull Auth auth, @Valid Content content) {

    public record Auth(
            @NotBlank String codePepper,
            @NotNull Duration codeTtl,
            @Min(1) int maxAttempts,
            @Min(1) int maxCodesPerWindow,
            @NotNull Duration codeWindow,
            @NotBlank String codeSender) {
    }

    public record Content(String devLoadPath) {
    }
}
