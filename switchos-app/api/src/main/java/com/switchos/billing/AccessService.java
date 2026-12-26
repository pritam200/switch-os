package com.switchos.billing;

import com.switchos.common.ApiProblem;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccessService {

    public static final Duration TRIAL = Duration.ofDays(3);
    public static final Duration GRACE = Duration.ofDays(3);

    private final JdbcClient jdbc;
    private final Clock clock;

    public AccessService(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record SubscriptionState(String status, String planCode, Instant trialEndsAt, Instant currentPeriodEnd,
                                    Instant foundingPriceLockUntil, boolean hasAccess) {
    }

    @Transactional
    public SubscriptionState state(UUID userId) {
        jdbc.sql("""
                        insert into subscription (user_id, status, plan_code, trial_ends_at)
                        select id, 'trialing', 'trial', ? from app_user where id = ?
                        on conflict (user_id) do nothing
                        """)
                .params(Timestamp.from(clock.instant().plus(TRIAL)), userId).update();
        return jdbc.sql("""
                        select status, plan_code, trial_ends_at, current_period_end, founding_price_lock_until
                        from subscription where user_id = ?
                        """)
                .param(userId)
                .query((rs, n) -> {
                    Instant trialEnds = instant(rs.getTimestamp(3));
                    Instant periodEnd = instant(rs.getTimestamp(4));
                    String status = rs.getString(1);
                    return new SubscriptionState(status, rs.getString(2), trialEnds, periodEnd, instant(rs.getTimestamp(5)),
                            hasAccess(status, trialEnds, periodEnd, clock.instant()));
                })
                .single();
    }

    public void requireAccess(UUID userId) {
        if (!state(userId).hasAccess()) {
            throw new ApiProblem(HttpStatus.PAYMENT_REQUIRED, "Your trial has ended. Subscribe to keep your plan going.");
        }
    }

    static boolean hasAccess(String status, Instant trialEnds, Instant periodEnd, Instant now) {
        return switch (status) {
            case "trialing" -> trialEnds != null && now.isBefore(trialEnds);
            case "active" -> periodEnd == null || now.isBefore(periodEnd.plus(GRACE));
            case "past_due" -> periodEnd != null && now.isBefore(periodEnd.plus(GRACE));
            case "cancelled" -> periodEnd != null && now.isBefore(periodEnd);
            default -> false;
        };
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
