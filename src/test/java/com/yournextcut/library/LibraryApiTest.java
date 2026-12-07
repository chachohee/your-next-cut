package com.yournextcut.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.play.PlayService;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorErasureService;
import com.yournextcut.visitor.VisitorMerger;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 내 보관함: 나중에 볼 작품·내 플레이 목록 (api.md 3.16·3.17) */
@IntegrationTest
class LibraryApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlayService playService;

    @Autowired
    VisitorMerger merger;

    @Autowired
    VisitorErasureService erasure;

    PlayFixture f;
    UUID me;
    UUID other;

    @BeforeEach
    void setUp() {
        f = PlayFixture.create(em, true);
        me = newVisitor();
        other = newVisitor();
    }

    // 나중에 볼 작품

    @Test
    void 두_번_보관해도_한_번만_남고_목록과_상태에_보인다() {
        put(me, f.story.getId()).exchange();
        assertThat(put(me, f.story.getId())).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(bookmarkRows(me)).isOne();
        assertThat(mvc.get().uri("/api/me/bookmarks/" + f.story.getId()).header("X-Visitor-Id", me.toString()))
                .hasStatusOk().bodyJson().hasPathSatisfying("$.bookmarked", v -> assertThat(v).isEqualTo(true));
        assertThat(mvc.get().uri("/api/me/bookmarks").header("X-Visitor-Id", me.toString()))
                .hasStatusOk()
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.length()").isEqualTo(1);
                    assertThat(json).extractingPath("$[0].storyId").isEqualTo(f.story.getId().intValue());
                    assertThat(json).extractingPath("$[0].title").isEqualTo("우산 하나 거리");
                    assertThat(json).extractingPath("$[0].primaryGenre").isEqualTo("ROMANCE");
                });
    }

    @Test
    void 보관_취소는_없어도_성공하고_남의_보관함은_건드리지_않는다() {
        put(me, f.story.getId()).exchange();
        put(other, f.story.getId()).exchange();

        assertThat(mvc.delete().uri("/api/me/bookmarks/" + f.story.getId()).header("X-Visitor-Id", me.toString()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.delete().uri("/api/me/bookmarks/" + f.story.getId()).header("X-Visitor-Id", me.toString()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(bookmarkRows(me)).isZero();
        assertThat(bookmarkRows(other)).isOne();
        assertThat(mvc.get().uri("/api/me/bookmarks").header("X-Visitor-Id", me.toString()))
                .hasStatusOk().bodyJson().hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(0));
    }

    @Test
    void 공개_전이거나_없는_작품은_보관할_수_없다() {
        PlayFixture draft = PlayFixture.create(em, false);

        assertThat(put(me, draft.story.getId()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("STORY_NOT_FOUND"));
        assertThat(put(me, 999_999L)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(bookmarkRows(me)).isZero();
    }

    @Test
    void 방문자_헤더가_없으면_401() {
        assertThat(mvc.put().uri("/api/me/bookmarks/" + f.story.getId())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/me/plays")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // 내 플레이 목록

    @Test
    void 회차마다_가장_최근_플레이_한_줄_진행_중이면_세션_끝났으면_엔딩() {
        finishPlay(me, f.s3B.getId()); // 엔딩 E2
        Long playing = playService.start(f.episode.getId(), me).sessionId(); // 다시 시작해서 하는 중

        assertThat(mvc.get().uri("/api/me/plays").header("X-Visitor-Id", me.toString()))
                .hasStatusOk()
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.length()").isEqualTo(1);
                    assertThat(json).extractingPath("$[0].sessionId").isEqualTo(playing.intValue());
                    assertThat(json).extractingPath("$[0].finished").isEqualTo(false);
                    assertThat(json).extractingPath("$[0].foundEndings").isEqualTo(1);
                    assertThat(json).extractingPath("$[0].endingCount").isEqualTo(2);
                    assertThat(json).extractingPath("$[0].episodeTitle").isEqualTo("1화");
                });

        playService.choose(playing, me, f.s1A.getId());
        playService.advance(playing, me);
        playService.choose(playing, me, f.s3A.getId()); // 엔딩 E1
        em.flush();

        assertThat(mvc.get().uri("/api/me/plays").header("X-Visitor-Id", me.toString()))
                .hasStatusOk()
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$[0].finished").isEqualTo(true);
                    assertThat(json).extractingPath("$[0].endingTitle").isEqualTo("우산 하나 거리");
                    assertThat(json).extractingPath("$[0].foundEndings").isEqualTo(2);
                });
    }

    @Test
    void 남의_플레이는_보이지_않고_회차마다_한_줄씩_보인다() {
        finishPlay(other, f.s3A.getId());
        PlayFixture second = PlayFixture.create(em, true);
        playService.start(f.episode.getId(), me);
        playService.start(second.episode.getId(), me);
        em.flush();
        em.clear();

        assertThat(mvc.get().uri("/api/me/plays").header("X-Visitor-Id", me.toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(2));
    }

    // 다른 기능과 이어지는 곳

    @Test
    void 로그인해서_합치면_보관함도_대표_방문자로_옮기고_겹치는_작품은_하나만_남긴다() {
        PlayFixture second = PlayFixture.create(em, true);
        put(me, f.story.getId()).exchange();
        put(me, second.story.getId()).exchange();
        put(other, f.story.getId()).exchange(); // other = 대표 방문자, 같은 작품을 이미 보관

        merger.merge(me, other);

        assertThat(bookmarkRows(me)).isZero();
        assertThat(bookmarkRows(other)).isEqualTo(2);
    }

    @Test
    void 내_기록_지우기는_보관함도_지운다() {
        put(me, f.story.getId()).exchange();

        erasure.erase(me);

        assertThat(bookmarkRows(me)).isZero();
    }

    private MockMvcTester.MockMvcRequestBuilder put(UUID visitor, Long storyId) {
        return mvc.put().uri("/api/me/bookmarks/" + storyId).header("X-Visitor-Id", visitor.toString());
    }

    private void finishPlay(UUID visitor, Long lastChoiceId) {
        Long sessionId = playService.start(f.episode.getId(), visitor).sessionId();
        playService.choose(sessionId, visitor, f.s1A.getId());
        playService.advance(sessionId, visitor);
        playService.choose(sessionId, visitor, lastChoiceId);
        em.flush();
    }

    private UUID newVisitor() {
        Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(visitor);
        em.flush();
        return visitor.getId();
    }

    private long bookmarkRows(UUID visitor) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM story_bookmark WHERE visitor_id = ?", Long.class,
                visitor.toString());
    }
}
