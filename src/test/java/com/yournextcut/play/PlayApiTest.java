package com.yournextcut.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.event.EventLog;
import com.yournextcut.event.EventLogRepository;
import com.yournextcut.event.EventType;
import com.yournextcut.stat.EndingStatAggregator;
import com.yournextcut.story.DialogueLine;
import com.yournextcut.story.LineEffect;
import com.yournextcut.story.Episode;
import com.yournextcut.story.Scene;
import com.yournextcut.story.Story;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.support.QueryCounter;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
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

@IntegrationTest
class PlayApiTest {

    @Autowired
    EndingStatAggregator endingStatAggregator;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EventLogRepository eventLogRepository;

    @Autowired
    QueryCounter queryCounter;

    PlayFixture f;
    Visitor me;
    Visitor other;

    @BeforeEach
    void setUp() {
        f = PlayFixture.create(em, true);
        me = Visitor.create(null, null, null, LocalDateTime.now());
        other = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(me);
        em.persist(other);
        em.flush();
        em.clear();
    }

    @Test
    void 대사_줄에_그림이_있으면_그_줄의_그림_주소를_같이_준다() {
        Scene s1 = em.find(Scene.class, f.s1.getId());
        s1.changeText("S1 요약", List.of(new DialogueLine(null, "첫 줄"),
                new DialogueLine("하진", "둘째 줄", "scenes/s1-hajin.webp")), null, null);
        em.flush();
        em.clear();

        assertThat(start(me))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.scene.dialogue[0].mediaUrl", v -> assertThat(v).isNull())
                .hasPathSatisfying("$.scene.dialogue[1].speaker", v -> assertThat(v).isEqualTo("하진"))
                .hasPathSatisfying("$.scene.dialogue[1].mediaUrl",
                        v -> assertThat(v).asString().endsWith("/scenes/s1-hajin.webp"));
    }

    @Test
    void 대사_줄에_음성이_있으면_그_줄의_음성_주소를_같이_준다() {
        Scene s1 = em.find(Scene.class, f.s1.getId());
        s1.changeText("S1 요약", List.of(new DialogueLine("진행자", "안녕하세요", null, "scenes/s1-host.m4a"),
                new DialogueLine(null, "음성 없는 줄")), null, null);
        em.flush();
        em.clear();

        assertThat(start(me))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.scene.dialogue[0].audioUrl",
                        v -> assertThat(v).asString().endsWith("/scenes/s1-host.m4a"))
                .hasPathSatisfying("$.scene.dialogue[0].mediaUrl", v -> assertThat(v).isNull())
                .hasPathSatisfying("$.scene.dialogue[1].audioUrl", v -> assertThat(v).isNull());
    }

    @Test
    void 대사_줄에_연출이_있으면_같이_준다() {
        Scene s1 = em.find(Scene.class, f.s1.getId());
        s1.changeText("S1 요약", List.of(new DialogueLine(null, "하수구만", null, null, LineEffect.STAMP),
                new DialogueLine(null, "보통 줄")), null, null);
        em.flush();
        em.clear();

        assertThat(start(me))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.scene.dialogue[0].effect", v -> assertThat(v).isEqualTo("STAMP"))
                .hasPathSatisfying("$.scene.dialogue[1].effect", v -> assertThat(v).isNull());
    }

    @Test
    void 플레이를_시작하면_시작_장면과_선택지를_준다() {
        assertThat(start(me))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.scene.code", v -> assertThat(v).isEqualTo("S1"))
                .hasPathSatisfying("$.scene.summary", v -> assertThat(v).isEqualTo("S1 요약"))
                .hasPathSatisfying("$.scene.dialogue[0].text", v -> assertThat(v).isEqualTo("S1 대사"))
                .hasPathSatisfying("$.scene.choices.length()", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.scene.choices[0].key", v -> assertThat(v).isEqualTo("A"))
                .hasPathSatisfying("$.scene.ending", v -> assertThat(v).isNull())
                .hasPathSatisfying("$.progress.choicesMade", v -> assertThat(v).isEqualTo(0))
                .hasPathSatisfying("$.progress.totalChoices", v -> assertThat(v).isEqualTo(2));
        assertThat(eventLogRepository.findAll()).extracting(EventLog::getEventType).containsExactly(EventType.START);
    }

    @Test
    void 시작과_세션_조회_응답에_작품_정보가_있어_새로고침해도_테마와_나가기_링크를_알_수_있다() {
        long sessionId = sessionId(start(me));
        em.clear();

        queryCounter.reset();
        MvcTestResult get = mvc.get().uri("/api/sessions/{id}", sessionId)
                .header("X-Visitor-Id", me.getId().toString())
                .exchange();
        long queries = queryCounter.count();

        assertThat(get)
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.episode.episodeId", v -> assertThat(v).isEqualTo(f.episode.getId().intValue()))
                .hasPathSatisfying("$.episode.storyId", v -> assertThat(v).isEqualTo(f.story.getId().intValue()))
                .hasPathSatisfying("$.episode.storyTitle", v -> assertThat(v).isEqualTo("우산 하나 거리"))
                .hasPathSatisfying("$.episode.primaryGenre", v -> assertThat(v).isEqualTo("ROMANCE"))
                .hasPathSatisfying("$.episode.episodeNo", v -> assertThat(v).isEqualTo(1));
        // 방문자 확인 + 세션(장면·회차·작품·장르 fetch join) + 선택지 + 선택 수. 작품·장르를 따로 조회하지 않음
        assertThat(queries).isEqualTo(4);
    }

    @Test
    void 비공개_회차는_시작할_수_없다() {
        PlayFixture draft = PlayFixture.create(em, false);
        assertThat(mvc.post().uri("/api/episodes/{id}/sessions", draft.episode.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("EPISODE_NOT_FOUND"));
    }

    @Test
    void 무료인_2화는_구매_확인에_막히지_않는다() {
        Episode ep2 = publishedEpisode(2);

        // 결제가 아니라 "앞 화를 끝내야 함"으로만 막힘 (이어지는 회차는 EpisodeContinuationApiTest)
        assertThat(startEpisode(me, ep2.getId()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("PREVIOUS_EPISODE_NOT_FINISHED"));
    }

    @Test
    void 유료_회차는_구매_기능이_생기기_전까지_시작할_수_없고_세션도_만들지_않는다() {
        Episode ep3 = publishedEpisode(3);

        assertThat(startEpisode(me, ep3.getId()))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("EPISODE_NOT_PURCHASED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM play_session WHERE episode_id = ?",
                Long.class, ep3.getId())).isZero();
    }

    @Test
    void 방문자_헤더가_없으면_401() {
        assertThat(mvc.post().uri("/api/episodes/{id}/sessions", f.episode.getId()))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 선택하면_비율과_경로와_다음_장면을_준다() {
        long sessionId = sessionId(start(me));

        assertThat(choose(me, sessionId, f.s1A.getId()))
                .hasStatusOk()
                .bodyJson()
                // 집계 전이라 내 선택 1표만 반영
                .hasPathSatisfying("$.result.totalPicks", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.result.options[0].percent", v -> assertThat(v).isEqualTo(100))
                .hasPathSatisfying("$.result.options[0].mine", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.result.options[1].percent", v -> assertThat(v).isEqualTo(0))
                .hasPathSatisfying("$.path", v -> assertThat(v).isEqualTo(List.of("S1", "S2-A")))
                .hasPathSatisfying("$.nextScene.code", v -> assertThat(v).isEqualTo("S2-A"))
                .hasPathSatisfying("$.nextScene.choices.length()", v -> assertThat(v).isEqualTo(0)) // 자동 진행 장면
                .hasPathSatisfying("$.progress.choicesMade", v -> assertThat(v).isEqualTo(1));
    }

    @Test
    void 선택_비율은_집계된_수에_내_선택을_더해_합이_100() {
        jdbc.update("INSERT INTO choice_stat (choice_id, pick_count, updated_at) VALUES (?, 2, NOW(6)), (?, 1, NOW(6))",
                f.s1A.getId(), f.s1B.getId());
        long sessionId = sessionId(start(me));

        assertThat(choose(me, sessionId, f.s1B.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.result.totalPicks", v -> assertThat(v).isEqualTo(4))
                .hasPathSatisfying("$.result.options[0].percent", v -> assertThat(v).isEqualTo(50))
                .hasPathSatisfying("$.result.options[1].percent", v -> assertThat(v).isEqualTo(50))
                .hasPathSatisfying("$.result.options[1].mine", v -> assertThat(v).isEqualTo(true));
    }

    @Test
    void 자동_진행_장면은_advance로_넘어가고_선택지가_있는_장면은_넘어갈_수_없다() {
        long sessionId = sessionId(start(me));
        choose(me, sessionId, f.s1A.getId());

        assertThat(advance(me, sessionId))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.scene.code", v -> assertThat(v).isEqualTo("S3"))
                .hasPathSatisfying("$.scene.choices.length()", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.progress.choicesMade", v -> assertThat(v).isEqualTo(1)); // 선택 횟수 그대로

        assertThat(advance(me, sessionId))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_NOT_AUTO_ADVANCE"));
    }

    @Test
    void 엔딩에_도달하면_엔딩_정보를_주고_세션이_끝난다() {
        long sessionId = playToE1(me);

        assertThat(mvc.get().uri("/api/sessions/{id}", sessionId).header("X-Visitor-Id", me.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.scene.code", v -> assertThat(v).isEqualTo("E1"))
                .hasPathSatisfying("$.scene.ending.title", v -> assertThat(v).isEqualTo("우산 하나 거리"))
                .hasPathSatisfying("$.scene.ending.endingNo", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.scene.ending.totalEndings", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.scene.ending.isNew", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.scene.ending.reachedPercent", v -> assertThat(v).isEqualTo(100))
                .hasPathSatisfying("$.progress.choicesMade", v -> assertThat(v).isEqualTo(2));

        assertThat(choose(me, sessionId, f.s3B.getId()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SESSION_FINISHED"));
        assertThat(eventLogRepository.findAll()).extracting(EventLog::getEventType)
                .containsExactly(EventType.START, EventType.CHOICE, EventType.CHOICE, EventType.ENDING);
    }

    @Test
    void 마지막_선택의_응답에_엔딩과_전체_경로가_있다() {
        long sessionId = sessionId(start(me));
        choose(me, sessionId, f.s1B.getId());
        advance(me, sessionId);

        assertThat(choose(me, sessionId, f.s3A.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.path", v -> assertThat(v).isEqualTo(List.of("S1", "S2-B", "S3", "E1")))
                .hasPathSatisfying("$.nextScene.ending.code", v -> assertThat(v).isEqualTo("E1"))
                .hasPathSatisfying("$.nextScene.choices.length()", v -> assertThat(v).isEqualTo(0));
    }

    @Test
    void 엔딩_번호는_회차_엔딩을_장면_코드_순으로_센_순서() {
        long sessionId = sessionId(start(me));
        choose(me, sessionId, f.s1A.getId());
        advance(me, sessionId);

        assertThat(choose(me, sessionId, f.s3B.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.nextScene.ending.code", v -> assertThat(v).isEqualTo("E2"))
                .hasPathSatisfying("$.nextScene.ending.endingNo", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.nextScene.ending.totalEndings", v -> assertThat(v).isEqualTo(2));
    }

    @Test
    void 같은_엔딩을_다시_보면_isNew가_false이고_도달_비율은_전체_플레이_기준() {
        playToE1(me);
        playToE2(other);
        endingStatAggregator.recount(LocalDateTime.now()); // 1분마다 도는 집계 (E1 1번, E2 1번)
        long second = playToE1(me); // 아직 집계 전이라 내 1번을 더함

        assertThat(mvc.get().uri("/api/sessions/{id}", second).header("X-Visitor-Id", me.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.scene.ending.isNew", v -> assertThat(v).isEqualTo(false))
                .hasPathSatisfying("$.scene.ending.reachedPercent", v -> assertThat(v).isEqualTo(67)); // 3번 중 2번
    }

    @Test
    void 현재_장면의_선택지가_아니면_400() {
        long sessionId = sessionId(start(me));

        assertThat(choose(me, sessionId, f.s3A.getId())) // S1에서 S3의 선택지로 건너뛰기
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("CHOICE_NOT_IN_CURRENT_SCENE"));
        assertThat(choose(me, sessionId, 999_999L))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 다른_방문자의_세션은_조회도_선택도_할_수_없다() {
        long mySession = sessionId(start(me));

        assertThat(mvc.get().uri("/api/sessions/{id}", mySession).header("X-Visitor-Id", other.getId().toString()))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SESSION_NOT_OWNED"));
        assertThat(choose(other, mySession, f.s1A.getId()))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(advance(other, mySession))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/sessions/{id}", 999_999).header("X-Visitor-Id", me.getId().toString()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SESSION_NOT_FOUND"));
    }

    @Test
    void 이어보기는_끝나지_않은_내_최근_세션을_주고_없으면_204() {
        long sessionId = sessionId(start(me));
        choose(me, sessionId, f.s1A.getId());

        assertThat(current(me))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.sessionId", v -> assertThat(v).isEqualTo((int) sessionId))
                .hasPathSatisfying("$.currentSceneCode", v -> assertThat(v).isEqualTo("S2-A"))
                .hasPathSatisfying("$.choicesMade", v -> assertThat(v).isEqualTo(1));
        assertThat(current(other)).hasStatus(HttpStatus.NO_CONTENT);

        advance(me, sessionId);
        choose(me, sessionId, f.s3A.getId());
        assertThat(current(me)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void choiceId가_없으면_400() {
        long sessionId = sessionId(start(me));
        assertThat(mvc.post().uri("/api/sessions/{id}/choices", sessionId)
                .header("X-Visitor-Id", me.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("INVALID_REQUEST"));
    }

    private MvcTestResult start(Visitor visitor) {
        return mvc.post().uri("/api/episodes/{id}/sessions", f.episode.getId())
                .header("X-Visitor-Id", visitor.getId().toString())
                .exchange();
    }

    private MvcTestResult startEpisode(Visitor visitor, long episodeId) {
        return mvc.post().uri("/api/episodes/{id}/sessions", episodeId)
                .header("X-Visitor-Id", visitor.getId().toString())
                .exchange();
    }

    /** 픽스처 작품에 장면 하나짜리 공개 회차를 더함 (시작 가능 여부만 볼 때) */
    private Episode publishedEpisode(int episodeNo) {
        Story story = em.find(Story.class, f.story.getId());
        Episode episode = new Episode(story, episodeNo, episodeNo + "화");
        em.persist(episode);
        Scene start = new Scene(episode, "S1", List.of(new DialogueLine(null, "대사")));
        em.persist(start);
        episode.changeStartScene(start);
        episode.publish(0, 0, LocalDateTime.now());
        em.flush();
        em.clear();
        return episode;
    }

    private MvcTestResult choose(Visitor visitor, long sessionId, long choiceId) {
        return mvc.post().uri("/api/sessions/{id}/choices", sessionId)
                .header("X-Visitor-Id", visitor.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"choiceId\": " + choiceId + "}")
                .exchange();
    }

    private MvcTestResult advance(Visitor visitor, long sessionId) {
        return mvc.post().uri("/api/sessions/{id}/advance", sessionId)
                .header("X-Visitor-Id", visitor.getId().toString())
                .exchange();
    }

    private MvcTestResult current(Visitor visitor) {
        return mvc.get().uri("/api/episodes/{id}/sessions/current", f.episode.getId())
                .header("X-Visitor-Id", visitor.getId().toString())
                .exchange();
    }

    private long playToE1(Visitor visitor) {
        long sessionId = sessionId(start(visitor));
        choose(visitor, sessionId, f.s1A.getId());
        advance(visitor, sessionId);
        choose(visitor, sessionId, f.s3A.getId());
        return sessionId;
    }

    private long playToE2(Visitor visitor) {
        long sessionId = sessionId(start(visitor));
        choose(visitor, sessionId, f.s1B.getId());
        advance(visitor, sessionId);
        choose(visitor, sessionId, f.s3B.getId());
        return sessionId;
    }

    private static long sessionId(MvcTestResult result) {
        try {
            String body = result.getResponse().getContentAsString();
            return Long.parseLong(body.replaceAll("(?s).*\"sessionId\":(\\d+).*", "$1"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
