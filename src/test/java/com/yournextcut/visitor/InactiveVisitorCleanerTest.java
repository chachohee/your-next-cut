package com.yournextcut.visitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 마지막 이용 후 1년 지난 기록 지우기 (개인정보처리방침 2번) */
@IntegrationTest
class InactiveVisitorCleanerTest {

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlayService playService;

    @Autowired
    EventService eventService;

    @Autowired
    InactiveVisitorCleaner cleaner;

    @Autowired
    VisitorErasureService erasure;

    @MockitoBean
    KakaoUnlinkClient kakao;

    PlayFixture f;
    LocalDateTime now = LocalDateTime.now();

    @BeforeEach
    void setUp() {
        f = PlayFixture.create(em, true);
        // 1분 집계가 이미 돌았다고 보고 선택 비율 합계
        jdbc.update("INSERT INTO choice_stat (choice_id, pick_count, updated_at) VALUES (?, 3, NOW(6))", f.s1A.getId());
    }

    @Test
    void 마지막으로_쓴_지_1년이_지난_방문자의_기록을_모두_지우고_선택_비율_합계는_남긴다() {
        UUID old = playedVisitor();
        ageAll(old, 400);

        assertThat(cleaner.clean(now)).isEqualTo(1);

        assertThat(rows(old)).isZero();
        assertThat(jdbc.queryForObject("SELECT pick_count FROM choice_stat WHERE choice_id = ?", Long.class,
                f.s1A.getId())).isEqualTo(3);
    }

    @Test
    void 처음_온_지는_오래됐어도_1년_안에_방문했으면_남긴다() {
        UUID visitor = playedVisitor();
        ageAll(visitor, 400);
        jdbc.update("UPDATE event_log SET created_at = ? WHERE visitor_id = ? AND event_type = 'VISIT'",
                now.minusDays(10), visitor.toString());

        assertThat(cleaner.clean(now)).isZero();
        assertThat(rows(visitor)).isPositive();
    }

    @Test
    void 회원은_1년_안에_로그인했으면_남기고_1년_넘게_안_썼으면_회원까지_지운다() {
        UUID loggedIn = playedVisitor();
        UUID gone = playedVisitor();
        ageAll(loggedIn, 400);
        ageAll(gone, 400);
        jdbc.update("""
                INSERT INTO member (provider, provider_user_id, visitor_id, terms_agreed_at, privacy_agreed_at,
                                    age_confirmed_at, created_at, last_login_at)
                VALUES ('KAKAO', ?, ?, ?, ?, ?, ?, ?)
                """, "k-1", loggedIn.toString(), now.minusDays(400), now.minusDays(400), now.minusDays(400),
                now.minusDays(400), now.minusDays(10));
        jdbc.update("""
                INSERT INTO member (provider, provider_user_id, visitor_id, terms_agreed_at, privacy_agreed_at,
                                    age_confirmed_at, created_at, last_login_at)
                VALUES ('KAKAO', ?, ?, ?, ?, ?, ?, ?)
                """, "k-2", gone.toString(), now.minusDays(400), now.minusDays(400), now.minusDays(400),
                now.minusDays(400), now.minusDays(400));

        assertThat(cleaner.clean(now)).isEqualTo(1);

        assertThat(rows(loggedIn)).isPositive();
        assertThat(rows(gone)).isZero();
        assertThat(jdbc.queryForList("SELECT provider_user_id FROM member", String.class)).containsExactly("k-1");
        // 지운 회원만 카카오 연결을 끊음 (탈퇴와 같은 규칙)
        verify(kakao).unlink("k-2");
        verify(kakao, never()).unlink("k-1");
    }

    @Test
    void 카카오_연결을_끊지_못하면_이번에는_지우지_않는다() {
        UUID gone = playedVisitor();
        ageAll(gone, 400);
        insertKakaoMember("k-3", gone, now.minusDays(400));
        doThrow(new BusinessException(ErrorCode.SOCIAL_UNLINK_FAILED)).when(kakao).unlink(anyString());

        assertThat(cleaner.clean(now)).isZero();
        assertThat(rows(gone)).isPositive();
    }

    private void insertKakaoMember(String providerUserId, UUID visitor, LocalDateTime at) {
        jdbc.update("""
                INSERT INTO member (provider, provider_user_id, visitor_id, terms_agreed_at, privacy_agreed_at,
                                    age_confirmed_at, created_at, last_login_at)
                VALUES ('KAKAO', ?, ?, ?, ?, ?, ?, ?)
                """, providerUserId, visitor.toString(), at, at, at, at, at);
    }

    @Test
    void 최근_1년_안에_플레이를_시작했거나_선택했으면_남긴다() {
        UUID started = playedVisitor();
        ageAll(started, 400);
        jdbc.update("UPDATE play_session SET started_at = ? WHERE visitor_id = ?", now.minusDays(10), started.toString());

        UUID chose = playedVisitor();
        ageAll(chose, 400);
        jdbc.update("""
                UPDATE choice_log cl JOIN play_session ps ON ps.id = cl.session_id
                SET cl.created_at = ? WHERE ps.visitor_id = ?
                """, now.minusDays(10), chose.toString());

        assertThat(cleaner.clean(now)).isZero();
        assertThat(rows(started)).isPositive();
        assertThat(rows(chose)).isPositive();
    }

    @Test
    void 기록이_없는_새_방문자와_딱_1년이_안_된_방문자는_남긴다() {
        Visitor fresh = Visitor.create(null, null, null, now.minusDays(1));
        Visitor almost = Visitor.create(null, null, null, now.minusYears(1).plusMinutes(1));
        em.persist(fresh);
        em.persist(almost);
        em.flush();

        assertThat(cleaner.clean(now)).isZero();
    }

    @Test
    void 고른_뒤_지우기_전에_다시_쓰면_지우지_않는다() {
        UUID visitor = playedVisitor();
        ageAll(visitor, 400);
        // 대상으로 고른 뒤 그 사람이 돌아와 화면을 엶
        eventService.record(visitor, EventType.VISIT, null, null);

        assertThat(erasure.eraseIfInactive(visitor, now.minusYears(1))).isFalse();
        assertThat(rows(visitor)).isPositive();
    }

    @Test
    void 여러_묶음에_걸쳐도_모두_지운다() {
        for (int i = 0; i < InactiveVisitorCleaner.BATCH + 3; i++) {
            jdbc.update("INSERT INTO visitor (id, first_seen_at) VALUES (?, ?)", UUID.randomUUID().toString(),
                    now.minusDays(500));
        }

        assertThat(cleaner.clean(now)).isEqualTo(InactiveVisitorCleaner.BATCH + 3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM visitor", Long.class)).isZero();
    }

    /** 방문 + 끝까지 플레이한 방문자 */
    private UUID playedVisitor() {
        Visitor v = Visitor.create("instagram", "reels", null, now);
        em.persist(v);
        em.flush();
        UUID id = v.getId();
        eventService.record(id, EventType.VISIT, "instagram", null);
        Long sessionId = playService.start(f.episode.getId(), id).sessionId();
        playService.choose(sessionId, id, f.s1A.getId());
        playService.advance(sessionId, id);
        playService.choose(sessionId, id, f.s3A.getId());
        em.flush();
        return id;
    }

    /** 이 방문자의 모든 시각을 days일 전으로 */
    private void ageAll(UUID visitor, int days) {
        LocalDateTime t = now.minusDays(days);
        String id = visitor.toString();
        jdbc.update("UPDATE visitor SET first_seen_at = ? WHERE id = ?", t, id);
        jdbc.update("UPDATE event_log SET created_at = ? WHERE visitor_id = ?", t, id);
        jdbc.update("UPDATE play_session SET started_at = ?, finished_at = ? WHERE visitor_id = ?", t, t, id);
        jdbc.update("""
                UPDATE choice_log cl JOIN play_session ps ON ps.id = cl.session_id
                SET cl.created_at = ? WHERE ps.visitor_id = ?
                """, t, id);
    }

    /** 방문자 + 세션 + 선택 기록 + 이벤트 행 수 */
    private long rows(UUID visitor) {
        String id = visitor.toString();
        return jdbc.queryForObject("""
                SELECT (SELECT COUNT(*) FROM visitor WHERE id = ?)
                     + (SELECT COUNT(*) FROM play_session WHERE visitor_id = ?)
                     + (SELECT COUNT(*) FROM choice_log cl JOIN play_session ps ON ps.id = cl.session_id
                        WHERE ps.visitor_id = ?)
                     + (SELECT COUNT(*) FROM event_log WHERE visitor_id = ?)
                """, Long.class, id, id, id, id);
    }
}
