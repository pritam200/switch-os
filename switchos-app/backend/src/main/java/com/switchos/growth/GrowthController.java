package com.switchos.growth;

import com.switchos.auth.SwitchosPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1")
public class GrowthController {

    private final ReferralService referrals;
    private final JdbcClient jdbc;
    private final JsonMapper json;

    public GrowthController(ReferralService referrals, JdbcClient jdbc, JsonMapper json) {
        this.referrals = referrals;
        this.jdbc = jdbc;
        this.json = json;
    }

    @GetMapping("/referrals")
    public ReferralService.Summary referrals(@AuthenticationPrincipal SwitchosPrincipal me) {
        return referrals.summary(me.userId());
    }

    public record InterviewReportRequest(
            @NotBlank @Size(max = 64) String company,
            @NotBlank @Size(max = 80) String role,
            LocalDate interviewDate,
            @Size(max = 10) List<@Size(max = 500) String> rounds,
            @Size(max = 20) List<@Size(max = 64) String> topics,
            @AssertTrue boolean consent,
            @AssertTrue boolean ndaConfirmed) {
    }

    @PostMapping(path = "/interview-reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void interviewReport(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody InterviewReportRequest body) {
        jdbc.sql("""
                        insert into interview_report (user_id, company_slug, role, interview_date, rounds, topic_tags, consent, nda_confirmed)
                        values (?, ?, ?, ?, ?::jsonb, ?, true, true)
                        """)
                .params(me.userId(), body.company().trim().toLowerCase(), body.role().trim(),
                        body.interviewDate() == null ? null : java.sql.Date.valueOf(body.interviewDate()),
                        json.writeValueAsString(body.rounds() == null ? List.of() : body.rounds()),
                        (body.topics() == null ? List.<String>of() : body.topics()).toArray(String[]::new))
                .update();
    }

    public record OfferStoryRequest(
            @NotBlank @Pattern(regexp = "service|product|gcc|startup") String companyType,
            @NotBlank @Pattern(regexp = "private|anonymous|first_name|full_name") String consentLevel,
            @NotBlank @Size(max = 4000) String body) {
    }

    @PostMapping(path = "/offer-stories", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void offerStory(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody OfferStoryRequest body) {
        jdbc.sql("insert into offer_story (user_id, company_type, consent_level, body) values (?, ?, ?, ?)")
                .params(me.userId(), body.companyType(), body.consentLevel(), body.body().trim()).update();
    }

    public record PublicStory(String companyType, String body, String createdAt) {
    }

    @GetMapping("/public/offer-stories")
    public List<PublicStory> stories() {
        return jdbc.sql("""
                        select company_type, body, to_char(created_at, 'YYYY-MM') from offer_story
                        where approved and consent_level <> 'private' order by created_at desc limit 20
                        """)
                .query((rs, n) -> new PublicStory(rs.getString(1), rs.getString(2), rs.getString(3))).list();
    }

}
