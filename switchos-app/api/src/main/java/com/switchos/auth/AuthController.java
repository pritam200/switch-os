package com.switchos.auth;

import com.switchos.growth.ReferralService;
import com.switchos.user.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final EmailCodeService codes;
    private final SessionLogin sessionLogin;

    private final ReferralService referrals;

    public AuthController(EmailCodeService codes, SessionLogin sessionLogin, ReferralService referrals) {
        this.referrals = referrals;
        this.codes = codes;
        this.sessionLogin = sessionLogin;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping(path = "/email-code", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestCode(@Valid @RequestBody CodeRequest body) {
        codes.requestCode(body.email());
    }

    @PostMapping(path = "/email-code/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SessionUser verify(@Valid @RequestBody VerifyRequest body, HttpServletRequest request, HttpServletResponse response) {
        AppUser user = codes.verify(body.email(), body.code());
        SwitchosPrincipal principal = sessionLogin.signIn(user, request, response);
        referrals.attribute(user.getId(), body.ref());
        return new SessionUser(principal.userId().toString(), principal.email(), user.getName(), principal.admin());
    }

    public record CsrfResponse(String headerName, String token) {
    }

    public record CodeRequest(@NotBlank @Email @Size(max = 254) String email) {
    }

    public record VerifyRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Pattern(regexp = "\\s*\\d{6}\\s*") String code,
                                @Size(max = 16) String ref) {
    }

    public record SessionUser(String id, String email, String name, boolean admin) {
    }
}
