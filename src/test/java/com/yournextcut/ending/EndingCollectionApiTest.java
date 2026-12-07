package com.yournextcut.ending;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.play.PlaySession;
import com.yournextcut.stat.EndingStatAggregator;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.support.QueryCounter;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@IntegrationTest
class EndingCollectionApiTest {

    @Autowired
    EndingStatAggregator endingStatAggregator;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    QueryCounter queryCounter;

    PlayFixture f;
    Visitor me;

    @BeforeEach
    void setUp() {
        LocalDateTime now = LocalDateTime.now();
        f = PlayFixture.create(em, true);
        f.e2.markAsEnding("놓쳐버린 타이밍", "미룬다면?", null, true); // 숨겨진 엔딩

        me = Visitor.create(null, null, null, now);
        Visitor other = Visitor.create(null, null, null, now);
        em.persist(me);
        em.persist(other);
        // 나: E1 두 번 / 다른 사람: E1 한 번, E2 한 번 → 전체 4번 중 E1 3번(75%), E2 1번(25%)
        em.persist(finished(me, f.e1, now));
        em.persist(finished(me, f.e1, now));
        em.persist(finished(other, f.e1, now));
        em.persist(finished(other, f.e2, now));
        em.persist(new PlaySession(me, f.episode, f.s1, now)); // 진행 중인 세션은 세지 않음
        em.flush();
        em.clear();
        endingStatAggregator.recount(LocalDateTime.now()); // 엔딩 분포는 1분마다 도는 집계에서 읽음
    }

    @Test
    void 본_엔딩은_내용을_못_본_엔딩은_힌트만_준다() {
        assertThat(mvc.get().uri("/api/me/endings?storyId={id}", f.story.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.found", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.total", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.totalPlays", v -> assertThat(v).isEqualTo(4))
                .hasPathSatisfying("$.endings[0].code", v -> assertThat(v).isEqualTo("E1"))
                .hasPathSatisfying("$.endings[0].episodeNo", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.endings[0].found", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.endings[0].title", v -> assertThat(v).isEqualTo("우산 하나 거리"))
                .hasPathSatisfying("$.endings[0].reachedPercent", v -> assertThat(v).isEqualTo(75))
                .hasPathSatisfying("$.endings[1].code", v -> assertThat(v).isEqualTo("E2"))
                .hasPathSatisfying("$.endings[1].found", v -> assertThat(v).isEqualTo(false))
                .hasPathSatisfying("$.endings[1].hint", v -> assertThat(v).isEqualTo("미룬다면?"))
                .hasPathSatisfying("$.endings[1].hidden", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.endings[1].reachedPercent", v -> assertThat(v).isEqualTo(25))
                // 스포일러 방지: 못 본 엔딩의 제목은 응답에 아예 없음
                .doesNotHavePath("$.endings[1].title")
                .doesNotHavePath("$.endings[0].hint");
    }

    @Test
    void 아무_엔딩도_못_봤으면_모두_힌트만() {
        Visitor newcomer = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(newcomer);
        em.flush();

        assertThat(mvc.get().uri("/api/me/endings?storyId={id}", f.story.getId())
                .header("X-Visitor-Id", newcomer.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.found", v -> assertThat(v).isEqualTo(0))
                .doesNotHavePath("$.endings[0].title")
                .doesNotHavePath("$.endings[1].title");
    }

    @Test
    void 비공개_작품은_404이고_방문자가_없으면_401() {
        PlayFixture draft = PlayFixture.create(em, false);
        assertThat(mvc.get().uri("/api/me/endings?storyId={id}", draft.story.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("STORY_NOT_FOUND"));
        assertThat(mvc.get().uri("/api/me/endings?storyId={id}", f.story.getId()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 엔딩_도감은_쿼리_6번_JPA_5번과_집계_테이블_1번() {
        queryCounter.reset();

        assertThat(mvc.get().uri("/api/me/endings?storyId={id}", f.story.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatusOk();

        // JPA: 방문자 확인, 작품 공개 여부, 공개 회차, 엔딩 장면, 내가 본 엔딩
        // + 엔딩 분포는 집계 테이블(ending_stat)을 JdbcTemplate으로 1번. Hibernate 통계에는 잡히지 않아 5로 확인
        assertThat(queryCounter.count()).isEqualTo(5);
    }

    private PlaySession finished(Visitor visitor, com.yournextcut.story.Scene ending, LocalDateTime now) {
        PlaySession session = new PlaySession(visitor, f.episode, f.s1, now);
        session.finish(ending, now);
        return session;
    }
}
