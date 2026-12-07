package com.yournextcut.visitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yournextcut.event.EventService;
import com.yournextcut.event.EventType;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.KakaoUnlinkClient;
import com.yournextcut.play.PlayService;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 내 기록 지우기 (api.md 3.11, compliance.md 20번) */
@IntegrationTest
class EraseMyRecordsApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlayService playService;

    @Autowired
    EventService eventService;

    @MockitoBean
    KakaoUnlinkClient kakao;

    PlayFixture f;
    UUID me;
    UUID other;

    @BeforeEach
    void setUp() {
        f = PlayFixture.create(em, true);
        Visitor meVisitor = Visitor.create("instagram", "reels", "teaser", LocalDateTime.now());
        Visitor otherVisitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(meVisitor);
        em.persist(otherVisitor);
        em.flush();
        me = meVisitor.getId();
        other = otherVisitor.getId();

        // 둘 다 끝까지 플레이(엔딩 도감 기록) + 방문 이벤트
        for (UUID visitor : new UUID[] {me, other}) {
            eventService.record(visitor, EventType.VISIT, "instagram", null);
            Long sessionId = playService.start(f.episode.getId(), visitor).sessionId();
            playService.choose(sessionId, visitor, f.s1A.getId());
            playService.advance(sessionId, visitor);
            playService.choose(sessionId, visitor, f.s3A.getId());
        }
        // 1분 집계가 이미 돌았다고 보고 선택 비율 합계를 넣어 둠
        jdbc.update("INSERT INTO choice_stat (choice_id, pick_count, updated_at) VALUES (?, 2, NOW(6))", f.s1A.getId());
        em.flush();
        em.clear();
    }

    @Test
    void 내_세션_선택_기록_이벤트_방문자를_지우고_남의_기록과_선택_비율_합계는_남긴다() {
        assertThat(mvc.delete().uri("/api/me").header("X-Visitor-Id", me.toString()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(countOf(me)).isEqualTo(new Counts(0, 0, 0, 0));
        assertThat(countOf(other)).isEqualTo(new Counts(1, 1, 2, 5)); // VISIT·START·CHOICE 2·ENDING
        assertThat(jdbc.queryForObject("SELECT pick_count FROM choice_stat WHERE choice_id = ?", Long.class,
                f.s1A.getId())).isEqualTo(2);
    }

    @Test
    void 지운_뒤에는_엔딩_도감이_비어_있다() {
        mvc.delete().uri("/api/me").header("X-Visitor-Id", me.toString()).exchange();

        // 지운 ID로는 401 → 프론트는 새 방문자로 다시 시작
        assertThat(mvc.get().uri("/api/me/endings?storyId=" + f.story.getId()).header("X-Visitor-Id", me.toString()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 이미_지운_ID로_다시_지우면_401_VISITOR_NOT_FOUND() {
        mvc.delete().uri("/api/me").header("X-Visitor-Id", me.toString()).exchange();

        assertThat(mvc.delete().uri("/api/me").header("X-Visitor-Id", me.toString()))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("VISITOR_NOT_FOUND"));
    }

    @Test
    void 방문자_헤더가_없으면_아무것도_지우지_않고_401() {
        assertThat(mvc.delete().uri("/api/me")).hasStatus(HttpStatus.UNAUTHORIZED);

        assertThat(countOf(me)).isEqualTo(new Counts(1, 1, 2, 5));
    }

    @Test
    void 카카오_회원이면_카카오_연결을_끊고_회원까지_지운다() {
        insertMember("KAKAO", "k-100", me);

        assertThat(mvc.delete().uri("/api/me").header("X-Visitor-Id", me.toString()))
                .hasStatus(HttpStatus.NO_CONTENT);

        verify(kakao).unlink("k-100");
        assertThat(countOf(me)).isEqualTo(new Counts(0, 0, 0, 0));
        assertThat(memberCount()).isZero();
    }

    @Test
    void 카카오_연결을_끊지_못하면_503이고_아무것도_지우지_않는다() {
        insertMember("KAKAO", "k-100", me);
        doThrow(new BusinessException(ErrorCode.SOCIAL_UNLINK_FAILED)).when(kakao).unlink(anyString());

        assertThat(mvc.delete().uri("/api/me").header("X-Visitor-Id", me.toString()))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SOCIAL_UNLINK_FAILED"));

        assertThat(countOf(me)).isEqualTo(new Counts(1, 1, 2, 5));
        assertThat(memberCount()).isOne();
    }

    @Test
    void 구글_회원과_비회원은_연결_끊기_없이_지운다() {
        insertMember("GOOGLE", "g-100", me);

        mvc.delete().uri("/api/me").header("X-Visitor-Id", me.toString()).exchange();
        mvc.delete().uri("/api/me").header("X-Visitor-Id", other.toString()).exchange();

        verifyNoInteractions(kakao);
        assertThat(countOf(me)).isEqualTo(new Counts(0, 0, 0, 0));
        assertThat(countOf(other)).isEqualTo(new Counts(0, 0, 0, 0));
        assertThat(memberCount()).isZero();
    }

    private void insertMember(String provider, String providerUserId, UUID visitor) {
        LocalDateTime at = LocalDateTime.now();
        jdbc.update("""
                INSERT INTO member (provider, provider_user_id, visitor_id, terms_agreed_at, privacy_agreed_at,
                                    age_confirmed_at, created_at, last_login_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, provider, providerUserId, visitor.toString(), at, at, at, at, at);
    }

    private long memberCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM member", Long.class);
    }

    record Counts(long visitors, long sessions, long choiceLogs, long events) {
    }

    private Counts countOf(UUID visitorId) {
        String id = visitorId.toString();
        return new Counts(
                jdbc.queryForObject("SELECT COUNT(*) FROM visitor WHERE id = ?", Long.class, id),
                jdbc.queryForObject("SELECT COUNT(*) FROM play_session WHERE visitor_id = ?", Long.class, id),
                jdbc.queryForObject("""
                        SELECT COUNT(*) FROM choice_log cl JOIN play_session ps ON ps.id = cl.session_id
                        WHERE ps.visitor_id = ?
                        """, Long.class, id),
                jdbc.queryForObject("SELECT COUNT(*) FROM event_log WHERE visitor_id = ?", Long.class, id));
    }
}
