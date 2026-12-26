package com.switchos.auth;

import java.io.Serial;
import java.io.Serializable;
import java.security.Principal;
import java.util.UUID;

public record SwitchosPrincipal(UUID userId, String email, boolean admin) implements Principal, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Override
    public String getName() {
        return userId.toString();
    }

    @Override
    public String toString() {
        return "SwitchosPrincipal[" + userId + "]";
    }
}
