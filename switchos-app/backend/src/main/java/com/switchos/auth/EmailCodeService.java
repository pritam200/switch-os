package com.switchos.auth;

import com.switchos.config.SwitchosProperties;
import com.switchos.user.AppUser;
import com.switchos.user.UserAccounts;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailCodeService {

    private final JdbcClient jdbc;
    private final CodeSender sender;
    private final UserAccounts accounts;
    private final SwitchosProperties.Auth config;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public EmailCodeService(JdbcClient jdbc, CodeSender sender, UserAccounts accounts, SwitchosProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.accounts = accounts;
        this.config = properties.auth();
        this.clock = clock;
    }

    @Transactional
    public void requestCode(String rawEmail) {
        String email = UserAccounts.normalizeEmail(rawEmail);
        Instant now = clock.instant();
        int recent = jdbc.sql("select count(*) from email_code where email = ? and created_at > ?")
                .params(email, Timestamp.from(now.minus(config.codeWindow())))
                .query(Integer.class)
                .single();
        if (recent >= config.maxCodesPerWindow()) {
            throw new TooManyCodesException();
        }
        String code = "%06d".formatted(random.nextInt(1_000_000));
        jdbc.sql("insert into email_code (email, code_hash, expires_at, created_at) values (?, ?, ?, ?)")
                .params(email, hash(email, code), Timestamp.from(now.plus(config.codeTtl())), Timestamp.from(now))
                .update();
        sender.send(email, code);
    }

    @Transactional(noRollbackFor = InvalidCodeException.class)
    public AppUser verify(String rawEmail, String code) {
        return accounts.findOrCreateByEmail(consume(rawEmail, code));
    }

    @Transactional(noRollbackFor = InvalidCodeException.class)
    public String consume(String rawEmail, String code) {
        String email = UserAccounts.normalizeEmail(rawEmail);
        Instant now = clock.instant();
        var latest = jdbc.sql("""
                        select id, code_hash, attempts from email_code
                        where email = ? and consumed_at is null and expires_at > ?
                        order by created_at desc limit 1 for update
                        """)
                .params(email, Timestamp.from(now))
                .query((rs, n) -> new StoredCode(rs.getLong("id"), rs.getString("code_hash"), rs.getInt("attempts")))
                .optional()
                .orElseThrow(InvalidCodeException::new);
        if (latest.attempts() >= config.maxAttempts()) {
            throw new InvalidCodeException();
        }
        boolean matches = code != null && MessageDigest.isEqual(
                latest.codeHash().getBytes(StandardCharsets.US_ASCII),
                hash(email, code.trim()).getBytes(StandardCharsets.US_ASCII));
        if (!matches) {
            jdbc.sql("update email_code set attempts = attempts + 1 where id = ?").param(latest.id()).update();
            throw new InvalidCodeException();
        }
        jdbc.sql("update email_code set consumed_at = ? where email = ? and consumed_at is null")
                .params(Timestamp.from(now), email)
                .update();
        return email;
    }

    private String hash(String email, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(config.codePepper().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((email + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private record StoredCode(long id, String codeHash, int attempts) {
    }
}
