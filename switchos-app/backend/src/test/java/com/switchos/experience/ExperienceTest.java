package com.switchos.experience;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.content.ContentLoader;
import com.switchos.content.ContentReader;
import com.switchos.support.Browser;
import com.switchos.support.MutableClock;
import com.switchos.support.RecordingCodeSender;
import com.switchos.support.TestInfrastructure;
import com.switchos.web.RateLimiter;
import java.nio.file.Path;
import java.time.Duration;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestInfrastructure.class)
class ExperienceTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    RecordingCodeSender codes;
    @Autowired
    MutableClock clock;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    DataSource dataSource;
    @Autowired
    RateLimiter limiter;
    @Autowired
    JsonMapper json;

    @BeforeEach
    void setUp() {
        clock.reset();
        limiter.clear();
        jdbc.sql("delete from email_code").update();
        jdbc.sql("delete from app_user").update();
        boolean fixtureIsLatest = jdbc.sql("""
                        select exists (select 1 from linked_experience where release_id = (select max(id) from content_release)
                        and id = 'acme-sde2-2025-03')
                        """)
                .query(Boolean.class).single();
        if (!fixtureIsLatest) {
            var read = new ContentReader().read(Path.of("src/test/resources/content-fixture"));
            new ContentLoader(dataSource).load(read.bundle(), read.issues(), "fixture");
        }
    }

    @Test
    void linkedExperiencesShowWithSourceAndFilterByCompanyAndDate() throws Exception {
        Browser me = signIn("asha@example.com");
        JsonNode all = read(me.get("/api/v1/experiences"));
        assertThat(all.path("total").asInt()).isEqualTo(2);
        JsonNode first = all.path("items").get(0);
        assertThat(first.path("company").asString()).isEqualTo("Acme");
        assertThat(first.path("kind").asString()).isEqualTo("linked");
        assertThat(first.path("url").asString()).isEqualTo("https://example.com/acme-sde2");
        assertThat(first.path("interviewed").asString()).isEqualTo("2025-03");
        assertThat(all.path("companies").toString()).contains("Acme").contains("Globex");

        assertThat(read(me.get("/api/v1/experiences?company=globex")).path("total").asInt()).isEqualTo(1);
        assertThat(read(me.get("/api/v1/experiences?from=2025-01")).path("total").asInt()).isEqualTo(1);
        assertThat(read(me.get("/api/v1/experiences?to=2024-12")).path("items").get(0).path("company").asString()).isEqualTo("Globex");
        assertThat(read(me.get("/api/v1/experiences?q=limiter")).path("total").asInt()).isEqualTo(1);
        assertThat(me.get("/api/v1/experiences?from=March").getStatus()).isEqualTo(400);
    }

    @Test
    void memberSharesQuestionsOthersSeeThemAnonymouslyAndOnlyTheAuthorCanDelete() throws Exception {
        Browser asha = signIn("asha@example.com");
        MockHttpServletResponse created = asha.postJson("/api/v1/experiences", share("Initech", true));
        assertThat(created.getStatus()).isEqualTo(201);
        String id = read(created).path("id").asString();

        Browser ravi = signIn("ravi@example.com");
        JsonNode seen = read(ravi.get("/api/v1/experiences?company=initech")).path("items").get(0);
        assertThat(seen.path("kind").asString()).isEqualTo("member");
        assertThat(seen.path("questions").get(0).asString()).isEqualTo("Design a URL shortener");
        assertThat(seen.path("author").isNull()).isTrue();
        assertThat(seen.path("mine").asBoolean()).isFalse();
        assertThat(seen.toString()).doesNotContain("asha@example.com");
        assertThat(read(ravi.get("/api/v1/experiences?q=shortener")).path("total").asInt()).isEqualTo(1);

        assertThat(read(asha.get("/api/v1/experiences?kind=mine")).path("items").get(0).path("mine").asBoolean()).isTrue();
        assertThat(ravi.delete("/api/v1/experiences/" + id).getStatus()).isEqualTo(404);
        assertThat(asha.delete("/api/v1/experiences/" + id).getStatus()).isEqualTo(204);
        assertThat(read(ravi.get("/api/v1/experiences?company=initech")).path("total").asInt()).isZero();
    }

    @Test
    void namedPostsShowFirstNameOnly() throws Exception {
        Browser asha = signIn("asha@example.com");
        jdbc.sql("update app_user set name = 'Asha Rao' where email = 'asha@example.com'").update();
        asha.postJson("/api/v1/experiences", share("Initech", false));
        JsonNode seen = read(signIn("ravi@example.com").get("/api/v1/experiences?company=Initech")).path("items").get(0);
        assertThat(seen.path("author").asString()).isEqualTo("Asha");
        assertThat(seen.toString()).doesNotContain("Rao");
    }

    @Test
    void refusesPostsWithoutNdaConfirmationOrWithAFutureMonth() throws Exception {
        Browser asha = signIn("asha@example.com");
        assertThat(asha.postJson("/api/v1/experiences", share("Initech", true).replace("\"ndaConfirmed\":true", "\"ndaConfirmed\":false"))
                .getStatus()).isEqualTo(400);
        assertThat(asha.postJson("/api/v1/experiences", share("Initech", true).replace("2025-11", "2099-01")).getStatus()).isEqualTo(400);
        assertThat(asha.postJson("/api/v1/experiences", share("Initech", true).replace("[\"Design a URL shortener\"]", "[]"))
                .getStatus()).isEqualTo(400);
    }

    @Test
    void adminCanHideAPost() throws Exception {
        Browser asha = signIn("asha@example.com");
        String id = read(asha.postJson("/api/v1/experiences", share("Initech", true))).path("id").asString();
        assertThat(asha.postJson("/api/v1/admin/experiences/" + id + "/visibility", "{\"hidden\":true}").getStatus()).isEqualTo(403);

        signIn("admin@example.com");
        jdbc.sql("update app_user set role = 'admin' where email = 'admin@example.com'").update();
        Browser admin = signIn("admin@example.com");
        assertThat(admin.postJson("/api/v1/admin/experiences/" + id + "/visibility", "{\"hidden\":true}").getStatus()).isEqualTo(204);
        assertThat(read(asha.get("/api/v1/experiences?company=initech")).path("total").asInt()).isZero();
    }

    private static String share(String company, boolean anonymous) {
        return """
                {"company":"%s","role":"SDE 2","track":"java-backend","interviewed":"2025-11","outcome":"offer",
                 "experienceYears":4,"rounds":["DSA","System design"],"topics":["system design"],
                 "questions":["Design a URL shortener"],"tips":"Practise out loud.","anonymous":%s,"ndaConfirmed":true}
                """.formatted(company, anonymous);
    }

    private JsonNode read(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).as(response.getContentAsString()).isLessThan(300);
        return json.readTree(response.getContentAsString());
    }

    private Browser signIn(String email) throws Exception {
        Browser b = new Browser(mvc);
        b.get("/api/v1/auth/csrf");
        assertThat(b.postJson("/api/v1/auth/email-code", "{\"email\":\"" + email + "\"}").getStatus()).isEqualTo(202);
        assertThat(b.postJson("/api/v1/auth/email-code/verify",
                "{\"email\":\"" + email + "\",\"code\":\"" + codes.lastCodeFor(email) + "\"}").getStatus()).isEqualTo(200);
        b.get("/api/v1/auth/csrf");
        clock.advance(Duration.ofMinutes(16));
        return b;
    }
}
