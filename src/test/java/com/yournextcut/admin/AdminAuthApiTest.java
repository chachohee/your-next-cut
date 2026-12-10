package com.yournextcut.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.jayway.jsonpath.JsonPath;
import com.yournextcut.support.AdminTestAccount;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** security.md 1번(/admin 접근), 9번(비밀번호 대입) 검증 */
@IntegrationTest
class AdminAuthApiTest {

    static final String LOGIN_BODY = """
            {"username": "%s", "password": "%s"}
            """;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    AdminLoginGuard loginGuard;

    @Autowired
    EntityManager em;

    @BeforeEach
    void setUp() {
        loginGuard.reset();
    }

    @Test
    void 로그인하지_않으면_관리자_API는_모두_401() {
        for (String path : new String[] {"/api/admin/me", "/api/admin/stories", "/api/admin/아무거나"}) {
            assertThat(mvc.get().uri(path))
                    .hasStatus(HttpStatus.UNAUTHORIZED)
                    .bodyJson()
                    .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ADMIN_UNAUTHORIZED"));
        }
    }

    @Test
    void 방문자_헤더로는_관리자가_될_수_없다() {
        Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(visitor);
        em.flush();

        assertThat(mvc.get().uri("/api/admin/me").header("X-Visitor-Id", visitor.getId().toString()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 브라우저_흐름_CSRF_받고_로그인하고_관리자_API_호출() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String token = csrfToken(session);

        MvcTestResult login = mvc.post().uri("/api/admin/login").session(session)
                .header("X-CSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(LOGIN_BODY.formatted(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD))
                .exchange();
        assertThat(login).hasStatus(HttpStatus.NO_CONTENT);
        MockHttpSession loggedIn = (MockHttpSession) login.getRequest().getSession(false);

        assertThat(mvc.get().uri("/api/admin/me").session(loggedIn))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.username", v -> assertThat(v).isEqualTo("admin"));
    }

    @Test
    void 로그인하면_세션_id와_CSRF_토큰이_바뀐다() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String beforeId = session.getId();
        String beforeToken = csrfToken(session);

        MvcTestResult login = mvc.post().uri("/api/admin/login").session(session)
                .header("X-CSRF-TOKEN", beforeToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(LOGIN_BODY.formatted(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD))
                .exchange();
        MockHttpSession loggedIn = (MockHttpSession) login.getRequest().getSession(false);

        assertThat(loggedIn.getId()).as("세션 고정 공격 방지").isNotEqualTo(beforeId);
        // 로그인 전 토큰으로는 로그아웃(상태 변경)도 못 함
        assertThat(mvc.post().uri("/api/admin/logout").session(loggedIn).header("X-CSRF-TOKEN", beforeToken))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void CSRF_토큰_없이는_로그인_못_한다() {
        assertThat(mvc.post().uri("/api/admin/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(LOGIN_BODY.formatted(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD)))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("CSRF_TOKEN_INVALID"));
    }

    @Test
    void 아이디가_틀려도_비밀번호가_틀려도_같은_응답() {
        String[][] wrong = {{"admin", "wrong-password"}, {"nobody", AdminTestAccount.PASSWORD}};
        for (String[] credentials : wrong) {
            assertThat(login(credentials[0], credentials[1]))
                    .hasStatus(HttpStatus.UNAUTHORIZED)
                    .bodyJson()
                    .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ADMIN_LOGIN_FAILED"))
                    .hasPathSatisfying("$.detail", v -> assertThat(v).isEqualTo("아이디 또는 비밀번호가 올바르지 않습니다."));
        }
    }

    @Test
    void 다섯_번_틀리면_맞는_비밀번호도_429() {
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES; i++) {
            assertThat(login("admin", "wrong-" + i)).hasStatus(HttpStatus.UNAUTHORIZED);
        }

        assertThat(login(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ADMIN_LOGIN_LOCKED"));
    }

    @Test
    void 로그아웃하면_다시_401() {
        MvcTestResult login = login(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD);
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        assertThat(mvc.post().uri("/api/admin/logout").session(session).with(csrf()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/admin/me").session(session))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 사용자_API는_CSRF_토큰_없이도_그대로_동작한다() {
        assertThat(mvc.post().uri("/api/visitors").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.CREATED);
    }

    private String csrfToken(MockHttpSession session) throws Exception {
        MvcTestResult result = mvc.get().uri("/api/admin/csrf").session(session).exchange();
        assertThat(result).hasStatusOk();
        String body = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(body, "$.headerName")).isEqualTo("X-CSRF-TOKEN");
        return JsonPath.read(body, "$.token");
    }

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/admin/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(LOGIN_BODY.formatted(username, password))
                .exchange();
    }
}
