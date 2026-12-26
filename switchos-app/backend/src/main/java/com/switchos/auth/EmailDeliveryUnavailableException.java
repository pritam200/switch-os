package com.switchos.auth;

public class EmailDeliveryUnavailableException extends RuntimeException {

    public EmailDeliveryUnavailableException() {
        super("Email delivery is not configured");
    }

    public EmailDeliveryUnavailableException(Throwable cause) {
        super("Email delivery failed", cause);
    }
}
