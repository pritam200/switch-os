package com.switchos.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.support.Browser;
import com.switchos.support.MutableClock;
import com.switchos.support.RecordingCodeSender;
import com.switchos.support.TestInfrastructure;
import com.switchos.web.RateLimiter;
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
class PasswordAuthTest {

    static final String PASSWORD = "chai and dosa 42";

    @Autowired
    MockMvc mvc;

    @Autowired
    RecordingCodeSender codes;

    @Autowired
    MutableClock clock;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    RateLimiter limiter;

    Browser browser;

    @BeforeEach
    void setUp() throws Exception {
        clock.reset();
        limiter.clear();
        jdbc.sql("delete from email_code").update();
        jdbc.sql("delete from app_user").update();
        browser = fresh();
    }

    Browser fresh() throws Exception {
        Browser b = new Browser(mvc);
        b.get("/api/v1/auth/csrf");
        return b;
    }

    @Test
    void registersWithNameAndPasswordThenSignsInWithPassword() throws Exception {
        assertThat(register("Asha Rao", "Asha@Example.com", PASSWORD).getStatus()).isEqualTo(202);
        String code = codes.lastCodeFor("asha@example.com");
        MockHttpServletResponse verified = verifyRegistration("Asha Rao", "asha@example.com", PASSWORD, code);
        assertThat(verified.getStatus()).isEqualTo(200);
        assertThat(verified.getContentAsString()).contains("\"name\":\"Asha Rao\"");
        assertThat(browser.get("/api/v1/me").getStatus()).isEqualTo(200);

        String stored = jdbc.sql("select password_hash from app_user where email = 'asha@example.com'").query(String.class).single();
        assertThat(stored).startsWith("$2").doesNotContain(PASSWORD);

        Browser other = fresh();
        assertThat(login(other, "asha@example.com", "wrong password 1").getStatus()).isEqualTo(401);
        assertThat(other.get("/api/v1/me").getStatus()).isEqualTo(401);
        assertThat(login(other, "ASHA@example.com", PASSWORD).getStatus()).isEqualTo(200);
        assertThat(other.get("/api/v1/me").getContentAsString()).contains("asha@example.com");
    }

    @Test
    void wrongCodeDoesNotCreateAnAccount() throws Exception {
        register("Ravi", "ravi@example.com", PASSWORD);
        String code = codes.lastCodeFor("ravi@example.com");
        String wrong = code.equals("000000") ? "111111" : "000000";
        assertThat(verifyRegistration("Ravi", "ravi@example.com", PASSWORD, wrong).getStatus()).isEqualTo(400);
        assertThat(jdbc.sql("select count(*) from app_user").query(Integer.class).single()).isZero();
    }

    @Test
    void refusesWeakPasswordsAndMissingName() throws Exception {
        assertThat(register("Meera", "meera@example.com", "short1").getStatus()).isEqualTo(400);
        assertThat(register("Meera", "meera@example.com", "password123").getStatus()).isEqualTo(400);
        assertThat(register("Meera", "meera@example.com", "aaaaaaaaaaaa").getStatus()).isEqualTo(400);
        assertThat(register("Meera", "meera.iyer@example.com", "meera.iyer2027").getStatus()).isEqualTo(400);
        assertThat(register("", "meera@example.com", PASSWORD).getStatus()).isEqualTo(400);
        assertThat(codes.lastCodeFor("meera@example.com")).isNull();
    }

    @Test
    void secondRegistrationForSameEmailIsRefused() throws Exception {
        registerFully("Kiran", "kiran@example.com", PASSWORD);
        assertThat(register("Kiran", "kiran@example.com", "another phrase 9").getStatus()).isEqualTo(409);
    }

    @Test
    void codeOnlyAccountCanSetAPasswordByRegistering() throws Exception {
        browser.postJson("/api/v1/auth/email-code", "{\"email\":\"old@example.com\"}");
        browser.postJson("/api/v1/auth/email-code/verify", "{\"email\":\"old@example.com\",\"code\":\"" + codes.lastCodeFor("old@example.com") + "\"}");
        String id = jdbc.sql("select id::text from app_user where email = 'old@example.com'").query(String.class).single();

        Browser b = fresh();
        assertThat(login(b, "old@example.com", PASSWORD).getStatus()).isEqualTo(401);
        registerFully("Old Member", "old@example.com", PASSWORD);
        assertThat(jdbc.sql("select id::text from app_user where email = 'old@example.com'").query(String.class).single()).isEqualTo(id);
        assertThat(login(b, "old@example.com", PASSWORD).getStatus()).isEqualTo(200);
    }

    @Test
    void forgotPasswordResetsAndEndsOtherSessions() throws Exception {
        registerFully("Dev", "dev@example.com", PASSWORD);
        Browser phone = fresh();
        assertThat(login(phone, "dev@example.com", PASSWORD).getStatus()).isEqualTo(200);

        Browser laptop = fresh();
        assertThat(laptop.postJson("/api/v1/auth/password/forgot", "{\"email\":\"dev@example.com\"}").getStatus()).isEqualTo(202);
        String code = codes.lastCodeFor("dev@example.com");
        String reset = "{\"email\":\"dev@example.com\",\"code\":\"" + code + "\",\"password\":\"new phrase for dev 7\"}";
        assertThat(laptop.postJson("/api/v1/auth/password/reset", reset).getStatus()).isEqualTo(200);
        assertThat(laptop.get("/api/v1/me").getStatus()).isEqualTo(200);
        assertThat(phone.get("/api/v1/me").getStatus()).isEqualTo(401);

        assertThat(login(fresh(), "dev@example.com", PASSWORD).getStatus()).isEqualTo(401);
        assertThat(login(fresh(), "dev@example.com", "new phrase for dev 7").getStatus()).isEqualTo(200);
    }

    @Test
    void forgotPasswordForUnknownEmailSendsNothingButLooksTheSame() throws Exception {
        assertThat(browser.postJson("/api/v1/auth/password/forgot", "{\"email\":\"nobody@example.com\"}").getStatus()).isEqualTo(202);
        assertThat(codes.lastCodeFor("nobody@example.com")).isNull();
        assertThat(jdbc.sql("select count(*) from app_user").query(Integer.class).single()).isZero();
    }

    @Test
    void unknownEmailAndWrongPasswordGiveTheSameAnswer() throws Exception {
        registerFully("Neha", "neha@example.com", PASSWORD);
        MockHttpServletResponse unknown = login(fresh(), "ghost@example.com", PASSWORD);
        MockHttpServletResponse wrong = login(fresh(), "neha@example.com", "not my password 3");
        assertThat(unknown.getStatus()).isEqualTo(401).isEqualTo(wrong.getStatus());
        assertThat(unknown.getContentAsString()).isEqualTo(wrong.getContentAsString());
    }

    @Test
    void limitsPasswordGuessesPerEmail() throws Exception {
        registerFully("Arun", "arun@example.com", PASSWORD);
        Browser b = fresh();
        for (int i = 0; i < 7; i++) {
            assertThat(login(b, "arun@example.com", "guess number " + i).getStatus()).isEqualTo(401);
        }
        assertThat(login(b, "arun@example.com", PASSWORD).getStatus()).isEqualTo(200);
        assertThat(login(b, "arun@example.com", PASSWORD).getStatus()).isEqualTo(429);
    }

    @Test
    void changesPasswordAndNameFromSettings() throws Exception {
        browser = registerFully("Sam", "sam@example.com", PASSWORD);
        assertThat(browser.get("/api/v1/me/account").getContentAsString()).contains("\"hasPassword\":true");
        assertThat(browser.putJson("/api/v1/me/password", "{\"currentPassword\":\"wrong one here\",\"newPassword\":\"fresh phrase 11\"}").getStatus()).isEqualTo(400);
        assertThat(browser.putJson("/api/v1/me/password", "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"fresh phrase 11\"}").getStatus()).isEqualTo(200);
        assertThat(login(fresh(), "sam@example.com", "fresh phrase 11").getStatus()).isEqualTo(200);
        assertThat(browser.putJson("/api/v1/me/profile", "{\"name\":\"Samir K\"}").getContentAsString()).contains("\"name\":\"Samir K\"");
    }

    @Test
    void refusesLoginWithoutCsrfToken() throws Exception {
        registerFully("Tara", "tara@example.com", PASSWORD);
        String body = "{\"email\":\"tara@example.com\",\"password\":\"" + PASSWORD + "\"}";
        assertThat(new Browser(mvc).postJsonWithoutCsrf("/api/v1/auth/login", body).getStatus()).isEqualTo(403);
    }

    private Browser registerFully(String name, String email, String password) throws Exception {
        Browser b = fresh();
        assertThat(b.postJson("/api/v1/auth/register", registration(name, email, password, null)).getStatus()).isEqualTo(202);
        assertThat(b.postJson("/api/v1/auth/register/verify", registration(name, email, password, codes.lastCodeFor(email))).getStatus()).isEqualTo(200);
        return b;
    }

    private MockHttpServletResponse register(String name, String email, String password) throws Exception {
        return browser.postJson("/api/v1/auth/register", registration(name, email, password, null));
    }

    private MockHttpServletResponse verifyRegistration(String name, String email, String password, String code) throws Exception {
        return browser.postJson("/api/v1/auth/register/verify", registration(name, email, password, code));
    }

    private MockHttpServletResponse login(Browser b, String email, String password) throws Exception {
        return b.postJson("/api/v1/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private static String registration(String name, String email, String password, String code) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\""
                + (code == null ? "" : ",\"code\":\"" + code + "\"") + "}";
    }
}
