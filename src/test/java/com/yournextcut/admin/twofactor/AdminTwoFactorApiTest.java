package com.yournextcut.admin.twofactor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.jayway.jsonpath.JsonPath;
import com.yournextcut.admin.AdminLoginGuard;
import com.yournextcut.admin.AdminPermission;
import com.yournextcut.admin.account.AdminAccount;
import com.yournextcut.support.AdminRequests;
import com.yournextcut.support.AdminTestAccount;
import com.yournextcut.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 관리자 2단계 인증 (api.md 4.0-7, security.md 9번) */
@IntegrationTest
class AdminTwoFactorApiTest {

    static final String PASSWORD = AdminTestAccount.PASSWORD;

    @Autowired
    MockMvcTester mvc;
    @Autowired
    AdminLoginGuard loginGuard;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    EntityManager em;
    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        loginGuard.reset();
    }

    @Test
    void 켜면_비밀번호만으로는_로그인되지_않고_숫자까지_맞아야_된다() throws Exception {
        Enabled enabled = enable();

        MockHttpSession session = passwordStep();
        assertCode(mvc.get().uri("/api/admin/me").session(session).exchange(), HttpStatus.UNAUTHORIZED, "ADMIN_UNAUTHORIZED");
        assertCode(post("/api/admin/genres", session, "{\"code\": \"X\", \"name\": \"x\", \"sortOrder\": 1}"),
                HttpStatus.UNAUTHORIZED, "ADMIN_UNAUTHORIZED");

        String beforeId = session.getId();
        MvcTestResult done = codeStep(session, enabled.code());
        assertThat(done).hasStatus(HttpStatus.NO_CONTENT);
        MockHttpSession loggedIn = (MockHttpSession) done.getRequest().getSession(false);
        assertThat(loggedIn.getId()).as("세션 고정 공격 방지").isNotEqualTo(beforeId);
        assertThat(mvc.get().uri("/api/admin/me").session(loggedIn)).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.twoFactorEnabled", v -> assertThat(v).isEqualTo(true));
    }

    @Test
    void 한_번_쓴_숫자는_다시_쓸_수_없다() throws Exception {
        Enabled enabled = enable();
        String code = enabled.code();
        assertThat(codeStep(passwordStep(), code)).hasStatus(HttpStatus.NO_CONTENT);

        assertCode(codeStep(passwordStep(), code), HttpStatus.UNAUTHORIZED, "ADMIN_TWO_FACTOR_CODE_INVALID");
    }

    @Test
    void 켤_때_쓴_숫자로_바로_로그인할_수_없다() throws Exception {
        MockHttpSession session = new MockHttpSession();
        byte[] secret = setup(session);
        String code = Totp.code(secret, Totp.step(Instant.now()));
        assertThat(post("/api/admin/me/2fa/enable", session, codeBody(code))).hasStatusOk();

        assertCode(codeStep(passwordStep(), code), HttpStatus.UNAUTHORIZED, "ADMIN_TWO_FACTOR_CODE_INVALID");
    }

    @Test
    void 복구_코드로_로그인하고_한_번만_쓸_수_있다() throws Exception {
        Enabled enabled = enable();
        assertThat(enabled.recoveryCodes()).hasSize(10).doesNotHaveDuplicates()
                .allMatch(code -> code.matches("([A-Z2-7]{4}-){3}[A-Z2-7]{4}"));
        String code = enabled.recoveryCodes().getFirst();

        // 소문자·줄표 없이 넣어도 같은 코드
        assertThat(codeStep(passwordStep(), code.toLowerCase().replace("-", ""))).hasStatus(HttpStatus.NO_CONTENT);
        assertCode(codeStep(passwordStep(), code), HttpStatus.UNAUTHORIZED, "ADMIN_TWO_FACTOR_CODE_INVALID");
        assertThat(codeStep(passwordStep(), enabled.recoveryCodes().get(1))).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void 비밀번호를_다시_넣어도_숫자는_다섯_번까지만() throws Exception {
        Enabled enabled = enable();
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES; i++) {
            assertCode(codeStep(passwordStep(), "wrong" + i), HttpStatus.UNAUTHORIZED, "ADMIN_TWO_FACTOR_CODE_INVALID");
        }

        assertCode(login(PASSWORD), HttpStatus.TOO_MANY_REQUESTS, "ADMIN_LOGIN_LOCKED");
    }

    @Test
    void 아이디_대소문자를_바꿔_로그인해도_숫자_실패_횟수가_줄지_않는다() {
        AdminAccount kim = new AdminAccount("kim", passwordEncoder.encode(PASSWORD), Set.of(AdminPermission.STORY_EDIT));
        em.persist(kim);
        em.flush();
        jdbc.update("INSERT INTO admin_two_factor (username, secret, last_used_step, created_at) VALUES ('kim', 'x', 0, NOW())");

        MockHttpSession session = null;
        for (String username : List.of("kim", "KIM", "Kim", "kIm", "kiM")) {
            MvcTestResult result = login(username, PASSWORD);
            assertThat(result).hasStatusOk();
            session = (MockHttpSession) result.getRequest().getSession(false);
            assertCode(codeStep(session, "abcdef"), HttpStatus.UNAUTHORIZED, "ADMIN_TWO_FACTOR_CODE_INVALID");
        }
        assertCode(codeStep(session, "abcdef"), HttpStatus.TOO_MANY_REQUESTS, "ADMIN_LOGIN_LOCKED");
    }

    @Test
    void 비밀번호_단계만_여러_번_해도_잠기지_않는다() throws Exception {
        Enabled enabled = enable();
        MockHttpSession session = null;
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES + 2; i++) {
            session = passwordStep();
        }
        assertThat(codeStep(session, enabled.code())).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void 비밀번호_단계를_거치지_않으면_숫자를_확인하지_않는다() throws Exception {
        Enabled enabled = enable();

        assertCode(codeStep(new MockHttpSession(), enabled.code()), HttpStatus.CONFLICT, "LOGIN_NOT_PENDING");
    }

    @Test
    void 켜기는_비밀번호와_앱의_숫자를_모두_확인한다() throws Exception {
        MockHttpSession session = new MockHttpSession();
        assertCode(post("/api/admin/me/2fa/setup", session, "{\"password\": \"wrong\"}"),
                HttpStatus.BAD_REQUEST, "ADMIN_PASSWORD_INVALID");
        assertCode(post("/api/admin/me/2fa/enable", session, codeBody("123456")),
                HttpStatus.CONFLICT, "ADMIN_TWO_FACTOR_SETUP_REQUIRED");

        setup(session);
        assertCode(post("/api/admin/me/2fa/enable", session, codeBody("abcdef")),
                HttpStatus.UNAUTHORIZED, "ADMIN_TWO_FACTOR_CODE_INVALID");
        assertThat(login(PASSWORD)).as("확인 전에는 켜지지 않음").hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void 루트가_아닌_관리자도_자기_것을_켤_수_있다() {
        AdminAccount kim = new AdminAccount("kim", passwordEncoder.encode("temp-password"), Set.of());
        kim.changePassword(passwordEncoder.encode(PASSWORD));
        em.persist(kim);
        em.flush();

        assertThat(mvc.post().uri("/api/admin/me/2fa/setup")
                .with(AdminRequests.account(kim.getId(), "kim", kim.getSessionVersion()))
                .contentType(MediaType.APPLICATION_JSON).content(passwordBody(PASSWORD)))
                .hasStatusOk();
    }

    @Test
    void 이미_켜져_있으면_새_비밀값으로_바꿀_수_없다() throws Exception {
        enable();
        assertCode(post("/api/admin/me/2fa/setup", new MockHttpSession(), passwordBody(PASSWORD)),
                HttpStatus.CONFLICT, "ADMIN_TWO_FACTOR_ALREADY_ON");
    }

    @Test
    void 끄려면_비밀번호와_숫자가_모두_필요하다() throws Exception {
        Enabled enabled = enable();
        String body = "{\"password\": \"%s\", \"oneTimeCode\": \"%s\"}";
        assertCode(post("/api/admin/me/2fa/disable", new MockHttpSession(), body.formatted("wrong", enabled.code())),
                HttpStatus.BAD_REQUEST, "ADMIN_PASSWORD_INVALID");
        assertCode(post("/api/admin/me/2fa/disable", new MockHttpSession(), body.formatted(PASSWORD, "abcdef")),
                HttpStatus.UNAUTHORIZED, "ADMIN_TWO_FACTOR_CODE_INVALID");

        assertThat(post("/api/admin/me/2fa/disable", new MockHttpSession(), body.formatted(PASSWORD, enabled.code())))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(login(PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM admin_recovery_code", Long.class)).isZero();
    }

    @Test
    void 비밀값과_복구_코드_숫자는_DB와_이력에_그대로_남지_않는다() throws Exception {
        Enabled enabled = enable();
        String code = enabled.code();
        codeStep(passwordStep(), code);

        byte[] stored = jdbc.queryForObject("SELECT secret FROM admin_two_factor", byte[].class);
        assertThat(new String(stored, StandardCharsets.ISO_8859_1))
                .doesNotContain(new String(enabled.secret(), StandardCharsets.ISO_8859_1));
        assertThat(jdbc.queryForList("SELECT code_hash FROM admin_recovery_code", String.class))
                .doesNotContainAnyElementsOf(enabled.recoveryCodes());

        List<String> bodies = jdbc.queryForList(
                "SELECT request_body FROM admin_audit_log WHERE path LIKE '%2fa%' AND request_body IS NOT NULL", String.class);
        assertThat(bodies).isNotEmpty().allSatisfy(b -> assertThat(b).doesNotContain(code).doesNotContain(PASSWORD));
    }

    @Test
    void 숫자를_틀린_로그인도_누구인지_이력에_남는다() throws Exception {
        enable();
        codeStep(passwordStep(), "abcdef");

        assertThat(jdbc.queryForList("""
                SELECT actor_username FROM admin_audit_log WHERE path = '/api/admin/login/2fa' AND status = 401
                """, String.class)).containsExactly("admin");
    }

    @Test
    void 루트는_다른_관리자의_2단계_인증을_초기화할_수_있고_그_관리자는_못_한다() {
        AdminAccount kim = new AdminAccount("kim", passwordEncoder.encode("kim-password"), Set.of(AdminPermission.STORY_EDIT));
        kim.changePassword(kim.getPasswordHash());
        em.persist(kim);
        em.flush();
        jdbc.update("INSERT INTO admin_two_factor (username, secret, last_used_step, created_at) VALUES ('kim', 'x', 0, NOW())");
        String uri = "/api/admin/accounts/" + kim.getId() + "/2fa-reset";

        assertThat(mvc.post().uri(uri).with(AdminRequests.account(kim.getId(), "kim", kim.getSessionVersion())))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/admin/accounts").with(AdminRequests.admin())).hasStatusOk().bodyJson()
                .hasPathSatisfying("$[0].twoFactorEnabled", v -> assertThat(v).isEqualTo(true));
        assertThat(mvc.post().uri(uri).with(AdminRequests.admin())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM admin_two_factor", Long.class)).isZero();
    }

    // ---------- 도우미 ----------

    record Enabled(byte[] secret, List<String> recoveryCodes) {

        String code() {
            return Totp.code(secret, Totp.step(Instant.now()));
        }
    }

    /** 루트의 2단계 인증을 켬. 켤 때 쓴 숫자를 바로 다시 쓰지 못하므로 마지막으로 쓴 칸을 되돌려 놓음 */
    private Enabled enable() throws Exception {
        MockHttpSession session = new MockHttpSession();
        byte[] secret = setup(session);
        MvcTestResult result = post("/api/admin/me/2fa/enable", session,
                codeBody(Totp.code(secret, Totp.step(Instant.now()))));
        assertThat(result).hasStatusOk();
        jdbc.update("UPDATE admin_two_factor SET last_used_step = 0");
        return new Enabled(secret, JsonPath.read(result.getResponse().getContentAsString(), "$.recoveryCodes"));
    }

    private byte[] setup(MockHttpSession session) throws Exception {
        MvcTestResult result = post("/api/admin/me/2fa/setup", session, passwordBody(PASSWORD));
        assertThat(result).hasStatusOk();
        String json = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String secret = JsonPath.read(json, "$.secret");
        assertThat((String) JsonPath.read(json, "$.otpauthUri")).startsWith("otpauth://totp/").contains("secret=" + secret);
        return decodeBase32(secret);
    }

    private MockHttpSession passwordStep() {
        MvcTestResult result = login(PASSWORD);
        assertThat(result).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.twoFactorRequired", v -> assertThat(v).isEqualTo(true));
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MvcTestResult login(String password) {
        return login("admin", password);
    }

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/admin/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password)).exchange();
    }

    private MvcTestResult codeStep(MockHttpSession session, String code) {
        return mvc.post().uri("/api/admin/login/2fa").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(codeBody(code)).exchange();
    }

    /** /me 아래는 로그인한 관리자로, 그 밖은 받은 세션 그대로 */
    private MvcTestResult post(String uri, MockHttpSession session, String body) {
        var request = mvc.post().uri(uri).session(session).contentType(MediaType.APPLICATION_JSON).content(body);
        return (uri.startsWith("/api/admin/me") ? request.with(AdminRequests.admin()) : request.with(csrf())).exchange();
    }

    private static String passwordBody(String password) {
        return "{\"password\": \"%s\"}".formatted(password);
    }

    private static String codeBody(String code) {
        return "{\"oneTimeCode\": \"%s\"}".formatted(code);
    }

    private static void assertCode(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status).bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo(code));
    }

    private static byte[] decodeBase32(String value) {
        java.math.BigInteger bits = java.math.BigInteger.ZERO;
        for (char c : value.toCharArray()) {
            bits = bits.shiftLeft(5).or(java.math.BigInteger.valueOf("ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c)));
        }
        byte[] result = new byte[value.length() * 5 / 8];
        for (int i = result.length - 1; i >= 0; i--, bits = bits.shiftRight(8)) {
            result[i] = bits.byteValue();
        }
        return result;
    }
}
