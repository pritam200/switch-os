package com.switchos.growth;

import com.switchos.user.UserAccounts;
import com.switchos.web.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WaitlistController {

    private final JdbcClient jdbc;
    private final RateLimiter limiter;

    public WaitlistController(JdbcClient jdbc, RateLimiter limiter) {
        this.jdbc = jdbc;
        this.limiter = limiter;
    }

    public record WaitlistRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 64) String track) {
    }

    @PostMapping(path = "/api/v1/waitlist", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void join(@Valid @RequestBody WaitlistRequest body, HttpServletRequest request) {
        limiter.check("waitlist", request.getRemoteAddr(), 10, Duration.ofMinutes(10));
        jdbc.sql("insert into waitlist (email, track_slug) values (?, ?) on conflict do nothing")
                .params(UserAccounts.normalizeEmail(body.email()), body.track()).update();
    }
}
