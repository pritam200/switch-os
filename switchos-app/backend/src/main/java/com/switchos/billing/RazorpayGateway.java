package com.switchos.billing;

import java.util.UUID;

public interface RazorpayGateway {

    record CreatedSubscription(String id, String shortUrl) {
    }

    CreatedSubscription createSubscription(String planId, int totalCount, UUID userId);

    default void cancelSubscription(String subscriptionId, boolean atCycleEnd) {
    }
}
