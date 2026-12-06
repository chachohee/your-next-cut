package com.yournextcut.admin.audit;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.jayway.jsonpath.JsonPath;
import com.yournextcut.admin.AdminLoginGuard;
import com.yournextcut.admin.audit.dto.AuditLogEntry;
import com.yournextcut.support.AdminRequests;
import com.yournextcut.support.AdminTestAccount;
import com.yournextcut.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 수정 이력: 관리자 API의 바꾸는 요청을 성공·실패 모두, 비밀번호는 가려서 (api.md 4.0-4, security.md 1번) */
@IntegrationTest
class AdminAuditApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    AdminLoginGuard loginGuard;

    @Autowired
    AdminAuditLogRepository auditLogRepository;

    @Autowired
    JdbcTemplate jdbc;

    /** 다른 테스트(동시성 테스트는 커밋함)가 남긴 기록과 섞이지 않게 이 테스트에서 생긴 것만 봄 */
    long startId;

    @BeforeEach
    void setUp() {
        loginGuard.reset();
        Long max = jdbc.queryForObject("SELECT MAX(id) FROM admin_audit_log", Long.class);
        startId = max == null ? 0 : max;
    }

    @Test
    void 바꾸는_요청은_누가_무엇을_어떤_값으로_했는지_남긴다() {
        assertThat(mvc.post().uri("/api/admin/genres").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\": \"SPORTS\", \"name\": \"스포츠\", \"sortOrder\": 9}"))
                .hasStatus(HttpStatus.CREATED);

        AuditLogEntry entry = only(newEntries());
        assertThat(entry.actor()).isEqualTo(AdminTestAccount.USERNAME);
        assertThat(entry.root()).isTrue();
        assertThat(entry.method()).isEqualTo("POST");
        assertThat(entry.path()).isEqualTo("/api/admin/genres");
        assertThat(entry.status()).isEqualTo(201);
        assertThat(entry.requestBody().path("name").asString()).isEqualTo("스포츠");
        assertThat(entry.ip()).isNotBlank();
    }

    @Test
    void 조회는_남기지_않는다() {
        assertThat(mvc.get().uri("/api/admin/genres").with(admin())).hasStatusOk();
        assertThat(newEntries()).isEmpty();
    }

    @Test
    void 실패한_요청도_남긴다_권한_없음과_검증_실패() throws Exception {
        MvcTestResult created = mvc.post().uri("/api/admin/accounts").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\": \"kim\", \"permissions\": []}").exchange();
        long kimId = ((Number) JsonPath.read(body(created), "$.account.id")).longValue();

        assertThat(mvc.post().uri("/api/admin/genres").with(AdminRequests.account(kimId, "kim", 0))
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\": \"SPORTS\", \"name\": \"스포츠\", \"sortOrder\": 9}"))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/api/admin/genres").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\": \"bad code\", \"name\": \"\", \"sortOrder\": -1}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        List<AuditLogEntry> entries = newEntries();
        assertThat(entries).extracting(AuditLogEntry::actor, AuditLogEntry::status)
                .containsExactly( // 최신순
                        org.assertj.core.groups.Tuple.tuple(AdminTestAccount.USERNAME, 400),
                        org.assertj.core.groups.Tuple.tuple("kim", 403),
                        org.assertj.core.groups.Tuple.tuple(AdminTestAccount.USERNAME, 201));
        assertThat(entries.get(1).requestBody().path("code").asString())
                .as("권한에 막혀 컨트롤러가 본문을 읽지 않았어도 남김").isEqualTo("SPORTS");
    }

    @Test
    void 로그인_시도는_입력한_아이디로_남기고_비밀번호는_가린다() {
        assertThat(login("kim", "secret-guess-1")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(login(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD)).hasStatus(HttpStatus.NO_CONTENT);

        List<AuditLogEntry> entries = newEntries();
        assertThat(entries).extracting(AuditLogEntry::actor, AuditLogEntry::status)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(AdminTestAccount.USERNAME, 204),
                        org.assertj.core.groups.Tuple.tuple("kim", 401));
        assertThat(entries).allSatisfy(e -> assertThat(e.requestBody().path("password").asString()).isEqualTo("***"));
        assertThat(rawBodies()).noneMatch(b -> b.contains("secret-guess-1") || b.contains(AdminTestAccount.PASSWORD));
    }

    @Test
    void 비밀번호_변경과_초기화도_비밀번호_없이_남긴다() throws Exception {
        MvcTestResult created = mvc.post().uri("/api/admin/accounts").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\": \"kim\", \"permissions\": []}").exchange();
        String temporary = JsonPath.read(body(created), "$.temporaryPassword");
        MockHttpSession session = (MockHttpSession) login("kim", temporary).getRequest().getSession(false);

        assertThat(mvc.put().uri("/api/admin/me/password").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"%s\", \"newPassword\": \"brand-new-password-99\"}".formatted(temporary)))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(rawBodies()).noneMatch(b -> b.contains(temporary) || b.contains("brand-new-password-99"));
        AuditLogEntry change = newEntries().getFirst();
        assertThat(change.actor()).isEqualTo("kim");
        assertThat(change.root()).isFalse();
        assertThat(change.requestBody().path("newPassword").asString()).isEqualTo("***");
    }

    @Test
    void 로그인하지_않은_바꾸는_요청은_남기지_않는다() {
        assertThat(mvc.post().uri("/api/admin/genres").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(newEntries()).isEmpty();
    }

    @Test
    void 로그아웃도_남긴다() {
        MockHttpSession session = (MockHttpSession) login(AdminTestAccount.USERNAME, AdminTestAccount.PASSWORD)
                .getRequest().getSession(false);
        assertThat(mvc.post().uri("/api/admin/logout").session(session).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);

        AuditLogEntry logout = newEntries().getFirst();
        assertThat(logout.path()).isEqualTo("/api/admin/logout");
        assertThat(logout.actor()).isEqualTo(AdminTestAccount.USERNAME);
    }

    @Test
    void 이력_조회는_최신순_페이지와_아이디_거르기() throws Exception {
        for (String name : new String[] {"A_ONE", "A_TWO", "A_THREE"}) {
            mvc.post().uri("/api/admin/genres").with(admin()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\": \"%s\", \"name\": \"%s\", \"sortOrder\": 9}".formatted(name, name)).exchange();
        }
        login("kim", "wrong-password");

        MvcTestResult first = mvc.get().uri("/api/admin/audit-logs?size=2&actor=" + AdminTestAccount.USERNAME)
                .with(admin()).exchange();
        assertThat(first).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.items[0].requestBody.code", v -> assertThat(v).isEqualTo("A_THREE"))
                .hasPathSatisfying("$.items[1].requestBody.code", v -> assertThat(v).isEqualTo("A_TWO"));
        long next = ((Number) JsonPath.read(body(first), "$.nextBeforeId")).longValue();

        assertThat(mvc.get().uri("/api/admin/audit-logs?size=2&actor=%s&beforeId=%d"
                        .formatted(AdminTestAccount.USERNAME, next)).with(admin()))
                .hasStatusOk().bodyJson()
                .hasPathSatisfying("$.items[0].requestBody.code", v -> assertThat(v).isEqualTo("A_ONE"));
        assertThat(mvc.get().uri("/api/admin/audit-logs?actor=kim").with(admin()))
                .hasStatusOk().bodyJson()
                .hasPathSatisfying("$.items[0].status", v -> assertThat(v).isEqualTo(401));
    }

    private List<AuditLogEntry> newEntries() {
        return auditLogRepository.find(null, null, 100).stream().filter(e -> e.id() > startId).toList();
    }

    private List<String> rawBodies() {
        return jdbc.queryForList("SELECT CAST(request_body AS CHAR) FROM admin_audit_log WHERE id > ?", String.class, startId)
                .stream().map(String::valueOf).toList();
    }

    private static AuditLogEntry only(List<AuditLogEntry> entries) {
        assertThat(entries).hasSize(1);
        return entries.getFirst();
    }

    private MvcTestResult login(String username, String password) {
        return mvc.post().uri("/api/admin/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password))
                .exchange();
    }

    private static String body(MvcTestResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
