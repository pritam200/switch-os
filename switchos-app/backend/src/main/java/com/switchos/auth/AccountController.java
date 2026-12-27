package com.switchos.auth;

import com.switchos.common.ApiProblem;
import com.switchos.user.AppUser;
import com.switchos.user.AppUserRepository;
import com.switchos.user.UserAccounts;
import com.switchos.web.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
public class AccountController {

    private final AppUserRepository users;
    private final UserAccounts accounts;
    private final Passwords passwords;
    private final SessionLogin sessionLogin;
    private final RateLimiter limiter;
    private final Clock clock;

    public AccountController(AppUserRepository users, UserAccounts accounts, Passwords passwords, SessionLogin sessionLogin,
                             RateLimiter limiter, Clock clock) {
        this.users = users;
        this.accounts = accounts;
        this.passwords = passwords;
        this.sessionLogin = sessionLogin;
        this.limiter = limiter;
        this.clock = clock;
    }

    public record Account(String name, String email, boolean hasPassword) {
    }

    public record ProfileInput(@NotBlank @Size(max = 80) String name) {
    }

    public record PasswordChange(@Size(max = 128) String currentPassword, @NotBlank @Size(max = 128) String newPassword) {
    }

    @GetMapping("/account")
    public Account account(@AuthenticationPrincipal SwitchosPrincipal me) {
        return view(load(me));
    }

    @PutMapping(path = "/profile", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    public Account profile(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody ProfileInput body) {
        AppUser user = load(me);
        user.rename(body.name().trim());
        return view(users.save(user));
    }

    @PutMapping(path = "/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Account password(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody PasswordChange body, HttpServletRequest request) {
        limiter.check("password-change", me.userId().toString(), 8, Duration.ofMinutes(15));
        AppUser user = load(me);
        if (user.hasPassword() && !passwords.matches(body.currentPassword(), user.getPasswordHash())) {
            throw new ApiProblem(HttpStatus.BAD_REQUEST, "Your current password isn't right.");
        }
        passwords.validate(body.newPassword(), user.getEmail());
        AppUser saved = accounts.setPassword(user, passwords.hash(body.newPassword()), clock.instant());
        sessionLogin.endOtherSessions(user.getId(), request);
        return view(saved);
    }

    private AppUser load(SwitchosPrincipal me) {
        return users.findLive(me.userId()).orElseThrow(() -> ApiProblem.notFound("Account"));
    }

    private static Account view(AppUser user) {
        return new Account(user.getName(), user.getEmail(), user.hasPassword());
    }
}
