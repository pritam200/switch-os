package com.switchos.auth;

import com.switchos.common.ApiProblem;
import com.switchos.user.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private static final List<String> EXPORT_TABLES = List.of("onboarding", "skill_report", "plan", "scheduled_task", "checkpoint_attempt",
            "user_resource", "xp_event", "user_badge", "subscription", "referral_link", "notification_pref", "offer_story", "sprint",
            "reminder_log", "practice_progress", "practice_event", "note", "resource_progress");

    private final AppUserRepository users;
    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final com.switchos.billing.BillingService billing;

    public MeController(AppUserRepository users, JdbcClient jdbc, JsonMapper json, com.switchos.billing.BillingService billing) {
        this.users = users;
        this.jdbc = jdbc;
        this.json = json;
        this.billing = billing;
    }

    public record NotificationPrefs(boolean emailReminders) {
    }

    @GetMapping("/notifications")
    public NotificationPrefs notifications(@AuthenticationPrincipal SwitchosPrincipal principal) {
        return new NotificationPrefs(jdbc.sql("select enabled from notification_pref where user_id = ? and channel = 'email'")
                .param(principal.userId()).query(Boolean.class).optional().orElse(true));
    }

    @org.springframework.web.bind.annotation.PutMapping(path = "/notifications", consumes = MediaType.APPLICATION_JSON_VALUE)
    public NotificationPrefs setNotifications(@AuthenticationPrincipal SwitchosPrincipal principal, @RequestBody NotificationPrefs body) {
        jdbc.sql("""
                        insert into notification_pref (user_id, channel, enabled) values (?, 'email', ?)
                        on conflict (user_id, channel) do update set enabled = excluded.enabled
                        """)
                .params(principal.userId(), body.emailReminders()).update();
        return body;
    }

    @GetMapping
    public AuthController.SessionUser me(@AuthenticationPrincipal SwitchosPrincipal principal) {
        return users.findLive(principal.userId())
                .map(u -> new AuthController.SessionUser(u.getId().toString(), u.getEmail(), u.getName(), u.isAdmin()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export(@AuthenticationPrincipal SwitchosPrincipal principal) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("account", jdbc.sql("select id, email, name, created_at from app_user where id = ?").param(principal.userId())
                .query().listOfRows());
        for (String table : EXPORT_TABLES) {
            out.put(table, jdbc.sql("select to_jsonb(t) - 'user_id' as row from " + table + " t where user_id = ?")
                    .param(principal.userId()).query(String.class).list().stream().map(json::readTree).toList());
        }
        out.put("interview_report", jdbc.sql("select to_jsonb(t) - 'user_id' from interview_report t where user_id = ?")
                .param(principal.userId()).query(String.class).list().stream().map(json::readTree).toList());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"switchos-export.json\"")
                .body(out);
    }

    public record DeleteRequest(String confirm) {
    }

    @DeleteMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@AuthenticationPrincipal SwitchosPrincipal principal, @RequestBody DeleteRequest body, HttpServletRequest request) {
        if (body == null || !"DELETE".equals(body.confirm())) {
            throw ApiProblem.badRequest("Type DELETE to confirm");
        }
        billing.cancel(principal.userId(), true);
        jdbc.sql("delete from app_user where id = ?").param(principal.userId()).update();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

}
