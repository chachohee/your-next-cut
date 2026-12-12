package com.yournextcut.story.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 작품 비공개(HIDDEN)·다시 공개. 사용자 조회는 작품 status = PUBLISHED로 거르므로 같이 빠지고 같이 돌아와야 함 */
@IntegrationTest
class AdminStoryVisibilityApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    Visitor me;

    @BeforeEach
    void setUp() {
        me = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(me);
    }

    @Test
    void 비공개하면_사용자_목록_상세_플레이_시작에서_빠지고_다시_공개하면_돌아온다() {
        PlayFixture f = PlayFixture.create(em, true);
        Long storyId = f.story.getId();

        assertThat(mvc.post().uri("/api/admin/stories/{id}/hide", storyId).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();

        assertThat(mvc.get().uri("/api/stories"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].id").asArray().doesNotContain(storyId.intValue());
        assertThat(mvc.get().uri("/api/stories/{id}", storyId)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.post().uri("/api/episodes/{id}/sessions", f.episode.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatus(HttpStatus.NOT_FOUND);
        // 관리자 화면에서는 보이고, 회차는 공개 상태 그대로
        assertThat(mvc.get().uri("/api/admin/stories/{id}", storyId).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> assertThat(v).isEqualTo("HIDDEN"))
                .hasPathSatisfying("$.episodes[0].status", v -> assertThat(v).isEqualTo("PUBLISHED"));

        assertThat(mvc.post().uri("/api/admin/stories/{id}/show", storyId).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();

        assertThat(mvc.get().uri("/api/stories/{id}", storyId)).hasStatusOk();
        assertThat(mvc.post().uri("/api/episodes/{id}/sessions", f.episode.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatus(HttpStatus.CREATED);
    }

    @Test
    void 초안은_비공개할_수_없고_비공개가_아닌_작품은_다시_공개할_수_없다() {
        PlayFixture draft = PlayFixture.create(em, false);
        PlayFixture published = PlayFixture.create(em, true);

        assertThat(mvc.post().uri("/api/admin/stories/{id}/hide", draft.story.getId()).with(admin()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("STORY_STATUS_CONFLICT"));
        assertThat(mvc.post().uri("/api/admin/stories/{id}/show", draft.story.getId()).with(admin()))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.post().uri("/api/admin/stories/{id}/show", published.story.getId()).with(admin()))
                .hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.post().uri("/api/admin/stories/{id}/hide", 999_999).with(admin()))
                .hasStatus(HttpStatus.NOT_FOUND);
    }
}
