package com.yournextcut.purchase;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.point.PointLedger;
import com.yournextcut.point.PointReason;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorErasureService;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 포인트로 유료 회차 열기 (F-16의 포인트 부분, api.md 3.22) */
@IntegrationTest
class EpisodePurchaseApiTest {

    /** MemberSession.MEMBER_ID: 로그인 흐름이 넣는 것은 MemberLoginApiTest에서 확인 */
    static final String MEMBER_ID = "ync.member.id";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    PointLedger ledger;

    @Autowired
    VisitorErasureService erasureService;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    PurchaseFixture f;
    UUID me;

    @BeforeEach
    void setUp() {
        f = PurchaseFixture.create(em);
        me = f.visitor.getId();
    }

    @Test
    void 포인트로_열면_100P가_빠지고_회차를_시작할_수_있다() {
        earn(120);
        assertThat(start(f.ep3.getId())).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(purchase(f.ep3.getId(), me, f.memberId))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.price", v -> assertThat(v).isEqualTo(100))
                .hasPathSatisfying("$.balance", v -> assertThat(v).isEqualTo(20));

        assertThat(balance()).isEqualTo(20);
        assertThat(jdbc.queryForList("SELECT ref_key FROM point_ledger WHERE member_id = ? AND amount < 0",
                String.class, f.memberId)).containsExactly("EPISODE:" + f.ep3.getId());
        assertThat(start(f.ep3.getId())).hasStatus(HttpStatus.CREATED);
        // 연 회차만 열림
        assertThat(start(f.ep4.getId())).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/stories/{id}", f.story.getId()).header("X-Visitor-Id", me.toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.episodes[1].purchased", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.episodes[2].purchased", v -> assertThat(v).isEqualTo(false));
    }

    @Test
    void 요청에_가격을_넣어도_서버가_정한_가격만_빠진다() {
        earn(120);

        assertThat(mvc.post().uri("/api/episodes/{id}/purchase", f.ep3.getId())
                .header("X-Visitor-Id", me.toString()).sessionAttr(MEMBER_ID, f.memberId)
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\": 1}"))
                .hasStatus(HttpStatus.CREATED);
        assertThat(balance()).isEqualTo(20);
    }

    @Test
    void 이미_연_회차는_다시_열_수_없고_포인트도_그대로() {
        earn(300);
        purchase(f.ep3.getId(), me, f.memberId);

        assertError(purchase(f.ep3.getId(), me, f.memberId), HttpStatus.CONFLICT, "EPISODE_ALREADY_PURCHASED");
        assertThat(balance()).isEqualTo(200);
    }

    @Test
    void 로그인_세션이_없거나_다른_회원이면_포인트를_쓸_수_없다() {
        earn(100);
        Visitor other = visitor();
        Member otherMember = Member.signUp(SocialProvider.GOOGLE, "other", other.getId(), LocalDateTime.now());
        em.persist(otherMember);
        em.flush();

        // 방문자 UUID만 알아낸 경우
        assertError(purchase(f.ep3.getId(), me, null), HttpStatus.UNAUTHORIZED, "MEMBER_REAUTH_REQUIRED");
        // 다른 계정으로 로그인하고 남의 방문자 UUID를 보낸 경우
        assertError(purchase(f.ep3.getId(), me, otherMember.getId()), HttpStatus.UNAUTHORIZED,
                "MEMBER_REAUTH_REQUIRED");
        assertThat(balance()).isEqualTo(100);
        assertThat(purchases()).isZero();
    }

    @Test
    void 회원이_아니면_로그인이_필요하다() {
        assertError(purchase(f.ep3.getId(), visitor().getId(), null), HttpStatus.UNAUTHORIZED,
                "MEMBER_LOGIN_REQUIRED");
    }

    @Test
    void 앞_화를_끝내지_않았으면_열지_않고_포인트도_그대로() {
        earn(100);
        jdbc.update("DELETE FROM play_session WHERE episode_id = ?", f.ep2.getId());

        assertError(purchase(f.ep3.getId(), me, f.memberId), HttpStatus.CONFLICT, "PREVIOUS_EPISODE_NOT_FINISHED");
        assertThat(balance()).isEqualTo(100);
        assertThat(purchases()).isZero();
    }

    @Test
    void 무료_회차와_없는_회차는_열_수_없다() {
        earn(100);

        assertError(purchase(f.ep2.getId(), me, f.memberId), HttpStatus.BAD_REQUEST, "INVALID_REQUEST");
        assertError(purchase(999_999L, me, f.memberId), HttpStatus.NOT_FOUND, "EPISODE_NOT_FOUND");
        assertThat(balance()).isEqualTo(100);
    }

    @Test
    void 탈퇴하면_연_회차_기록도_지운다() {
        earn(100);
        purchase(f.ep3.getId(), me, f.memberId);

        erasureService.erase(me);

        assertThat(purchases()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member WHERE id = ?", Long.class, f.memberId)).isZero();
    }

    private void earn(int amount) {
        ledger.earn(f.memberId, PointReason.ATTENDANCE, amount, "TEST", null, LocalDateTime.now());
    }

    private Visitor visitor() {
        Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(visitor);
        em.flush();
        return visitor;
    }

    private MvcTestResult purchase(Long episodeId, UUID visitorId, @Nullable Long sessionMemberId) {
        var request = mvc.post().uri("/api/episodes/{id}/purchase", episodeId)
                .header("X-Visitor-Id", visitorId.toString());
        if (sessionMemberId != null) {
            request = request.sessionAttr(MEMBER_ID, sessionMemberId);
        }
        return request.exchange();
    }

    private MvcTestResult start(Long episodeId) {
        return mvc.post().uri("/api/episodes/{id}/sessions", episodeId).header("X-Visitor-Id", me.toString())
                .exchange();
    }

    private static void assertError(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status).bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo(code));
    }

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ?", Integer.class, f.memberId);
    }

    private long purchases() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM episode_purchase WHERE member_id = ?", Long.class,
                f.memberId);
    }
}
