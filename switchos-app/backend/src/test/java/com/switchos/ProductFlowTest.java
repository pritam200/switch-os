package com.switchos;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.billing.RazorpayGateway;
import com.switchos.content.ContentLoader;
import com.switchos.web.RateLimiter;
import com.switchos.content.ContentReader;
import com.switchos.content.ContentRepository;
import com.switchos.support.Browser;
import com.switchos.support.MutableClock;
import com.switchos.support.RecordingCodeSender;
import com.switchos.support.TestInfrastructure;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestInfrastructure.class, ProductFlowTest.FakeRazorpay.class})
class ProductFlowTest {

    static final String ONBOARDING = """
            {"track":"demo","years":4,"variant":"product","companyType":"product","weeklyHours":7,
             "ratings":{"dsa":1,"design":2},"jdText":"arrays and hashing, kafka",
             "schedule":{"mode":"windows","catchUpDay":"SUNDAY","windows":[
               {"day":"MONDAY","label":"Evening","start":"19:00","minutes":60},
               {"day":"TUESDAY","label":"Evening","start":"19:00","minutes":60},
               {"day":"WEDNESDAY","label":"Evening","start":"19:00","minutes":60},
               {"day":"THURSDAY","label":"Evening","start":"19:00","minutes":60},
               {"day":"FRIDAY","label":"Evening","start":"19:00","minutes":60},
               {"day":"SATURDAY","label":"Morning","start":"09:00","minutes":60},
               {"day":"SUNDAY","label":"Morning","start":"09:00","minutes":60}]}}
            """;

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeRazorpay {
        @Bean
        @Primary
        RazorpayGateway fakeRazorpayGateway() {
            return (planId, totalCount, userId) -> new RazorpayGateway.CreatedSubscription("sub_" + userId.toString().substring(0, 8), null);
        }
    }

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
    ContentRepository content;
    @Autowired
    JsonMapper json;
    @Autowired
    RateLimiter limiter;

    @BeforeEach
    void setUp() {
        clock.reset();
        limiter.clear();
        jdbc.sql("delete from email_code").update();
        jdbc.sql("delete from app_user").update();
        jdbc.sql("delete from waitlist").update();
        jdbc.sql("delete from payment_event").update();
        boolean demoIsLatest = jdbc.sql("select exists (select 1 from track where release_id = (select max(id) from content_release) and slug = 'demo')")
                .query(Boolean.class).single();
        if (!demoIsLatest) {
            var read = new ContentReader().read(Path.of("src/test/resources/content-fixture"));
            new ContentLoader(dataSource).load(read.bundle(), read.issues(), "fixture");
        }
    }

    @Test
    void fullJourneyFromOnboardingToSprint() throws Exception {
        Browser anon = anonymous();
        assertThat(anon.get("/api/v1/tracks").getContentAsString()).contains("\"demo\"");
        MockHttpServletResponse preview = anon.postJson("/api/v1/preview", ONBOARDING);
        assertThat(preview.getStatus()).isEqualTo(200);
        assertThat(read(preview).path("readinessPercent").asInt()).isBetween(0, 100);

        Browser me = signIn("asha@example.com", null);
        MockHttpServletResponse plan = me.putJson("/api/v1/onboarding", ONBOARDING);
        assertThat(plan.getStatus()).as(plan.getContentAsString()).isEqualTo(200);
        JsonNode planJson = read(plan);
        assertThat(planJson.path("versionNo").asInt()).isEqualTo(1);
        assertThat(planJson.path("topics").size()).isEqualTo(3);
        assertThat(planJson.path("topics").get(0).path("reason").asString()).isNotBlank();

        JsonNode today = read(me.get("/api/v1/today"));
        assertThat(today.path("date").asString()).isEqualTo("2027-01-04");
        assertThat(today.path("tasks").size()).isPositive();
        long taskId = today.path("tasks").get(0).path("id").asLong();

        JsonNode afterComplete = read(me.postJson("/api/v1/tasks/" + taskId + "/complete", "{}"));
        assertThat(afterComplete.path("xp").asInt()).isPositive();
        assertThat(afterComplete.path("streakDays").asInt()).isEqualTo(1);
        assertThat(afterComplete.path("badges").toString()).contains("first-task");
        assertThat(me.postJson("/api/v1/tasks/" + taskId + "/complete", "{}").getStatus()).isEqualTo(404);
        assertThat(read(me.postJson("/api/v1/tasks/" + taskId + "/undo", "{}")).path("xp").asInt()).isZero();
        me.postJson("/api/v1/tasks/" + taskId + "/complete", "{}");

        MockHttpServletResponse questions = me.get("/api/v1/checkpoints/arrays");
        assertThat(questions.getStatus()).isEqualTo(200);
        assertThat(questions.getContentAsString()).doesNotContain("answer").doesNotContain("explanation");
        JsonNode attempt = read(me.postJson("/api/v1/checkpoints/arrays/attempts", "{\"answers\":[0,1,2,3,0]}"));
        assertThat(attempt.path("score").asInt()).isEqualTo(5);
        assertThat(attempt.path("xpAwarded").asInt()).isEqualTo(30);
        assertThat(read(me.postJson("/api/v1/checkpoints/arrays/attempts", "{\"answers\":[0,1,2,3,0]}")).path("xpAwarded").asInt()).isZero();
        assertThat(me.postJson("/api/v1/checkpoints/arrays/attempts", "{\"answers\":[0]}").getStatus()).isEqualTo(400);

        JsonNode report = read(me.get("/api/v1/skill-report"));
        String reportId = report.path("id").asString();
        assertThat(anonymous().get("/api/v1/public/skill-reports/" + reportId).getStatus()).isEqualTo(404);
        me.postJson("/api/v1/skill-report/share", "{\"shared\":true}");
        MockHttpServletResponse publicReport = anonymous().get("/api/v1/public/skill-reports/" + reportId);
        assertThat(publicReport.getStatus()).isEqualTo(200);
        assertThat(publicReport.getContentAsString()).contains("Demo track").doesNotContain("asha");

        JsonNode afterPass = read(me.get("/api/v1/plan"));
        assertThat(afterPass.path("versionNo").asInt()).isEqualTo(2);
        assertPassedArraysStaysWithoutStudyTime(me, afterPass);
        assertThat(me.get("/api/v1/topics/arrays").getStatus()).isEqualTo(200);
        assertThat(me.get("/api/v1/topics/arrays/practice").getStatus()).isEqualTo(200);
        assertThat(read(me.postJson("/api/v1/plan/replan", "{}")).path("versionNo").asInt()).isEqualTo(3);
        assertThat(read(me.postJson("/api/v1/plan/undo", "{}")).path("versionNo").asInt()).isEqualTo(2);
        JsonNode undone = read(me.postJson("/api/v1/plan/undo", "{}"));
        assertThat(undone.path("versionNo").asInt()).isEqualTo(1);
        assertPassedArraysStaysWithoutStudyTime(me, undone);
        assertThat(me.postJson("/api/v1/plan/undo", "{}").getStatus()).isEqualTo(409);

        JsonNode suggestions = read(me.postJson("/api/v1/resources/preview", "{\"sections\":[\"Hashing and arrays deep dive\",\"Cooking pasta\"]}"));
        assertThat(suggestions.get(0).path("topicSlug").asString()).isEqualTo("arrays");
        assertThat(suggestions.get(1).path("topicSlug").isNull()).isTrue();
        assertThat(me.postJson("/api/v1/resources", "{\"title\":\"My notes\",\"url\":\"javascript:alert(1)\",\"sections\":[{\"section\":\"x\",\"topicSlug\":\"arrays\"}]}")
                .getStatus()).isEqualTo(400);
        MockHttpServletResponse applied = me.postJson("/api/v1/resources",
                "{\"title\":\"My notes\",\"url\":\"https://example.com/notes\",\"sections\":[{\"section\":\"Hashing\",\"topicSlug\":\"arrays\"}]}");
        assertThat(applied.getStatus()).as(applied.getContentAsString()).isEqualTo(200);
        JsonNode afterResource = read(me.get("/api/v1/plan"));
        assertThat(afterResource.path("createdBy").asString()).isEqualTo("add_resource");
        assertThat(afterResource.path("topics").toString()).contains("Using your resource");
        assertThat(afterResource.path("versionNo").asInt()).isEqualTo(4);
        assertThat(read(me.postJson("/api/v1/plan/undo", "{}")).path("versionNo").asInt()).isEqualTo(1);
        me.postJson("/api/v1/resources",
                "{\"title\":\"My notes\",\"url\":\"https://example.com/notes\",\"sections\":[{\"section\":\"Hashing\",\"topicSlug\":\"arrays\"}]}");

        assertThat(me.postJson("/api/v1/sprints", "{\"company\":\"nobody\",\"days\":3}").getStatus()).isEqualTo(404);
        MockHttpServletResponse sprint = me.postJson("/api/v1/sprints", "{\"company\":\"testco\",\"days\":3}");
        assertThat(sprint.getStatus()).as(sprint.getContentAsString()).isEqualTo(200);
        assertThat(me.postJson("/api/v1/sprints", "{\"company\":\"testco\",\"days\":3}").getStatus()).isEqualTo(409);
        JsonNode sprintToday = read(me.get("/api/v1/today"));
        assertThat(sprintToday.path("tasks").toString()).contains("\"sprint\":true");
        assertThat(me.delete("/api/v1/sprints/active").getStatus()).isEqualTo(204);
        assertThat(read(me.get("/api/v1/today")).path("tasks").toString()).doesNotContain("\"sprint\":true");
    }

    private void assertPassedArraysStaysWithoutStudyTime(Browser me, JsonNode plan) {
        JsonNode arrays = null;
        for (JsonNode t : plan.path("topics")) {
            if ("arrays".equals(t.path("slug").asString())) {
                arrays = t;
            }
        }
        assertThat(arrays).isNotNull();
        assertThat(arrays.path("checkpointPassed").asBoolean()).isTrue();
        assertThat(arrays.path("cut").asBoolean()).isFalse();
        assertThat(jdbc.sql("select count(*) from scheduled_task where topic_slug = 'arrays' and status = 'pending' and slot <> 'revise'")
                .query(Integer.class).single()).isZero();
    }

    @Test
    void failedCheckpointHidesAnswersUntilPassed() throws Exception {
        Browser me = signIn("asha@example.com", null);
        assertThat(me.putJson("/api/v1/onboarding", ONBOARDING).getStatus()).isEqualTo(200);

        MockHttpServletResponse failed = me.postJson("/api/v1/checkpoints/arrays/attempts", "{\"answers\":[0,0,0,0,1]}");
        assertThat(read(failed).path("passed").asBoolean()).isFalse();
        assertThat(read(failed).path("score").asInt()).isEqualTo(1);
        assertThat(read(failed).path("results").size()).isZero();
        assertThat(failed.getContentAsString()).doesNotContain("correctAnswer").doesNotContain("explanation");

        JsonNode passed = read(me.postJson("/api/v1/checkpoints/arrays/attempts", "{\"answers\":[0,1,2,3,0]}"));
        assertThat(passed.path("results").size()).isEqualTo(5);
        assertThat(passed.path("results").get(0).path("explanation").asString()).isNotBlank();
        assertThat(read(me.postJson("/api/v1/checkpoints/arrays/attempts", "{\"answers\":[0,0,0,0,1]}")).path("results").size()).isEqualTo(5);
    }

    @Test
    void replanningAfterFinishingTodayAddsNothingMoreToday() throws Exception {
        Browser me = signIn("asha@example.com", null);
        assertThat(me.putJson("/api/v1/onboarding", ONBOARDING).getStatus()).isEqualTo(200);
        JsonNode tasks = read(me.get("/api/v1/today")).path("tasks");
        for (JsonNode t : tasks) {
            assertThat(me.postJson("/api/v1/tasks/" + t.path("id").asLong() + "/complete", "{}").getStatus()).isEqualTo(200);
        }
        me.postJson("/api/v1/plan/replan", "{}");
        assertThat(read(me.get("/api/v1/today")).path("tasks").size()).isEqualTo(tasks.size());
    }

    @Test
    void questionWiseTrackingScheduleAndTracker() throws Exception {
        Browser me = signIn("ravi@example.com", null);
        assertThat(me.putJson("/api/v1/onboarding", ONBOARDING).getStatus()).isEqualTo(200);

        JsonNode topic = read(me.get("/api/v1/topics/arrays/practice"));
        assertThat(topic.path("focus").asString()).contains("Arrays and Hashing");
        assertThat(topic.path("minutes").asInt()).isEqualTo(90);
        assertThat(topic.path("items").size()).isEqualTo(4);
        assertThat(topic.path("items").get(0).path("item").path("key").asString()).isEqualTo("p:leetcode:1");
        assertThat(topic.path("items").get(1).path("item").path("keyPoints").size()).isEqualTo(2);

        String key = "q:arrays:two-sum-hashmap";
        JsonNode solved = read(me.putJson("/api/v1/practice", "{\"key\":\"" + key + "\",\"topic\":\"arrays\",\"status\":\"solved\",\"minutes\":12,\"note\":\"use map\"}"));
        assertThat(solved.path("xpAwarded").asInt()).isEqualTo(10);
        assertThat(solved.path("progress").path("nextReviewOn").asString()).isEqualTo("2027-01-07");
        assertThat(read(me.putJson("/api/v1/practice", "{\"key\":\"" + key + "\",\"topic\":\"arrays\",\"status\":\"solved\"}"))
                .path("xpAwarded").asInt()).isZero();
        assertThat(me.putJson("/api/v1/practice", "{\"key\":\"q:arrays:nope\",\"topic\":\"arrays\",\"status\":\"solved\"}").getStatus())
                .isEqualTo(404);
        assertThat(me.putJson("/api/v1/practice", "{\"key\":\"" + key + "\",\"topic\":\"arrays\",\"status\":\"done\"}").getStatus())
                .isEqualTo(400);
        me.putJson("/api/v1/practice", "{\"key\":\"q:arrays:duplicate-window\",\"topic\":\"arrays\",\"status\":\"revise\"}");

        clock.advance(Duration.ofDays(1));
        JsonNode due = read(me.get("/api/v1/practice/due"));
        assertThat(due.size()).isEqualTo(1);
        assertThat(due.get(0).path("item").path("key").asString()).isEqualTo("q:arrays:duplicate-window");

        JsonNode tracker = read(me.get("/api/v1/tracker"));
        assertThat(tracker.path("total").asInt()).isGreaterThanOrEqualTo(4);
        assertThat(tracker.path("solved").asInt()).isEqualTo(1);
        assertThat(tracker.path("revise").asInt()).isEqualTo(1);
        assertThat(tracker.path("minutesSpent").asInt()).isEqualTo(12);
        assertThat(tracker.path("heatmap").size()).isEqualTo(1);
        assertThat(tracker.path("topics").get(0).path("slug").asString()).isEqualTo("arrays");

        JsonNode schedule = read(me.get("/api/v1/plan/schedule"));
        assertThat(schedule.path("weeks").size()).isPositive();
        JsonNode firstDay = schedule.path("weeks").get(0).path("days").get(0);
        assertThat(firstDay.path("dayNo").asInt()).isEqualTo(1);
        assertThat(firstDay.path("minutes").asInt()).isLessThanOrEqualTo(60);
        assertThat(firstDay.path("tasks").get(0).path("slot").asString()).isEqualTo("learn");
        assertThat(firstDay.path("tasks").get(0).path("focus").asString()).contains("Arrays and Hashing");
        assertThat(schedule.toString()).contains("\"items\":[{\"item\"");

        JsonNode todayPractice = read(me.get("/api/v1/today/practice"));
        assertThat(todayPractice.path("due").size()).isEqualTo(1);

        assertThat(read(me.putJson("/api/v1/resources/neetcode-150/progress", "{\"done\":true,\"helpful\":1}")).path("done").asBoolean()).isTrue();
        assertThat(me.putJson("/api/v1/resources/unknown/progress", "{\"done\":true}").getStatus()).isEqualTo(404);
        assertThat(read(me.get("/api/v1/topics/arrays/practice")).path("resources").path("neetcode-150").path("helpful").asInt()).isEqualTo(1);
    }

    @Test
    void trialEndsAfterThreeDaysAndWebhookActivates() throws Exception {
        Browser me = signIn("ravi@example.com", null);
        assertThat(me.putJson("/api/v1/onboarding", ONBOARDING).getStatus()).isEqualTo(200);
        JsonNode billing = read(me.get("/api/v1/billing"));
        assertThat(billing.path("status").asString()).isEqualTo("trialing");
        assertThat(billing.path("hasAccess").asBoolean()).isTrue();

        clock.advance(Duration.ofDays(4));
        assertThat(me.postJson("/api/v1/plan/replan", "{}").getStatus()).isEqualTo(402);
        assertThat(me.get("/api/v1/today").getStatus()).isEqualTo(200);

        JsonNode checkout = read(me.postJson("/api/v1/billing/subscribe", "{\"plan\":\"monthly\"}"));
        String subId = checkout.path("subscriptionId").asString();
        assertThat(checkout.path("keyId").asString()).isEqualTo("rzp_test_fixture");
        assertThat(read(me.get("/api/v1/billing")).path("status").asString()).isEqualTo("trialing");

        long periodEnd = clock.instant().plus(Duration.ofDays(30)).getEpochSecond();
        String event = "{\"event\":\"subscription.activated\",\"payload\":{\"subscription\":{\"entity\":{\"id\":\"" + subId
                + "\",\"status\":\"active\",\"current_end\":" + periodEnd + "}}}}";
        assertThat(webhook(event, "deadbeef", "evt_1").getStatus()).isEqualTo(400);
        assertThat(read(me.get("/api/v1/billing")).path("status").asString()).isEqualTo("trialing");
        assertThat(webhook(event, sign(event), "evt_1").getStatus()).isEqualTo(200);
        assertThat(webhook(event, sign(event), "evt_1").getStatus()).isEqualTo(200);
        assertThat(jdbc.sql("select count(*) from payment_event").query(Integer.class).single()).isEqualTo(1);

        JsonNode active = read(me.get("/api/v1/billing"));
        assertThat(active.path("status").asString()).isEqualTo("active");
        assertThat(active.path("foundingPriceLockUntil").isNull()).isFalse();
        assertThat(me.postJson("/api/v1/plan/replan", "{}").getStatus()).isEqualTo(200);

        String cancelled = event.replace("subscription.activated", "subscription.cancelled");
        webhook(cancelled, sign(cancelled), "evt_2");
        assertThat(read(me.get("/api/v1/billing")).path("status").asString()).isEqualTo("cancelled");
        assertThat(me.postJson("/api/v1/plan/replan", "{}").getStatus()).isEqualTo(200);
    }

    @Test
    void referralsWaitlistExportAndDeletion() throws Exception {
        Browser referrer = signIn("meera@example.com", null);
        String code = read(referrer.get("/api/v1/referrals")).path("code").asString();
        assertThat(code).hasSize(8);
        Browser invitee = signIn("kiran@example.com", code.toLowerCase());
        JsonNode summary = read(referrer.get("/api/v1/referrals"));
        assertThat(summary.path("signedUp").asInt()).isEqualTo(1);
        signIn("kiran@example.com", code);
        assertThat(read(referrer.get("/api/v1/referrals")).path("referrals").size()).isEqualTo(1);

        Browser anon = anonymous();
        assertThat(anon.postJson("/api/v1/waitlist", "{\"email\":\"New@Example.com\",\"track\":\"data-engineering\"}").getStatus()).isEqualTo(202);
        assertThat(anon.postJson("/api/v1/waitlist", "{\"email\":\"new@example.com\",\"track\":\"data-engineering\"}").getStatus()).isEqualTo(202);
        assertThat(jdbc.sql("select count(*) from waitlist").query(Integer.class).single()).isEqualTo(1);

        assertThat(invitee.get("/api/v1/admin/stats").getStatus()).isEqualTo(403);
        assertThat(invitee.postJson("/api/v1/interview-reports",
                "{\"company\":\"TestCo\",\"role\":\"SDE2\",\"rounds\":[\"DSA\"],\"topics\":[\"arrays\"],\"consent\":true,\"ndaConfirmed\":false}")
                .getStatus()).isEqualTo(400);
        assertThat(invitee.postJson("/api/v1/interview-reports",
                "{\"company\":\"TestCo\",\"role\":\"SDE2\",\"rounds\":[\"DSA\"],\"topics\":[\"arrays\"],\"consent\":true,\"ndaConfirmed\":true}")
                .getStatus()).isEqualTo(202);

        invitee.putJson("/api/v1/onboarding", ONBOARDING);
        MockHttpServletResponse export = invitee.get("/api/v1/me/export");
        assertThat(export.getStatus()).as(export.getContentAsString()).isEqualTo(200);
        assertThat(export.getContentAsString()).contains("kiran@example.com").contains("\"target_track\":\"demo\"");

        assertThat(invitee.deleteJson("/api/v1/me", "{\"confirm\":\"no\"}").getStatus()).isEqualTo(400);
        assertThat(invitee.deleteJson("/api/v1/me", "{\"confirm\":\"DELETE\"}").getStatus()).isEqualTo(204);
        assertThat(invitee.get("/api/v1/me").getStatus()).isEqualTo(401);
        assertThat(jdbc.sql("select count(*) from app_user where email = 'kiran@example.com'").query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("select count(*) from interview_report where user_id is null").query(Integer.class).single()).isEqualTo(1);
    }

    private Browser anonymous() throws Exception {
        Browser b = new Browser(mvc);
        b.get("/api/v1/auth/csrf");
        return b;
    }

    private Browser signIn(String email, String ref) throws Exception {
        Browser b = anonymous();
        assertThat(b.postJson("/api/v1/auth/email-code", "{\"email\":\"" + email + "\"}").getStatus()).isEqualTo(202);
        String body = "{\"email\":\"" + email + "\",\"code\":\"" + codes.lastCodeFor(email) + "\""
                + (ref == null ? "" : ",\"ref\":\"" + ref + "\"") + "}";
        assertThat(b.postJson("/api/v1/auth/email-code/verify", body).getStatus()).isEqualTo(200);
        b.get("/api/v1/auth/csrf");
        clock.advance(Duration.ofMinutes(16));
        return b;
    }

    private MockHttpServletResponse webhook(String body, String signature, String eventId) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/webhooks/razorpay")
                .contentType("application/json").content(body)
                .header("X-Razorpay-Signature", signature).header("X-Razorpay-Event-Id", eventId)).andReturn().getResponse();
    }

    private static String sign(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("fixture-webhook-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }

    private JsonNode read(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).as(response.getContentAsString()).isBetween(200, 299);
        return json.readTree(response.getContentAsString());
    }
}
