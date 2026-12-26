package com.switchos.user;

import java.util.Locale;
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
