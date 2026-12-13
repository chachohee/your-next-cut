package com.yournextcut.story;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.LIST;

import com.yournextcut.play.PlaySession;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 홈 목록: 관리자가 고른 대표 작품(맨 앞 큰 카드), NEW(첫 회차 공개 7일 안), HOT(최근 7일 플레이한 사람 수 상위 2개) */
@IntegrationTest
class StoryHomeBadgeApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Test
    void 대표로_지정한_작품이_맨_앞에_오고_다른_작품을_지정하면_앞의_지정은_풀린다() {
        PlayFixture older = PlayFixture.create(em, true);
        PlayFixture newer = PlayFixture.create(em, true);

        // 지정 전: 최신순
        assertThat(mvc.get().uri("/api/stories")).bodyJson()
                .hasPathSatisfying("$[0].id", v -> assertThat(v).isEqualTo(newer.story.getId().intValue()))
                .hasPathSatisfying("$[0].featured", v -> assertThat(v).isEqualTo(false));

        feature(older.story);
        assertThat(mvc.get().uri("/api/stories")).bodyJson()
                .hasPathSatisfying("$[0].id", v -> assertThat(v).isEqualTo(older.story.getId().intValue()))
                .hasPathSatisfying("$[0].featured", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$[1].id", v -> assertThat(v).isEqualTo(newer.story.getId().intValue()));
        assertThat(mvc.get().uri("/api/admin/stories/{id}", older.story.getId()).with(admin())).bodyJson()
                .hasPathSatisfying("$.featured", v -> assertThat(v).isEqualTo(true));

        // 한 번에 하나
        feature(newer.story);
        assertThat(mvc.get().uri("/api/stories")).bodyJson()
                .hasPathSatisfying("$[0].id", v -> assertThat(v).isEqualTo(newer.story.getId().intValue()))
                .hasPathSatisfying("$[?(@.featured == true)].id", v -> assertThat(v).asInstanceOf(
                        LIST).hasSize(1));

        // 풀면 다시 최신순 그대로, 아무도 대표 아님
        assertThat(mvc.post().uri("/api/admin/stories/{id}/unfeature", newer.story.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();
        assertThat(mvc.get().uri("/api/stories")).bodyJson()
                .hasPathSatisfying("$[0].id", v -> assertThat(v).isEqualTo(newer.story.getId().intValue()))
                .hasPathSatisfying("$[0].featured", v -> assertThat(v).isEqualTo(false));
    }

    @Test
    void 공개_중이_아닌_작품은_대표로_지정할_수_없고_비공개하면_지정이_풀린다() {
        PlayFixture draft = PlayFixture.create(em, false);
        PlayFixture published = PlayFixture.create(em, true);

        assertThat(mvc.post().uri("/api/admin/stories/{id}/feature", draft.story.getId()).with(admin()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("STORY_STATUS_CONFLICT"));

        feature(published.story);
        assertThat(mvc.post().uri("/api/admin/stories/{id}/hide", published.story.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.post().uri("/api/admin/stories/{id}/show", published.story.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();
        // 다시 공개해도 대표는 자동으로 돌아오지 않음 (관리자가 다시 고름)
        assertThat(mvc.get().uri("/api/admin/stories/{id}", published.story.getId()).with(admin())).bodyJson()
                .hasPathSatisfying("$.featured", v -> assertThat(v).isEqualTo(false));
    }

    @Test
    void 첫_회차_공개_7일_안이면_NEW() {
        PlayFixture fresh = PlayFixture.create(em, true);
        PlayFixture old = PlayFixture.create(em, true);
        em.createNativeQuery("UPDATE episode SET published_at = :at WHERE id = :id")
                .setParameter("at", LocalDateTime.now().minusDays(8))
                .setParameter("id", old.episode.getId())
                .executeUpdate();
        em.clear();

        assertThat(mvc.get().uri("/api/stories")).bodyJson()
                .hasPathSatisfying("$[?(@.id == " + fresh.story.getId() + ")].isNew",
                        v -> assertThat(v).asInstanceOf(LIST).containsExactly(true))
                .hasPathSatisfying("$[?(@.id == " + old.story.getId() + ")].isNew",
                        v -> assertThat(v).asInstanceOf(LIST).containsExactly(false));
    }

    @Test
    void HOT은_최근_7일_플레이한_사람_수_상위_2개() {
        PlayFixture first = PlayFixture.create(em, true);   // 12명
        PlayFixture second = PlayFixture.create(em, true);  // 11명 (한 사람이 여러 번 해도 1명)
        PlayFixture third = PlayFixture.create(em, true);   // 10명이지만 3위
        PlayFixture few = PlayFixture.create(em, true);     // 9명 (같은 사람 반복은 판 수로 치면 second보다 많음)
        PlayFixture stale = PlayFixture.create(em, true);   // 20명이지만 8일 전
        LocalDateTime now = LocalDateTime.now();
        play(first, 12, now.minusDays(1));
        Visitor repeater = play(second, 11, now.minusHours(3));
        for (int i = 0; i < 5; i++) {
            em.persist(new PlaySession(repeater, second.episode, second.s1, now.minusHours(2)));
        }
        play(third, 10, now.minusDays(2));
        play(few, 9, now.minusDays(1));
        play(stale, 20, now.minusDays(8));
        em.flush();
        em.clear();

        assertThat(mvc.get().uri("/api/stories")).bodyJson()
                .hasPathSatisfying("$[?(@.hot == true)].id", v -> assertThat(v).asInstanceOf(
                        LIST)
                        .containsExactlyInAnyOrder(first.story.getId().intValue(), second.story.getId().intValue()));
    }

    @Test
    void 플레이한_작품이_하나뿐이면_그_하나만_HOT() {
        PlayFixture played = PlayFixture.create(em, true);
        PlayFixture none = PlayFixture.create(em, true);
        play(played, 1, LocalDateTime.now().minusHours(1));
        em.flush();
        em.clear();

        assertThat(mvc.get().uri("/api/stories")).bodyJson()
                .hasPathSatisfying("$[?(@.hot == true)].id", v -> assertThat(v).asInstanceOf(LIST)
                        .containsExactly(played.story.getId().intValue()))
                .hasPathSatisfying("$[?(@.id == " + none.story.getId() + ")].hot",
                        v -> assertThat(v).asInstanceOf(LIST).containsExactly(false));
    }

    private void feature(Story story) {
        assertThat(mvc.post().uri("/api/admin/stories/{id}/feature", story.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();
    }

    /** 서로 다른 방문자 n명이 한 번씩 플레이 시작. 마지막 방문자를 돌려줌 */
    private Visitor play(PlayFixture f, int players, LocalDateTime startedAt) {
        Visitor last = null;
        for (int i = 0; i < players; i++) {
            last = Visitor.create(null, null, null, startedAt);
            em.persist(last);
            em.persist(new PlaySession(last, f.episode, f.s1, startedAt));
        }
        return last;
    }
}
