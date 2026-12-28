package com.switchos.experience;

import com.switchos.auth.SwitchosPrincipal;
import com.switchos.common.ApiProblem;
import com.switchos.content.ContentRepository;
import com.switchos.web.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@RestController
public class ExperienceController {

    private static final int PAGE_SIZE = 30;
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ContentRepository content;
    private final RateLimiter limiter;
    private final Clock clock;

    public ExperienceController(JdbcClient jdbc, JsonMapper json, ContentRepository content, RateLimiter limiter, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.content = content;
        this.limiter = limiter;
        this.clock = clock;
    }

    public record Experience(String id, String kind, String company, String role, String track, String interviewed,
                             String dateBasis, String outcome, Integer experienceYears, List<String> rounds, List<String> topics,
                             List<String> questions, String body, String source, String url, String author, boolean mine,
                             String postedOn) {
    }

    public record CompanyCount(String name, int count) {
    }

    public record ExperiencePage(List<Experience> items, int total, int page, int pageSize, List<CompanyCount> companies) {
    }

    @GetMapping("/api/v1/experiences")
    public ExperiencePage list(@AuthenticationPrincipal SwitchosPrincipal me,
                               @RequestParam(required = false) String company,
                               @RequestParam(required = false) String track,
                               @RequestParam(required = false) String outcome,
                               @RequestParam(required = false) String from,
                               @RequestParam(required = false) String to,
                               @RequestParam(required = false) String q,
                               @RequestParam(required = false) String kind,
                               @RequestParam(defaultValue = "0") int page) {
        long release = content.latestRelease();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("release", release);
        params.put("me", me.userId());
        List<String> where = new ArrayList<>();
        if (notBlank(company)) {
            where.add("lower(company) = lower(:company)");
            params.put("company", company.trim());
        }
        if (notBlank(track)) {
            where.add("track_slug = :track");
            params.put("track", track);
        }
        if (notBlank(outcome)) {
            where.add("outcome = :outcome");
            params.put("outcome", outcome);
        }
        if (notBlank(from)) {
            where.add("interviewed_month >= :from");
            params.put("from", java.sql.Date.valueOf(month(from, "from").atDay(1)));
        }
        if (notBlank(to)) {
            where.add("interviewed_month <= :to");
            params.put("to", java.sql.Date.valueOf(month(to, "to").atDay(1)));
        }
        if (notBlank(q)) {
            where.add("(company || ' ' || role || ' ' || topics::text || ' ' || rounds::text || ' ' || questions::text || ' ' || coalesce(body, '')) ilike :q");
            params.put("q", "%" + q.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if ("linked".equals(kind) || "member".equals(kind)) {
            where.add("kind = :kind");
            params.put("kind", kind);
        } else if ("mine".equals(kind)) {
            where.add("mine");
        }
        String filter = where.isEmpty() ? "" : " where " + String.join(" and ", where);
        int safePage = Math.max(0, Math.min(page, 1000));
        params.put("limit", PAGE_SIZE);
        params.put("offset", safePage * PAGE_SIZE);

        List<Experience> items = jdbc.sql(ALL + "select * from all_exp" + filter
                        + " order by interviewed_month desc, created_at desc nulls last, id limit :limit offset :offset")
                .params(params).query(this::map).list();
        int total = jdbc.sql(ALL + "select count(*) from all_exp" + filter).params(params).query(Integer.class).single();
        List<CompanyCount> companies = jdbc.sql(ALL + """
                        select min(company), count(*) from all_exp group by lower(company) order by count(*) desc, min(company)
                        """)
                .param("release", release).param("me", me.userId())
                .query((rs, n) -> new CompanyCount(rs.getString(1), rs.getInt(2))).list();
        return new ExperiencePage(items, total, safePage, PAGE_SIZE, companies);
    }

    private static final String ALL = """
            with all_exp as (
                select 'linked' as kind, l.id, l.company, l.role, l.track_slug, l.interviewed_month, l.date_basis, l.outcome,
                       l.experience_years, l.rounds, l.topics, '[]'::jsonb as questions, l.summary as body, l.source, l.url,
                       null::text as author, false as mine, null::timestamptz as created_at
                from linked_experience l where l.release_id = :release
                union all
                select 'member', e.id::text, e.company, e.role, e.track_slug, e.interviewed_month, 'interviewed', e.outcome,
                       e.experience_years, e.rounds, e.topics, e.questions, e.tips, null, null,
                       case when e.anonymous then null else nullif(split_part(coalesce(u.name, ''), ' ', 1), '') end,
                       e.user_id = :me, e.created_at
                from interview_experience e join app_user u on u.id = e.user_id
                where not e.hidden and u.deleted_at is null
            )
            """;

    private Experience map(ResultSet rs, int n) throws SQLException {
        LocalDate month = rs.getDate("interviewed_month").toLocalDate();
        java.sql.Timestamp created = rs.getTimestamp("created_at");
        Integer years = rs.getObject("experience_years") == null ? null : rs.getInt("experience_years");
        return new Experience(rs.getString("id"), rs.getString("kind"), rs.getString("company"), rs.getString("role"),
                rs.getString("track_slug"), YearMonth.from(month).toString(), rs.getString("date_basis"), rs.getString("outcome"),
                years, strings(rs.getString("rounds")), strings(rs.getString("topics")), strings(rs.getString("questions")),
                rs.getString("body"), rs.getString("source"), rs.getString("url"), rs.getString("author"), rs.getBoolean("mine"),
                created == null ? null : created.toInstant().atZone(IST).toLocalDate().toString());
    }

    private List<String> strings(String raw) {
        return raw == null ? List.of() : json.readValue(raw, STRINGS);
    }

    public record ShareRequest(
            @NotBlank @Size(max = 64) String company,
            @NotBlank @Size(max = 80) String role,
            @Pattern(regexp = "java-backend|frontend|devops-sre|sdet|fresher-sde") String track,
            @NotBlank @Pattern(regexp = "20\\d{2}-(0[1-9]|1[0-2])") String interviewed,
            @NotBlank @Pattern(regexp = "offer|rejected|pending|unknown") String outcome,
            @Min(0) @Max(40) Integer experienceYears,
            @Size(max = 10) List<@NotBlank @Size(max = 160) String> rounds,
            @Size(max = 12) List<@NotBlank @Size(max = 40) String> topics,
            @NotNull @Size(min = 1, max = 30) List<@NotBlank @Size(max = 600) String> questions,
            @Size(max = 4000) String tips,
            boolean anonymous,
            @AssertTrue boolean ndaConfirmed) {
    }

    public record Created(String id) {
    }

    @PostMapping(path = "/api/v1/experiences", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Created share(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody ShareRequest body) {
        YearMonth month = YearMonth.parse(body.interviewed());
        YearMonth now = YearMonth.now(clock.withZone(IST));
        if (month.isAfter(now) || month.isBefore(now.minusYears(5))) {
            throw ApiProblem.badRequest("Pick the month of the interview, within the last 5 years");
        }
        limiter.check("experience-share", me.userId().toString(), 5, Duration.ofDays(1));
        String tips = body.tips() == null || body.tips().isBlank() ? null : body.tips().trim();
        UUID id = jdbc.sql("""
                        insert into interview_experience (user_id, company, role, track_slug, interviewed_month, outcome,
                                                          experience_years, rounds, topics, questions, tips, anonymous)
                        values (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, ?) returning id
                        """)
                .params(me.userId(), body.company().trim(), body.role().trim(), body.track(), java.sql.Date.valueOf(month.atDay(1)),
                        body.outcome(), body.experienceYears(), json.writeValueAsString(trimmed(body.rounds())),
                        json.writeValueAsString(trimmed(body.topics())), json.writeValueAsString(trimmed(body.questions())),
                        tips, body.anonymous())
                .query(UUID.class).single();
        return new Created(id.toString());
    }

    @DeleteMapping("/api/v1/experiences/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable UUID id) {
        if (jdbc.sql("delete from interview_experience where id = ? and user_id = ?").params(id, me.userId()).update() == 0) {
            throw ApiProblem.notFound("Interview experience");
        }
    }

    public record AdminExperience(String id, String company, String role, String interviewed, List<String> questions, String tips,
                                  boolean hidden, String createdAt) {
    }

    @GetMapping("/api/v1/admin/experiences")
    public List<AdminExperience> recent() {
        return jdbc.sql("""
                        select id::text, company, role, to_char(interviewed_month, 'YYYY-MM'), questions::text, tips, hidden,
                               to_char(created_at, 'YYYY-MM-DD') from interview_experience order by created_at desc limit 100
                        """)
                .query((rs, n) -> new AdminExperience(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        strings(rs.getString(5)), rs.getString(6), rs.getBoolean(7), rs.getString(8)))
                .list();
    }

    public record Visibility(boolean hidden) {
    }

    @PostMapping(path = "/api/v1/admin/experiences/{id}/visibility", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(@PathVariable UUID id, @RequestBody Visibility body) {
        if (jdbc.sql("update interview_experience set hidden = ? where id = ?").params(body.hidden(), id).update() == 0) {
            throw ApiProblem.notFound("Interview experience");
        }
    }

    private static List<String> trimmed(List<String> values) {
        return values == null ? List.of() : values.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static YearMonth month(String value, String name) {
        try {
            return YearMonth.parse(value);
        } catch (java.time.format.DateTimeParseException e) {
            throw ApiProblem.badRequest(name + " must be YYYY-MM");
        }
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
