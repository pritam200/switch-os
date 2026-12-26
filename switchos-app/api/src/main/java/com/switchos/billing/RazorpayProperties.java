package com.switchos.billing;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("switchos.razorpay")
public record RazorpayProperties(String keyId, String keySecret, String webhookSecret, String monthlyPlanId, String annualPlanId) {

    public boolean configured() {
        return notBlank(keyId) && notBlank(keySecret) && notBlank(webhookSecret) && notBlank(monthlyPlanId);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
