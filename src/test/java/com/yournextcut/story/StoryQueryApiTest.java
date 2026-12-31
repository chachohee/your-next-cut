package com.yournextcut.story;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.genre.Genre;
import com.yournextcut.play.PlaySession;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.QueryCounter;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@IntegrationTest
class StoryQueryApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    QueryCounter queryCounter;

    Story umbrella;   // 로맨스+일상, 공개, 1화 공개 + 2화 비공개
    Story blackout;   // 미스터리, 공개
    Story draft;      // 로맨스, 비공개
    Episode umbrellaEp1;
    Visitor me;

    @BeforeEach
    void setUp() {
        LocalDateTime now = LocalDateTime.now();

        umbrella = new Story("우산 하나 거리", "오늘 비가 오는데, 그 사람에게 우산이 없다.", genre("ROMANCE"));
        umbrella.addGenre(genre("SLICE_OF_LIFE"));
        umbrella.changeCoverKey("stories/1/cover.webp");
        umbrella.publish();
        em.persist(umbrella);

        umbrellaEp1 = new Episode(umbrella, 1, "1화");
        em.persist(umbrellaEp1);
        Scene start = new Scene(umbrellaEp1, "S1", List.of());
        Scene e1 = new Scene(umbrellaEp1, "E1", List.of());
        Scene e2 = new Scene(umbrellaEp1, "E2", List.of());
        e1.markAsEnding("같이 쓴 우산", "용기를 낸다면?", null, false);
        e2.markAsEnding("먼저 간 길", "모른 척한다면?", null, false);
        em.persist(start);
        em.persist(e1);
        em.persist(e2);
        umbrellaEp1.changeStartScene(start);
        umbrellaEp1.publish(3, 4, now);
        em.persist(new Episode(umbrella, 2, "2화")); // 비공개 회차

        blackout = new Story("정전 3분", "불이 들어오자 노트북이 사라졌다.", genre("MYSTERY"));
        blackout.publish();
        em.persist(blackout);
        Episode blackoutEp1 = new Episode(blackout, 1, "1화");
        blackoutEp1.publish(3, 4, now);
        em.persist(blackoutEp1);

        draft = new Story("준비 중인 작품", "아직 공개 전", genre("ROMANCE"));
        em.persist(draft);

        // 나는 E1을 두 번, E2를 한 번 봄 + 진행 중인 세션 하나 → 본 엔딩 2개
        me = Visitor.create(null, null, null, now);
        em.persist(me);
        em.persist(finishedSession(me, start, e1, now));
        em.persist(finishedSession(me, start, e1, now));
        em.persist(finishedSession(me, start, e2, now));
        em.persist(new PlaySession(me, umbrellaEp1, start, now));
        // 다른 사람이 본 엔딩은 세지 않음
        Visitor other = Visitor.create(null, null, null, now);
        em.persist(other);
        em.persist(finishedSession(other, start, e2, now));

        em.flush();
        em.clear();
    }

    @Test
    void 장르_목록은_정렬_순서대로_공개_작품_수와_함께() {
        assertThat(mvc.get().uri("/api/genres"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(8))
                .hasPathSatisfying("$[0].code", v -> assertThat(v).isEqualTo("ROMANCE"))
                .hasPathSatisfying("$[0].name", v -> assertThat(v).isEqualTo("로맨스"))
                .hasPathSatisfying("$[0].storyCount", v -> assertThat(v).isEqualTo(1)) // 비공개 작품 제외
                .hasPathSatisfying("$[1].code", v -> assertThat(v).isEqualTo("COMEDY"))
                .hasPathSatisfying("$[1].storyCount", v -> assertThat(v).isEqualTo(0))
                .hasPathSatisfying("$[2].storyCount", v -> assertThat(v).isEqualTo(1)) // 일상(태그)
                .hasPathSatisfying("$[3].storyCount", v -> assertThat(v).isEqualTo(1)); // 미스터리
    }

    @Test
    void 작품_목록은_공개_작품만_최신순으로() {
        assertThat(mvc.get().uri("/api/stories"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$[0].id", v -> assertThat(v).isEqualTo(blackout.getId().intValue()))
                .hasPathSatisfying("$[1].id", v -> assertThat(v).isEqualTo(umbrella.getId().intValue()))
                .hasPathSatisfying("$[1].primaryGenre", v -> assertThat(v).isEqualTo("ROMANCE"))
                .hasPathSatisfying("$[1].genres", v -> assertThat(v).isEqualTo(List.of("ROMANCE", "SLICE_OF_LIFE")))
                .hasPathSatisfying("$[1].thumbnailUrl",
                        v -> assertThat(v).isEqualTo("http://localhost:8080/media/stories/1/cover.webp"))
                .hasPathSatisfying("$[1].episodeCount", v -> assertThat(v).isEqualTo(1)) // 비공개 2화 제외
                .hasPathSatisfying("$[1].choiceCount", v -> assertThat(v).isEqualTo(3))
                .hasPathSatisfying("$[1].endingCount", v -> assertThat(v).isEqualTo(4))
                .hasPathSatisfying("$[0].thumbnailUrl", v -> assertThat(v).isNull());
    }

    @Test
    void 장르로_거르면_그_장르_태그가_있는_작품만_나오고_태그_목록은_잘리지_않는다() {
        assertThat(mvc.get().uri("/api/stories?genre=SLICE_OF_LIFE"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$[0].title", v -> assertThat(v).isEqualTo("우산 하나 거리"))
                .hasPathSatisfying("$[0].genres", v -> assertThat(v).isEqualTo(List.of("ROMANCE", "SLICE_OF_LIFE")));
    }

    @Test
    void 없는_장르로_거르면_빈_목록() {
        assertThat(mvc.get().uri("/api/stories?genre=NOPE"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(0));
    }

    @Test
    void 장르_필터에_SQL을_넣어도_값으로만_쓰인다() {
        // 파라미터 바인딩이라 SQL로 해석되지 않고 "이런 이름의 장르"로 찾음 → 전체 작품이 새어 나오지 않음
        assertThat(mvc.get().uri("/api/stories").param("genre", "' OR '1'='1"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(0));
    }

    @Test
    void 작품_목록은_작품_수와_관계없이_쿼리_3번() {
        queryCounter.reset();

        assertThat(mvc.get().uri("/api/stories")).hasStatusOk();

        // 작품+장르 fetch join 1번, 회차 집계 1번, HOT(최근 7일 플레이한 사람 수) 1번
        assertThat(queryCounter.count()).isEqualTo(3);
    }

    @Test
    void 작품_상세는_공개_회차와_내가_본_엔딩_수를_보여준다() {
        assertThat(mvc.get().uri("/api/stories/{id}", umbrella.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.title", v -> assertThat(v).isEqualTo("우산 하나 거리"))
                .hasPathSatisfying("$.coverUrl",
                        v -> assertThat(v).isEqualTo("http://localhost:8080/media/stories/1/cover.webp"))
                .hasPathSatisfying("$.genres", v -> assertThat(v).isEqualTo(List.of("ROMANCE", "SLICE_OF_LIFE")))
                .hasPathSatisfying("$.episodes.length()", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.episodes[0].episodeNo", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.episodes[0].choiceCount", v -> assertThat(v).isEqualTo(3))
                .hasPathSatisfying("$.episodes[0].endingCount", v -> assertThat(v).isEqualTo(4))
                .hasPathSatisfying("$.episodes[0].myEndingCount", v -> assertThat(v).isEqualTo(2));
    }

    @Test
    void 작품_상세는_회차마다_무료인지_알려준다_2화까지_무료() {
        Episode ep3 = new Episode(em.find(Story.class, umbrella.getId()), 3, "3화");
        ep3.publish(3, 4, LocalDateTime.now());
        em.persist(ep3);
        em.flush();
        em.clear();

        assertThat(mvc.get().uri("/api/stories/{id}", umbrella.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.episodes[*].episodeNo", v -> assertThat(v).isEqualTo(List.of(1, 3)))
                .hasPathSatisfying("$.episodes[*].free", v -> assertThat(v).isEqualTo(List.of(true, false)))
                .hasPathSatisfying("$.episodes[0].pointPrice", v -> assertThat(v).isNull())
                .hasPathSatisfying("$.episodes[1].pointPrice", v -> assertThat(v).isEqualTo(100))
                .hasPathSatisfying("$.episodes[1].purchased", v -> assertThat(v).isEqualTo(false));
    }

    @Test
    void 방문자_헤더가_없으면_내_엔딩_수는_null() {
        assertThat(mvc.get().uri("/api/stories/{id}", umbrella.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.episodes[0].myEndingCount", v -> assertThat(v).isNull());
    }

    @Test
    void 등록되지_않은_방문자_헤더면_401이_아니라_방문자_없이_조회한다() {
        assertThat(mvc.get().uri("/api/stories/{id}", umbrella.getId())
                .header("X-Visitor-Id", "8f14e45f-ceea-4f6a-9e2b-1c2d3e4f5a6b"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.episodes[0].myEndingCount", v -> assertThat(v).isNull());
    }

    @Test
    void 비공개_작품이나_없는_작품은_404() {
        assertThat(mvc.get().uri("/api/stories/{id}", draft.getId()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("STORY_NOT_FOUND"));
        assertThat(mvc.get().uri("/api/stories/{id}", 999_999))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void 작품_상세는_방문자_확인을_포함해_쿼리_4번() {
        queryCounter.reset();

        assertThat(mvc.get().uri("/api/stories/{id}", umbrella.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatusOk();

        // 방문자 확인 1번, 작품+장르 1번, 회차 1번, 내 엔딩 수 1번
        assertThat(queryCounter.count()).isEqualTo(4);
    }

    private Genre genre(String code) {
        return em.createQuery("SELECT g FROM Genre g WHERE g.code = :code", Genre.class)
                .setParameter("code", code)
                .getSingleResult();
    }

    private PlaySession finishedSession(Visitor visitor, Scene start, Scene ending, LocalDateTime now) {
        PlaySession session = new PlaySession(visitor, ending.getEpisode(), start, now);
        session.finish(ending, now);
        return session;
    }
}
