package com.switchos.auth;

import com.switchos.config.SwitchosProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthProvidersController {

    private final boolean google;
    private final boolean email;

    public AuthProvidersController(ObjectProvider<ClientRegistrationRepository> registrations, SwitchosProperties properties) {
        this.google = registrations.getIfAvailable() != null;
        this.email = !"none".equals(properties.auth().codeSender());
    }

    @GetMapping("/providers")
    public Providers providers() {
        return new Providers(email, google);
    }

    public record Providers(boolean email, boolean google) {
    }
}
