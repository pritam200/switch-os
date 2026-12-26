package com.switchos.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.support.Browser;
import com.switchos.support.MutableClock;
import com.switchos.support.RecordingCodeSender;
import com.switchos.support.TestInfrastructure;
import java.time.Duration;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestInfrastructure.class)
class AuthFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    RecordingCodeSender codes;

    @Autowired
    MutableClock clock;

    @Autowired
    JdbcClient jdbc;

    Browser browser;

    @BeforeEach
    void setUp() throws Exception {
        clock.reset();
        jdbc.sql("delete from email_code").update();
        jdbc.sql("delete from app_user").update();
        browser = new Browser(mvc);
        assertThat(browser.get("/api/v1/auth/csrf").getStatus()).isEqualTo(200);
        assertThat(browser.hasCookie("XSRF-TOKEN")).isTrue();
    }

    @Test
    void signsInWithEmailCodeAndKeepsSession() throws Exception {
        assertThat(browser.get("/api/v1/me").getStatus()).isEqualTo(401);

        assertThat(requestCode("Asha@Example.com").getStatus()).isEqualTo(202);
        String code = codes.lastCodeFor("asha@example.com");
        assertThat(code).matches("\\d{6}");

        MockHttpServletResponse verified = verify("asha@example.com", code);
        assertThat(verified.getStatus()).isEqualTo(200);
        assertThat(verified.getContentAsString()).contains("\"email\":\"asha@example.com\"");

        MockHttpServletResponse me = browser.get("/api/v1/me");
        assertThat(me.getStatus()).isEqualTo(200);
        assertThat(me.getContentAsString()).contains("asha@example.com");

        browser.get("/api/v1/auth/csrf");
        assertThat(browser.post("/api/v1/auth/logout").getStatus()).isEqualTo(204);
        assertThat(browser.get("/api/v1/me").getStatus()).isEqualTo(401);
    }

    @Test
    void reportsWhichSignInMethodsAreOn() throws Exception {
        MockHttpServletResponse providers = browser.get("/api/v1/auth/providers");
        assertThat(providers.getStatus()).isEqualTo(200);
        assertThat(providers.getContentAsString()).isEqualTo("{\"email\":false,\"google\":false}");
    }

    @Test
    void longEmailSignsInAndSessionIsIndexedByUserId() throws Exception {
        String email = "priya.ramanathan.career.switch.2027@example-long-domain.co.in";
        requestCode(email);
        assertThat(verify(email, codes.lastCodeFor(email)).getStatus()).isEqualTo(200);
        assertThat(browser.get("/api/v1/me").getStatus()).isEqualTo(200);
        String userId = jdbc.sql("select id::text from app_user where email = :e").param("e", email).query(String.class).single();
        assertThat(jdbc.sql("select count(*) from spring_session where principal_name = :p").param("p", userId).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void sameEmailSignsIntoSameAccount() throws Exception {
        requestCode("ravi@example.com");
        verify("ravi@example.com", codes.lastCodeFor("ravi@example.com"));
        requestCode("RAVI@example.com");
        verify("ravi@example.com", codes.lastCodeFor("ravi@example.com"));
        assertThat(jdbc.sql("select count(*) from app_user").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void rejectsWrongExpiredAndReusedCodes() throws Exception {
        requestCode("meera@example.com");
        String code = codes.lastCodeFor("meera@example.com");
        String wrong = code.equals("000000") ? "111111" : "000000";
        assertThat(verify("meera@example.com", wrong).getStatus()).isEqualTo(400);

        assertThat(verify("meera@example.com", code).getStatus()).isEqualTo(200);
        assertThat(verify("meera@example.com", code).getStatus()).isEqualTo(400);

        requestCode("meera@example.com");
        String second = codes.lastCodeFor("meera@example.com");
        clock.advance(Duration.ofMinutes(11));
        assertThat(verify("meera@example.com", second).getStatus()).isEqualTo(400);
    }

    @Test
    void locksCodeAfterFiveWrongAttempts() throws Exception {
        requestCode("kiran@example.com");
        String code = codes.lastCodeFor("kiran@example.com");
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            assertThat(verify("kiran@example.com", wrong).getStatus()).isEqualTo(400);
        }
        assertThat(verify("kiran@example.com", code).getStatus()).isEqualTo(400);
    }

    @Test
    void limitsCodeRequestsPerEmail() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertThat(requestCode("dev@example.com").getStatus()).isEqualTo(202);
        }
        assertThat(requestCode("dev@example.com").getStatus()).isEqualTo(429);
        clock.advance(Duration.ofMinutes(16));
        assertThat(requestCode("dev@example.com").getStatus()).isEqualTo(202);
    }

    @Test
    void refusesStateChangesWithoutCsrfToken() throws Exception {
        assertThat(browser.postJsonWithoutCsrf("/api/v1/auth/email-code", "{\"email\":\"x@example.com\"}").getStatus()).isEqualTo(403);
        assertThat(codes.lastCodeFor("x@example.com")).isNull();
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        assertThat(requestCode("not-an-email").getStatus()).isEqualTo(400);
        assertThat(browser.postJson("/api/v1/auth/email-code/verify", "{\"email\":\"a@example.com\",\"code\":\"12ab56\"}").getStatus()).isEqualTo(400);
    }

    @Test
    void storesOnlyAHashOfTheCode() throws Exception {
        requestCode("hash@example.com");
        String code = codes.lastCodeFor("hash@example.com");
        String stored = jdbc.sql("select code_hash from email_code where email = 'hash@example.com'").query(String.class).single();
        assertThat(stored).doesNotContain(code).hasSize(64);
    }

    private MockHttpServletResponse requestCode(String email) throws Exception {
        return browser.postJson("/api/v1/auth/email-code", "{\"email\":\"" + email + "\"}");
    }

    private MockHttpServletResponse verify(String email, String code) throws Exception {
        return browser.postJson("/api/v1/auth/email-code/verify", "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}");
    }
}
