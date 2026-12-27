package com.switchos.admin;

import com.switchos.common.ApiProblem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final JdbcClient jdbc;

    public AdminController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record AdminStats(int users, int signupsLast7Days, int trialing, int active, int pastDue, int tasksDoneLast7Days,
                        int pendingInterviewReports, int pendingOfferStories, Map<String, Integer> waitlistByTrack) {
    }

    @GetMapping("/stats")
    public AdminStats stats() {
        Map<String, Integer> waitlist = new java.util.LinkedHashMap<>();
        jdbc.sql("select track_slug, count(*) from waitlist group by track_slug order by 2 desc")
                .query((rs, n) -> waitlist.put(rs.getString(1), rs.getInt(2))).list();
        return new AdminStats(
                count("select count(*) from app_user"),
                count("select count(*) from app_user where created_at > now() - interval '7 days'"),
                count("select count(*) from subscription where status = 'trialing'"),
                count("select count(*) from subscription where status = 'active'"),
                count("select count(*) from subscription where status = 'past_due'"),
                count("select count(*) from scheduled_task where status = 'done' and updated_at > now() - interval '7 days'"),
                count("select count(*) from interview_report where moderation_status = 'pending'"),
                count("select count(*) from offer_story where not approved and consent_level <> 'private'"),
                waitlist);
    }

    public record InterviewReport(String id, String company, String role, String interviewDate, String rounds, List<String> topics,
                                  String status, String createdAt) {
    }

    @GetMapping("/interview-reports")
    public List<InterviewReport> interviewReports() {
        return jdbc.sql("""
                        select id::text, company_slug, role, interview_date::text, rounds::text, topic_tags, moderation_status,
                               to_char(created_at, 'YYYY-MM-DD') from interview_report
                        where moderation_status = 'pending' order by created_at limit 100
                        """)
                .query((rs, n) -> new InterviewReport(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                        List.of((String[]) rs.getArray(6).getArray()), rs.getString(7), rs.getString(8)))
                .list();
    }

    public record Moderation(@NotBlank @Pattern(regexp = "approved|rejected") String status) {
    }

    @PostMapping(path = "/interview-reports/{id}/moderate", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moderate(@PathVariable UUID id, @Valid @RequestBody Moderation body) {
        if (jdbc.sql("update interview_report set moderation_status = ? where id = ?").params(body.status(), id).update() == 0) {
            throw ApiProblem.notFound("Interview report");
        }
    }

    public record OfferStory(String id, String companyType, String consentLevel, String body, String createdAt) {
    }

    @GetMapping("/offer-stories")
    public List<OfferStory> offerStories() {
        return jdbc.sql("""
                        select id::text, company_type, consent_level, body, to_char(created_at, 'YYYY-MM-DD') from offer_story
                        where not approved and consent_level <> 'private' order by created_at limit 100
                        """)
                .query((rs, n) -> new OfferStory(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5)))
                .list();
    }

    public record Approval(boolean approved) {
    }

    @PostMapping(path = "/offer-stories/{id}/approve", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@PathVariable UUID id, @RequestBody Approval body) {
        int n = body.approved()
                ? jdbc.sql("update offer_story set approved = true where id = ?").param(id).update()
                : jdbc.sql("delete from offer_story where id = ?").param(id).update();
        if (n == 0) {
            throw ApiProblem.notFound("Offer story");
        }
    }

    public record Release(long id, String gitCommit, String status, String summary, String publishedAt) {
    }

    @GetMapping("/releases")
    public List<Release> releases() {
        return jdbc.sql("select id, git_commit, status, summary::text, to_char(published_at, 'YYYY-MM-DD HH24:MI') from content_release order by id desc limit 50")
                .query((rs, n) -> new Release(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5))).list();
    }

    private int count(String sql) {
        return jdbc.sql(sql).query(Integer.class).single();
    }
}
