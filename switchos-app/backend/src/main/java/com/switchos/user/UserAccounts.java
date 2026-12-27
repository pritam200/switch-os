package com.switchos.user;

import com.switchos.common.ApiProblem;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAccounts {

    private final AppUserRepository users;

    public UserAccounts(AppUserRepository users) {
        this.users = users;
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public AppUser findOrCreateByEmail(String email) {
        String normalized = normalizeEmail(email);
        return users.findLiveByEmail(normalized).orElseGet(() -> users.save(AppUser.viaEmail(normalized)));
    }

    public Optional<AppUser> findLive(String email) {
        return users.findLiveByEmail(normalizeEmail(email));
    }

    @Transactional
    public AppUser register(String email, String name, String passwordHash, Instant now) {
        String normalized = normalizeEmail(email);
        AppUser user = users.findLiveByEmail(normalized).orElseGet(() -> users.save(AppUser.viaEmail(normalized)));
        if (user.hasPassword()) {
            throw ApiProblem.conflict("An account with this email already exists. Sign in, or use Forgot password.");
        }
        user.rename(name);
        user.setPassword(passwordHash, now);
        return users.save(user);
    }

    @Transactional
    public AppUser setPassword(AppUser user, String passwordHash, Instant now) {
        user.setPassword(passwordHash, now);
        return users.save(user);
    }

    @Transactional
    public AppUser findOrCreateByGoogle(String googleSub, String email, String name) {
        String normalized = normalizeEmail(email);
        return users.findLiveByGoogleSub(googleSub)
                .or(() -> users.findLiveByEmail(normalized).map(existing -> {
                    existing.linkGoogle(googleSub, name);
                    return existing;
                }))
                .orElseGet(() -> users.save(AppUser.viaGoogle(normalized, name, googleSub)));
    }
}
