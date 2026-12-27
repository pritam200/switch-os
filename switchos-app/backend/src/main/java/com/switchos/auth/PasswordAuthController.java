package com.switchos.auth;

import com.switchos.auth.AuthController.SessionUser;
import com.switchos.common.ApiProblem;
import com.switchos.growth.ReferralService;
import com.switchos.user.AppUser;
import com.switchos.user.UserAccounts;
import com.switchos.web.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class PasswordAuthController {

    static final String WRONG_LOGIN = "That email and password don't match. If you signed up with a code or Google, use Forgot password to set one.";

    private final EmailCodeService codes;
    private final UserAccounts accounts;
    private final Passwords passwords;
    private final SessionLogin sessionLogin;
    private final ReferralService referrals;
    private final RateLimiter limiter;
    private final Clock clock;

    public PasswordAuthController(EmailCodeService codes, UserAccounts accounts, Passwords passwords, SessionLogin sessionLogin,
                                  ReferralService referrals, RateLimiter limiter, Clock clock) {
        this.codes = codes;
        this.accounts = accounts;
        this.passwords = passwords;
        this.sessionLogin = sessionLogin;
        this.referrals = referrals;
        this.limiter = limiter;
        this.clock = clock;
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
        limiter.check("register", request.getRemoteAddr(), 10, Duration.ofMinutes(15));
        passwords.validate(body.password(), body.email());
        if (accounts.findLive(body.email()).filter(AppUser::hasPassword).isPresent()) {
            throw ApiProblem.conflict("An account with this email already exists. Sign in, or use Forgot password.");
        }
        codes.requestCode(body.email());
    }

    @PostMapping(path = "/register/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SessionUser verifyRegistration(@Valid @RequestBody VerifyRegistrationRequest body, HttpServletRequest request,
                                          HttpServletResponse response) {
        passwords.validate(body.password(), body.email());
        String email = codes.consume(body.email(), body.code());
        AppUser user = accounts.register(email, body.name().trim(), passwords.hash(body.password()), clock.instant());
        referrals.attribute(user.getId(), body.ref());
        return signIn(user, request, response);
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SessionUser login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        String email = UserAccounts.normalizeEmail(body.email());
        limiter.check("login-ip", request.getRemoteAddr(), 30, Duration.ofMinutes(15));
        limiter.check("login-email", email, 8, Duration.ofMinutes(15));
        Optional<AppUser> user = accounts.findLive(email);
        boolean ok = passwords.matches(body.password(), user.map(AppUser::getPasswordHash).orElse(null));
        if (!ok) {
            throw new ApiProblem(HttpStatus.UNAUTHORIZED, WRONG_LOGIN);
        }
        return signIn(user.get(), request, response);
    }

    @PostMapping(path = "/password/forgot", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgot(@Valid @RequestBody ForgotRequest body, HttpServletRequest request) {
        limiter.check("forgot", request.getRemoteAddr(), 10, Duration.ofMinutes(15));
        if (accounts.findLive(body.email()).isPresent()) {
            codes.requestCode(body.email());
        }
    }

    @PostMapping(path = "/password/reset", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SessionUser reset(@Valid @RequestBody ResetRequest body, HttpServletRequest request, HttpServletResponse response) {
        passwords.validate(body.password(), body.email());
        String email = codes.consume(body.email(), body.code());
        AppUser user = accounts.findLive(email).orElseThrow(InvalidCodeException::new);
        accounts.setPassword(user, passwords.hash(body.password()), clock.instant());
        SessionUser signedIn = signIn(user, request, response);
        sessionLogin.endOtherSessions(user.getId(), request);
        return signedIn;
    }

    private SessionUser signIn(AppUser user, HttpServletRequest request, HttpServletResponse response) {
        SwitchosPrincipal principal = sessionLogin.signIn(user, request, response);
        return new SessionUser(principal.userId().toString(), principal.email(), user.getName(), principal.admin());
    }

    public record RegisterRequest(@NotBlank @Size(max = 80) String name, @NotBlank @Email @Size(max = 254) String email,
                                  @NotBlank @Size(max = 128) String password) {
    }

    public record VerifyRegistrationRequest(@NotBlank @Size(max = 80) String name, @NotBlank @Email @Size(max = 254) String email,
                                            @NotBlank @Size(max = 128) String password,
                                            @NotBlank @Pattern(regexp = "\\s*\\d{6}\\s*") String code, @Size(max = 16) String ref) {
    }

    public record LoginRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 128) String password) {
    }

    public record ForgotRequest(@NotBlank @Email @Size(max = 254) String email) {
    }

    public record ResetRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 128) String password,
                               @NotBlank @Pattern(regexp = "\\s*\\d{6}\\s*") String code) {
    }
}
