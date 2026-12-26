package com.switchos.growth;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReferralService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Duration NEW_ACCOUNT = Duration.ofMinutes(30);

    private final JdbcClient jdbc;
    private final SecureRandom random = new SecureRandom();

    public ReferralService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Referral(String status, String createdAt) {
    }

    public record Summary(String code, int signedUp, int subscribed, int rewarded, List<Referral> referrals) {
    }

    @Transactional
    public String code(UUID userId) {
        var existing = jdbc.sql("select code from referral_link where user_id = ?").param(userId).query(String.class).optional();
        if (existing.isPresent()) {
            return existing.get();
        }
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            try {
                jdbc.sql("insert into referral_link (user_id, code) values (?, ?)").params(userId, sb.toString()).update();
                return sb.toString();
            } catch (DuplicateKeyException collision) {
                continue;
            }
        }
        throw new IllegalStateException("Could not allocate a referral code");
    }

    public Summary summary(UUID userId) {
        String code = code(userId);
        List<Referral> list = jdbc.sql("select status, to_char(created_at, 'YYYY-MM-DD') from referral where referrer_id = ? order by created_at desc")
                .param(userId).query((rs, n) -> new Referral(rs.getString(1), rs.getString(2))).list();
        int signedUp = (int) list.stream().filter(r -> r.status().equals("signed_up")).count();
        int subscribed = (int) list.stream().filter(r -> r.status().equals("subscribed")).count();
        int rewarded = (int) list.stream().filter(r -> r.status().equals("rewarded")).count();
        return new Summary(code, signedUp, subscribed, rewarded, list);
    }

    @Transactional
    public void attribute(UUID inviteeId, String code) {
        if (code == null || code.isBlank() || code.length() > 16) {
            return;
        }
        var referrer = jdbc.sql("select user_id from referral_link where code = ?").param(code.trim().toUpperCase()).query(UUID.class).optional();
        if (referrer.isEmpty() || referrer.get().equals(inviteeId)) {
            return;
        }
        boolean isNew = jdbc.sql("select created_at > now() - make_interval(mins => ?) from app_user where id = ?")
                .params((int) NEW_ACCOUNT.toMinutes(), inviteeId).query(Boolean.class).optional().orElse(false);
        if (!isNew) {
            return;
        }
        jdbc.sql("""
                        insert into referral (referrer_id, invitee_id, code, status) values (?, ?, ?, 'signed_up')
                        on conflict (invitee_id) where invitee_id is not null do nothing
                        """)
                .params(referrer.get(), inviteeId, code.trim().toUpperCase()).update();
    }

    public void markSubscribed(UUID inviteeId) {
        jdbc.sql("update referral set status = 'subscribed' where invitee_id = ? and status = 'signed_up'").param(inviteeId).update();
    }
}
