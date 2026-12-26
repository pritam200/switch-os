package com.switchos.auth;

import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;

public record SwitchosPrincipal(UUID userId, String email, boolean admin) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
