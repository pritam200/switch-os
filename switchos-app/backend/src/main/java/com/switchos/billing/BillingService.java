package com.switchos.billing;

import com.switchos.common.ApiProblem;
import com.switchos.growth.ReferralService;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);

    private final JdbcClient jdbc;
    private final RazorpayProperties props;
    private final RazorpayGateway gateway;
    private final AccessService access;
    private final ReferralService referrals;
    private final JsonMapper json;
    private final Clock clock;

    public BillingService(JdbcClient jdbc, RazorpayProperties props, RazorpayGateway gateway, AccessService access, ReferralService referrals,
                          JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.props = props;
        this.gateway = gateway;
        this.access = access;
        this.referrals = referrals;
        this.json = json;
        this.clock = clock;
    }

    public record Checkout(String keyId, String subscriptionId, String shortUrl, String plan) {
    }

    @Transactional
    public Checkout subscribe(UUID userId, String plan) {
        if (!props.configured()) {
            throw new ApiProblem(HttpStatus.SERVICE_UNAVAILABLE, "Payments are not switched on yet");
        }
        String planId = switch (plan) {
            case "monthly" -> props.monthlyPlanId();
            case "annual" -> Optional.ofNullable(props.annualPlanId()).filter(s -> !s.isBlank())
                    .orElseThrow(() -> ApiProblem.badRequest("Annual plan is not available yet"));
            default -> throw ApiProblem.badRequest("Unknown plan");
        };
        AccessService.SubscriptionState state = access.state(userId);
        if (state.status().equals("active")) {
            throw ApiProblem.conflict("You already have an active subscription");
        }
        RazorpayGateway.CreatedSubscription created = gateway.createSubscription(planId, plan.equals("annual") ? 10 : 120, userId);
        jdbc.sql("update subscription set razorpay_subscription_id = ?, plan_code = ?, updated_at = now() where user_id = ?")
                .params(created.id(), plan, userId).update();
        return new Checkout(props.keyId(), created.id(), created.shortUrl(), plan);
    }

    @Transactional
    public AccessService.SubscriptionState cancel(UUID userId, boolean immediately) {
        AccessService.SubscriptionState state = access.state(userId);
        String subscriptionId = jdbc.sql("select razorpay_subscription_id from subscription where user_id = ?").param(userId)
                .query(String.class).optional().orElse(null);
        boolean billable = subscriptionId != null && (state.status().equals("active") || state.status().equals("past_due")
                || (state.status().equals("trialing") && !"trial".equals(state.planCode())));
        if (billable) {
            gateway.cancelSubscription(subscriptionId, !immediately);
            jdbc.sql("update subscription set status = 'cancelled', updated_at = now() where user_id = ?").param(userId).update();
        } else if (!immediately) {
            throw ApiProblem.conflict("You don't have a paid subscription to cancel");
        }
        return access.state(userId);
    }

    public boolean validSignature(byte[] body, String signature) {
        if (signature == null || props.webhookSecret() == null || props.webhookSecret().isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.webhookSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = HexFormat.of().formatHex(mac.doFinal(body)).getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(expected, signature.trim().toLowerCase().getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }

    @Transactional
    public void handleWebhook(byte[] body, String signature, String eventId) {
        if (!validSignature(body, signature)) {
            log.warn("Rejected Razorpay webhook with an invalid signature");
            throw new ApiProblem(HttpStatus.BAD_REQUEST, "Invalid signature");
        }
        JsonNode root = json.readTree(body);
        String type = root.path("event").asString("");
        String id = eventId == null || eventId.isBlank() ? type + ":" + root.path("created_at").asString("") : eventId;
        try {
            jdbc.sql("insert into payment_event (event_id, event_type, signature_valid, payload) values (?, ?, true, ?::jsonb)")
                    .params(id, type, new String(body, StandardCharsets.UTF_8)).update();
        } catch (DuplicateKeyException duplicate) {
            return;
        }
        if (type.startsWith("subscription.")) {
            applySubscriptionEvent(type, root.path("payload").path("subscription").path("entity"));
        }
        jdbc.sql("update payment_event set processed_at = now() where event_id = ?").param(id).update();
    }

    private void applySubscriptionEvent(String type, JsonNode entity) {
        String subscriptionId = entity.path("id").asString(null);
        if (subscriptionId == null) {
            return;
        }
        Optional<UUID> user = jdbc.sql("select user_id from subscription where razorpay_subscription_id = ?").param(subscriptionId)
                .query(UUID.class).optional();
        if (user.isEmpty()) {
            log.warn("Razorpay webhook for an unknown subscription");
            return;
        }
        String status = switch (type) {
            case "subscription.activated", "subscription.charged", "subscription.resumed" -> "active";
            case "subscription.pending", "subscription.halted" -> "past_due";
            case "subscription.cancelled" -> "cancelled";
            case "subscription.completed" -> "expired";
            default -> null;
        };
        if (status == null) {
            return;
        }
        Timestamp periodEnd = entity.hasNonNull("current_end")
                ? Timestamp.from(Instant.ofEpochSecond(entity.path("current_end").asLong()))
                : null;
        Timestamp lock = Timestamp.from(clock.instant().atOffset(ZoneOffset.UTC).plusMonths(12).toInstant());
        jdbc.sql("""
                        update subscription set status = ?, current_period_end = coalesce(?, current_period_end),
                            founding_price_lock_until = case when ? = 'active' then coalesce(founding_price_lock_until, ?) else founding_price_lock_until end,
                            updated_at = now()
                        where user_id = ?
                        """)
                .params(status, periodEnd, status, lock, user.get()).update();
        if (status.equals("active")) {
            referrals.markSubscribed(user.get());
        }
    }
}
