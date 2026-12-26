package com.switchos.auth;

public class EmailDeliveryUnavailableException extends RuntimeException {

    public EmailDeliveryUnavailableException() {
        super("Email delivery is not configured");
    }
}
