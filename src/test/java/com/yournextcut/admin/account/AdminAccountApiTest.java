package com.yournextcut.admin.account;

import static com.yournextcut.support.AdminRequests.account;
import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.jayway.jsonpath.JsonPath;
import com.yournextcut.admin.AdminLoginGuard;
import com.yournextcut.support.AdminTestAccount;
import com.yournextcut.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 관리자 여러 명: 계정·권한·즉시 반영·비밀번호 변경 강제 (api.md 4.0-3, security.md 1·9번) */
@IntegrationTest
class AdminAccountApiTest {

    static final String STORY_BODY = """
            {"title": "작품", "logline": "소개", "primaryGenreCode": "MYSTERY", "genreCodes": []}
            """;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    AdminLoginGuard loginGuard;

    @Autowired
    AdminAccountRepository accountRepository;

    @BeforeEach
    void setUp() {
        loginGuard.reset();
    }

    @Test
    void 루트가_계정을_만들면_임시_비밀번호를_한_번만_주고_DB에는_해시만() throws Exception {
        MvcTestResult created = createAccount("kim", "[\"STORY_EDIT\"]");
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String temporary = JsonPath.read(body(created), "$.temporaryPassword");
        assertThat(temporary).hasSize(16);

        AdminAccount saved = accountRepository.findByUsername("kim").orElseThrow();
        assertThat(saved.getPasswordHash()).doesNotContain(temporary).startsWith("$2");
        assertThat(saved.isPasswordChangeRequired()).isTrue();

        assertThat(mvc.get().uri("/api/admin/accounts").with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$[?(@.username == 'kim')].permissions[0]", v -> assertThat(v).asArray().containsExactly("STORY_EDIT"))
                .as("목록에는 임시 비밀번호가 없음")
                .hasPathSatisfying("$..temporaryPassword", v -> assertThat(v).asArray().isEmpty());
    }

    @Test
    void 같은_아이디나_루트_아이디로는_만들_수_없다() {
        createAccount("kim", "[]");
        for (String username : new String[] {"kim", AdminTestAccount.USERNAME}) {
            assertThat(createAccount(username, "[]"))
                    .hasStatus(HttpStatus.CONFLICT)
                    .bodyJson()
                    .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ADMIN_USERNAME_DUPLICATE"));
        }
    }

    @Test
    void 관리자는_계정_관리와_수정_이력을_볼_수_없다() {
        AdminAccount kim = newAccount("kim", "[\"STORY_EDIT\", \"EPISODE_PUBLISH\", \"GENRE_MANAGE\", \"METRICS_VIEW\"]");

        assertThat(mvc.get().uri("/api/admin/accounts").with(as(kim))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/admin/audit-logs").with(as(kim))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/api/admin/accounts").with(as(kim))
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\": \"lee\", \"permissions\": []}"))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ACCESS_DENIED"));
    }

    @Test
    void 권한이_없으면_바꾸는_요청은_403이고_조회는_된다() {
        AdminAccount kim = newAccount("kim", "[]");

        assertThat(mvc.get().uri("/api/admin/stories").with(as(kim))).hasStatusOk();
        assertThat(mvc.get().uri("/api/admin/genres").with(as(kim))).hasStatusOk();
        assertThat(mvc.post().uri("/api/admin/stories").with(as(kim))
                .contentType(MediaType.APPLICATION_JSON).content(STORY_BODY))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/api/admin/genres").with(as(kim))
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\": \"SPORTS\", \"name\": \"스포츠\", \"sortOrder\": 9}"))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/admin/metrics").with(as(kim))).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void 작품_편집과_회차_공개는_따로_준다() {
        AdminAccount editor = newAccount("kim", "[\"STORY_EDIT\"]");
        AdminAccount publisher = newAccount("lee", "[\"EPISODE_PUBLISH\"]");

        assertThat(mvc.post().uri("/api/admin/stories").with(as(editor))
                .contentType(MediaType.APPLICATION_JSON).content(STORY_BODY))
                .hasStatus(HttpStatus.CREATED);
        assertThat(mvc.post().uri("/api/admin/episodes/{id}/publish", 999_999).with(as(editor)))
                .hasStatus(HttpStatus.FORBIDDEN);
        // 공개 권한이 있으면 권한 검사를 지나 서비스까지 감 (없는 회차라 404)
        assertThat(mvc.post().uri("/api/admin/episodes/{id}/publish", 999_999).with(as(publisher)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.post().uri("/api/admin/stories").with(as(publisher))
                .contentType(MediaType.APPLICATION_JSON).content(STORY_BODY))
                .hasStatus(HttpStatus.FORBIDDEN);
        // 작품 비공개·다시 공개도 공개 권한 (편집 권한만으로는 못 함)
        assertThat(mvc.post().uri("/api/admin/stories/{id}/hide", 999_999).with(as(editor)))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/api/admin/stories/{id}/show", 999_999).with(as(editor)))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/api/admin/stories/{id}/hide", 999_999).with(as(publisher)))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void 권한을_주고_회수하면_같은_세션의_다음_요청부터_바로_적용된다() {
        AdminAccount kim = newAccount("kim", "[]");
        MockHttpSession session = loginWithNewPassword("kim", kim);

        assertThat(postStory(session)).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(mvc.put().uri("/api/admin/accounts/{id}/permissions", kim.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"permissions\": [\"STORY_EDIT\"]}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(postStory(session)).as("다시 로그인하지 않아도").hasStatus(HttpStatus.CREATED);

        assertThat(mvc.put().uri("/api/admin/accounts/{id}/permissions", kim.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"permissions\": []}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(postStory(session)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void 비활성화하면_로그인해_있던_세션도_바로_끊기고_다시_로그인도_못_한다() {
        AdminAccount kim = newAccount("kim", "[\"STORY_EDIT\"]");
        MockHttpSession session = loginWithNewPassword("kim", kim);

        assertThat(mvc.patch().uri("/api/admin/accounts/{id}", kim.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\": false}"))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/me").session(session))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ADMIN_UNAUTHORIZED"));
        assertThat(login("kim", NEW_PASSWORD))
                .as("비활성 계정도 같은 실패 응답 (상태를 알려주지 않음)")
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ADMIN_LOGIN_FAILED"));
    }

    @Test
    void 임시_비밀번호로_로그인하면_비밀번호를_바꾸기_전에는_다른_API를_못_쓴다() throws Exception {
        String temporary = JsonPath.read(body(createAccount("kim", "[\"STORY_EDIT\"]")), "$.temporaryPassword");
        MockHttpSession session = session(login("kim", temporary));

        assertThat(mvc.get().uri("/api/admin/me").session(session))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.passwordChangeRequired", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.root", v -> assertThat(v).isEqualTo(false));
        assertThat(mvc.get().uri("/api/admin/stories").session(session))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("PASSWORD_CHANGE_REQUIRED"));

        assertThat(changePassword(session, "wrong-current", NEW_PASSWORD)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(changePassword(session, temporary, "short")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("ADMIN_PASSWORD_INVALID"));
        assertThat(changePassword(session, temporary, temporary)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(changePassword(session, temporary, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/stories").session(session)).as("지금 세션은 유지").hasStatusOk();
        assertThat(login("kim", NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void 비밀번호를_바꾸면_다른_곳의_세션은_끊긴다() {
        AdminAccount kim = newAccount("kim", "[]");
        MockHttpSession first = loginWithNewPassword("kim", kim);
        MockHttpSession second = session(login("kim", NEW_PASSWORD));

        assertThat(changePassword(second, NEW_PASSWORD, NEW_PASSWORD + "-2")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/me").session(first)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/admin/me").session(second)).hasStatusOk();
    }

    @Test
    void 루트가_비밀번호를_초기화하면_세션이_끊기고_새_임시_비밀번호로만_들어온다() throws Exception {
        AdminAccount kim = newAccount("kim", "[]");
        MockHttpSession session = loginWithNewPassword("kim", kim);

        MvcTestResult reset = mvc.post().uri("/api/admin/accounts/{id}/password-reset", kim.getId()).with(admin()).exchange();
        assertThat(reset).hasStatusOk();
        String temporary = JsonPath.read(body(reset), "$.temporaryPassword");

        assertThat(mvc.get().uri("/api/admin/me").session(session)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(login("kim", NEW_PASSWORD)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(login("kim", temporary)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void 요청_본문에_루트나_권한을_넣어도_무시된다() {
        assertThat(mvc.post().uri("/api/admin/accounts").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"kim\", \"permissions\": [], \"root\": true, \"enabled\": false}"))
                .hasStatus(HttpStatus.CREATED);
        AdminAccount kim = accountRepository.findByUsername("kim").orElseThrow();
        assertThat(kim.isEnabled()).isTrue();

        assertThat(mvc.get().uri("/api/admin/accounts").with(as(kim))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.put().uri("/api/admin/me/password").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"x\", \"newPassword\": \"new-password-1234\"}"))
                .as("루트 비밀번호는 API로 못 바꿈")
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void 없는_권한_이름은_400() {
        assertThat(createAccount("kim", "[\"ROOT\"]")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 한_관리자가_잠겨도_다른_관리자는_로그인할_수_있다() {
        AdminAccount kim = newAccount("kim", "[]");
        loginWithNewPassword("kim", kim);
        for (int i = 0; i < AdminLoginGuard.MAX_FAILURES; i++) {
            login("kim", "wrong-" + i);
        }
        assertThat(login("kim", NEW_PASSWORD)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(login(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
    }

    // ---------- 도우미 ----------

    static final String NEW_PASSWORD = "my-new-password-1234";

    private MvcTestResult createAccount(String username, String permissionsJson) {
        return mvc.post().uri("/api/admin/accounts").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"permissions\": %s}".formatted(username, permissionsJson))
                .exchange();
    }

    /** 계정을 만들고, 임시 비밀번호로 로그인해 NEW_PASSWORD로 바꾼 상태 (로그아웃) */
    private AdminAccount newAccount(String username, String permissionsJson) {
        MvcTestResult created = createAccount(username, permissionsJson);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String temporary;
        try {
            temporary = JsonPath.read(body(created), "$.temporaryPassword");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        MockHttpSession session = session(login(username, temporary));
        assertThat(changePassword(session, temporary, NEW_PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);
        return accountRepository.findByUsername(username).orElseThrow();
    }

    /** newAccount로 만든 계정에 실제로 로그인한 세션 */
    private MockHttpSession loginWithNewPassword(String username, AdminAccount account) {
        MvcTestResult result = login(username, NEW_PASSWORD);
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        return session(result);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor as(AdminAccount account) {
        return account(account.getId(), account.getUsername(), account.getSessionVersion());
    }

    private MvcTestResult postStory(MockHttpSession session) {
        return mvc.post().uri("/api/admin/stories").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(STORY_BODY).exchange();
    }

    private MvcTestResult changePassword(MockHttpSession session, String current, String next) {
        return mvc.put().uri("/api/admin/me/password").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"%s\", \"newPassword\": \"%s\"}".formatted(current, next))
                .exchange();
    }

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/admin/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password))
                .exchange();
    }

    private static MockHttpSession session(MvcTestResult result) {
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private static String body(MvcTestResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
