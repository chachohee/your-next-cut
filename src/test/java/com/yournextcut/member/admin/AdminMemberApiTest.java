package com.yournextcut.member.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.yournextcut.admin.AdminLoginGuard;
import com.yournextcut.admin.audit.AdminAuditLogRepository;
import com.yournextcut.admin.audit.dto.AuditLogEntry;
import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.point.PointLedger;
import com.yournextcut.point.PointReason;
import com.yournextcut.support.AdminRequests;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 관리자 회원 조회 (api.md 4.0-5, security.md): 권한 MEMBER_VIEW, 식별자 마스킹, 조회도 이력에 남김 */
@IntegrationTest
class AdminMemberApiTest {

    static final String PROVIDER_USER_ID = "4012345678";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PointLedger pointLedger;

    @Autowired
    AdminLoginGuard loginGuard;

    @Autowired
    AdminAuditLogRepository auditLogRepository;

    long memberId;
    long startAuditId;

    @BeforeEach
    void setUp() {
        loginGuard.reset();
        Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(visitor);
        Member member = Member.signUp(SocialProvider.KAKAO, PROVIDER_USER_ID, visitor.getId(), LocalDateTime.now());
        em.persist(member);
        em.flush();
        memberId = member.getId();
        Long max = jdbc.queryForObject("SELECT MAX(id) FROM admin_audit_log", Long.class);
        startAuditId = max == null ? 0 : max;
    }

    @Test
    void 회원번호로_가입_정보와_포인트_출석을_본다() {
        jdbc.update("INSERT INTO attendance (member_id, attend_date, streak, reward, created_at) VALUES (?, ?, 7, 100, NOW(6))",
                memberId, Date.valueOf(LocalDate.of(2026, 12, 7)));
        pointLedger.earn(memberId, PointReason.ATTENDANCE, 100, "ATTENDANCE:2026-12-07", null, LocalDateTime.now());

        assertThat(mvc.get().uri("/api/admin/members/{id}", memberId).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.id").isEqualTo((int) memberId);
                    assertThat(json).extractingPath("$.provider").isEqualTo("KAKAO");
                    assertThat(json).extractingPath("$.joinedAt").isNotNull();
                    assertThat(json).extractingPath("$.agreements.terms").isNotNull();
                    assertThat(json).extractingPath("$.points.balance").isEqualTo(100);
                    assertThat(json).extractingPath("$.points.history[0].reason").isEqualTo("ATTENDANCE");
                    assertThat(json).extractingPath("$.attendance[0].date").isEqualTo("2026-12-07");
                    assertThat(json).extractingPath("$.attendance[0].reward").isEqualTo(100);
                    // 대표 방문자 UUID는 내보내지 않음
                    assertThat(json).doesNotHavePath("$.visitorId");
                });
    }

    @Test
    void 로그인_식별자는_앞_3글자만_보이고_원문은_응답에_없다() throws Exception {
        MvcTestResult result = mvc.get().uri("/api/admin/members/{id}", memberId).with(admin()).exchange();

        assertThat(result).hasStatusOk();
        assertThat(body(result)).doesNotContain(PROVIDER_USER_ID);
        assertThat((String) JsonPath.read(body(result), "$.providerUserIdMasked")).isEqualTo("401****");
    }

    @Test
    void 짧은_식별자는_전부_가린다() {
        assertThat(AdminMemberService.mask("abc")).isEqualTo("****");
        assertThat(AdminMemberService.mask("abcd")).isEqualTo("abc****");
    }

    @Test
    void 없는_회원은_404() {
        assertThat(mvc.get().uri("/api/admin/members/{id}", memberId + 1000).with(admin()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.code").isEqualTo("MEMBER_NOT_FOUND");
    }

    @Test
    void MEMBER_VIEW_권한이_없으면_조회도_403() throws Exception {
        long without = createAccount("kim", "[\"STORY_EDIT\", \"METRICS_VIEW\"]");
        long with = createAccount("lee", "[\"MEMBER_VIEW\"]");

        assertThat(mvc.get().uri("/api/admin/members/{id}", memberId).with(AdminRequests.account(without, "kim", 0)))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson().extractingPath("$.code").isEqualTo("ACCESS_DENIED");
        assertThat(mvc.get().uri("/api/admin/members/{id}", memberId).with(AdminRequests.account(with, "lee", 0)))
                .hasStatusOk();
    }

    @Test
    void 회원_조회는_GET이어도_누가_어느_회원을_봤는지_남긴다_거절된_시도까지() throws Exception {
        long without = createAccount("kim", "[]");
        startAuditId = maxAuditId(); // 계정 만든 기록은 빼고

        mvc.get().uri("/api/admin/members/{id}", memberId).with(admin()).exchange();
        mvc.get().uri("/api/admin/members/{id}", memberId).with(AdminRequests.account(without, "kim", 0)).exchange();
        mvc.get().uri("/api/admin/genres").with(admin()).exchange(); // 다른 조회는 그대로 남기지 않음

        List<AuditLogEntry> entries = auditLogRepository.find(null, null, 100).stream()
                .filter(e -> e.id() > startAuditId).toList();
        assertThat(entries).extracting(AuditLogEntry::actor, AuditLogEntry::method, AuditLogEntry::path,
                        AuditLogEntry::status)
                .containsExactly( // 최신순
                        org.assertj.core.groups.Tuple.tuple("kim", "GET", "/api/admin/members/" + memberId, 403),
                        org.assertj.core.groups.Tuple.tuple(com.yournextcut.support.AdminTestAccount.USERNAME, "GET",
                                "/api/admin/members/" + memberId, 200));
    }

    @Test
    void 인코딩한_주소로_요청해도_이력에_남는다() {
        // 문자열 주소는 %를 다시 인코딩하므로 URI로 그대로 보냄
        assertThat(mvc.get().uri(URI.create("/api/admin/%6Dembers/" + memberId)).with(admin())).hasStatusOk();

        assertThat(auditLogRepository.find(null, null, 100).stream().filter(e -> e.id() > startAuditId))
                .hasSize(1);
    }

    private long createAccount(String username, String permissionsJson) throws Exception {
        MvcTestResult created = mvc.post().uri("/api/admin/accounts").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"permissions\": %s}".formatted(username, permissionsJson))
                .exchange();
        assertThat(created).hasStatus(HttpStatus.CREATED);
        long id = ((Number) JsonPath.read(body(created), "$.account.id")).longValue();
        // 임시 비밀번호를 바꾼 상태로 (바꾸기 전에는 모든 API가 403 PASSWORD_CHANGE_REQUIRED)
        jdbc.update("UPDATE admin_account SET password_change_required = FALSE WHERE id = ?", id);
        em.clear(); // JPA가 들고 있던 계정을 버리고 바뀐 값을 다시 읽게
        return id;
    }

    private long maxAuditId() {
        Long max = jdbc.queryForObject("SELECT MAX(id) FROM admin_audit_log", Long.class);
        return max == null ? 0 : max;
    }

    private static String body(MvcTestResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
