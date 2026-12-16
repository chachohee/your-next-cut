package com.yournextcut.play;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.genre.Genre;
import com.yournextcut.story.Choice;
import com.yournextcut.story.DialogueLine;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeEntry;
import com.yournextcut.story.MediaType;
import com.yournextcut.story.Scene;
import com.yournextcut.story.Story;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 이어지는 회차 (Notion P-22, erd.md "이어지는 회차")
 * <pre>
 * 1화(공개): S1 ─A→ E1 (회차 결말)
 *               └B→ E2 (회차 결말)
 * 2화(공개 전): T1 ─A→ F1 (최종 엔딩)     연결: E1 → T1, E2 → T2
 *              T2 ─A→ F2 (최종 엔딩)
 * </pre>
 */
@IntegrationTest
class EpisodeContinuationApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ObjectMapper objectMapper;

    Story story;
    Episode ep1;
    Episode ep2;
    Scene s1;
    Scene e1;
    Scene e2;
    Choice s1A;
    Choice s1B;
    Scene t1;
    Scene t2;
    Visitor me;

    @BeforeEach
    void setUp() {
        Genre mystery = em.createQuery("SELECT g FROM Genre g WHERE g.code = 'MYSTERY'", Genre.class)
                .getSingleResult();
        story = new Story("이어지는 사건", "1화의 결말이 2화의 시작이 된다", mystery);
        story.publish();
        em.persist(story);

        ep1 = new Episode(story, 1, "1화");
        em.persist(ep1);
        s1 = scene(ep1, "S1");
        e1 = scene(ep1, "E1");
        e2 = scene(ep1, "E2");
        e1.markAsEnding("범인을 놓쳤다", null, null, false, true);
        e2.markAsEnding("단서를 챙겼다", null, null, false, true);
        s1A = choice(s1, e1, "A", 1);
        s1B = choice(s1, e2, "B", 2);
        ep1.changeStartScene(s1);
        ep1.publish(1, 2, LocalDateTime.now());

        ep2 = new Episode(story, 2, "2화");
        em.persist(ep2);
        t1 = scene(ep2, "T1");
        t2 = scene(ep2, "T2");
        Scene f1 = scene(ep2, "F1");
        Scene f2 = scene(ep2, "F2");
        f1.markAsEnding("진범", null, null, false);
        f2.markAsEnding("미궁", null, null, false);
        choice(t1, f1, "A", 1);
        choice(t2, f2, "A", 1);
        ep2.changeStartScene(t1);

        me = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(me);
        em.flush();
        em.clear();
    }

    // ---- 관리자: 연결과 공개 검증

    @Test
    void 관리자는_앞_화의_회차_결말마다_시작_장면을_연결하고_공개할_수_있다() {
        assertThat(mvc.get().uri("/api/admin/episodes/{id}/entries", ep2.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.prevEpisode.episodeNo", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.endings[*].code", v -> assertThat(v).isEqualTo(List.of("E1", "E2")))
                .hasPathSatisfying("$.endings[0].startSceneId", v -> assertThat(v).isNull());

        assertThat(putEntries(ep2, e1, t1, e2, t2)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/entries", ep2.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.endings[0].startSceneId", v -> assertThat(v).isEqualTo(t1.getId().intValue()))
                .hasPathSatisfying("$.endings[1].startSceneId", v -> assertThat(v).isEqualTo(t2.getId().intValue()));
        // T2는 회차 시작 장면(T1)에서 갈 수 없지만, E2에서 이어지는 시작 장면이라 도달 가능
        assertThat(mvc.post().uri("/api/admin/episodes/{id}/publish", ep2.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.choiceCount", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.endingCount", v -> assertThat(v).isEqualTo(2));
    }

    @Test
    void 연결되지_않은_앞_화_결말이_있으면_공개할_수_없다() {
        putEntries(ep2, e1, t1);

        assertThat(mvc.post().uri("/api/admin/episodes/{id}/publish", ep2.getId()).with(admin()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.checks[?(@.rule == 'ENTRIES_CONNECTED')].passed",
                        v -> assertThat(v).isEqualTo(List.of(false)))
                .hasPathSatisfying("$.checks[?(@.rule == 'ENTRIES_CONNECTED')].detail",
                        v -> assertThat(v).isEqualTo(List.of("시작 장면이 연결되지 않은 1화 결말: E2")))
                // T2는 이어지는 결말이 없어 도달할 수 없음
                .hasPathSatisfying("$.checks[?(@.rule == 'ALL_REACHABLE')].detail",
                        v -> assertThat(v).isEqualTo(List.of("도달할 수 없는 장면: T2, F2")));
    }

    @Test
    void 앞_화의_엔딩이_모두_최종_엔딩이면_2화를_공개할_수_없다_단편() {
        jdbc.update("UPDATE scene SET is_episode_end = FALSE WHERE episode_id = ?", ep1.getId());

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/validation", ep2.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.valid", v -> assertThat(v).isEqualTo(false))
                .hasPathSatisfying("$.checks[?(@.rule == 'ENTRIES_CONNECTED')].detail",
                        v -> assertThat(v).isEqualTo(List.of("1화에 다음 화로 이어지는 회차 결말이 없음")));
    }

    @Test
    void 앞_화가_공개_전이면_다음_화를_공개할_수_없다() {
        jdbc.update("UPDATE episode SET status = 'DRAFT' WHERE id = ?", ep1.getId());
        putEntries(ep2, e1, t1, e2, t2);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/validation", ep2.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.checks[?(@.rule == 'ENTRIES_CONNECTED')].detail",
                        v -> assertThat(v).isEqualTo(List.of("1화를 먼저 공개해야 함")));
    }

    @Test
    void 연결은_앞_화의_회차_결말과_이_회차의_장면만_쓸_수_있다() {
        // 시작 장면 자리에 앞 화 장면
        assertThat(putEntries(ep2, e1, s1))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_NOT_IN_EPISODE"));
        // 결말 자리에 결말이 아닌 장면
        assertThat(putEntries(ep2, s1, t1))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_NOT_IN_EPISODE"));
    }

    @Test
    void 공개된_회차의_결말을_최종_엔딩으로_바꿀_수_없다() {
        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", e1.getId()).with(admin())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "E1", "summary": "E1 요약", "dialogue": [{"text": "E1 대사"}],
                         "ending": {"title": "범인을 놓쳤다", "hint": null, "result": null, "hidden": false,
                                    "episodeEnd": false}}
                        """))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("EPISODE_PUBLISHED"));
    }

    @Test
    void 연결된_장면을_지우면_연결도_같이_지워진다() {
        jdbc.update("UPDATE episode SET status = 'DRAFT' WHERE id = ?", ep1.getId());
        putEntries(ep2, e1, t1, e2, t2);
        em.flush();
        em.clear(); // 요청마다 트랜잭션이 따로인 운영과 같게

        // 앞 화 결말(E1)은 서비스가, 다음 화 시작 장면(T2)은 DB(ON DELETE CASCADE)가 지움
        assertThat(mvc.delete().uri("/api/admin/scenes/{id}", e1.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.delete().uri("/api/admin/scenes/{id}", t2.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush(); // JdbcTemplate 조회는 JPA가 미뤄 둔 DELETE를 먼저 보내지 않음
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM episode_entry WHERE episode_id = ?", Long.class,
                ep2.getId())).isZero();
    }

    // ---- 플레이

    @Test
    void 앞_화를_끝내지_않았으면_다음_화를_시작할_수_없다() {
        publishEp2();

        assertThat(start(ep2))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("PREVIOUS_EPISODE_NOT_FINISHED"));
    }

    @Test
    void 앞_화의_결말에_따라_다음_화의_시작_장면이_정해지고_가장_최근_결말을_따른다() {
        publishEp2();

        long first = playEp1(s1A); // E1
        JsonNode next = json(start(ep2));
        assertThat(next.at("/scene/code").asString()).isEqualTo("T1");
        assertThat(prevSessionOf(next.at("/sessionId").asLong())).isEqualTo(first);

        long second = playEp1(s1B); // 다시 해서 E2
        next = json(start(ep2));
        assertThat(next.at("/scene/code").asString()).isEqualTo("T2");
        assertThat(prevSessionOf(next.at("/sessionId").asLong())).isEqualTo(second);
    }

    @Test
    void 회차_결말_화면은_다음_화로_이어진다고_알려준다() {
        long sessionId = json(start(ep1)).at("/sessionId").asLong();
        // 2화 공개 전: 다음 화 id 없음 → "다음 화 준비 중"
        assertThat(choose(sessionId, s1A))
                .bodyJson()
                .hasPathSatisfying("$.nextScene.ending.episodeEnd", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.nextScene.ending.nextEpisode", v -> assertThat(v).isNull());

        publishEp2();
        assertThat(mvc.get().uri("/api/sessions/{id}", sessionId).header("X-Visitor-Id", me.getId().toString()))
                .bodyJson()
                .hasPathSatisfying("$.scene.ending.nextEpisode.id", v -> assertThat(v).isEqualTo(ep2.getId().intValue()))
                .hasPathSatisfying("$.scene.ending.nextEpisode.episodeNo", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.scene.ending.nextEpisode.free", v -> assertThat(v).isEqualTo(true));
    }

    @Test
    void 엔딩_도감에는_최종_엔딩만_나온다() {
        publishEp2();
        playEp1(s1A);

        assertThat(mvc.get().uri("/api/me/endings?storyId={id}", story.getId())
                .header("X-Visitor-Id", me.getId().toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.endings[*].code", v -> assertThat(v).isEqualTo(List.of("F1", "F2")))
                .hasPathSatisfying("$.found", v -> assertThat(v).isEqualTo(0));
    }

    @Test
    void 이어진_세션이_있어도_내_기록을_모두_지울_수_있다() {
        publishEp2();
        playEp1(s1A);
        start(ep2);

        assertThat(mvc.delete().uri("/api/me").header("X-Visitor-Id", me.getId().toString()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM play_session WHERE visitor_id = ?", Long.class,
                me.getId().toString())).isZero();
    }

    // ---- 도우미

    private Scene scene(Episode episode, String code) {
        List<DialogueLine> dialogue = List.of(new DialogueLine(null, code + " 대사"));
        Scene scene = new Scene(episode, code, dialogue);
        scene.changeText(code + " 요약", dialogue, null, null);
        scene.changeMedia("scenes/" + code.toLowerCase() + ".webp", MediaType.IMAGE);
        em.persist(scene);
        return scene;
    }

    private Choice choice(Scene from, Scene to, String key, int order) {
        Choice choice = new Choice(from, to, key, key + " 고르기", order);
        em.persist(choice);
        return choice;
    }

    private void publishEp2() {
        Episode episode = em.find(Episode.class, ep2.getId());
        em.persist(new EpisodeEntry(episode, em.find(Scene.class, e1.getId()), em.find(Scene.class, t1.getId())));
        em.persist(new EpisodeEntry(episode, em.find(Scene.class, e2.getId()), em.find(Scene.class, t2.getId())));
        episode.publish(1, 2, LocalDateTime.now());
        em.flush();
        em.clear();
    }

    private MvcTestResult putEntries(Episode episode, Scene... pairs) {
        StringBuilder body = new StringBuilder("{\"entries\": [");
        for (int i = 0; i < pairs.length; i += 2) {
            body.append(i == 0 ? "" : ",").append("{\"prevEndSceneId\": ").append(pairs[i].getId())
                    .append(", \"startSceneId\": ").append(pairs[i + 1].getId()).append('}');
        }
        body.append("]}");
        return mvc.put().uri("/api/admin/episodes/{id}/entries", episode.getId()).with(admin())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(body.toString())
                .exchange();
    }

    private MvcTestResult start(Episode episode) {
        return mvc.post().uri("/api/episodes/{id}/sessions", episode.getId())
                .header("X-Visitor-Id", me.getId().toString())
                .exchange();
    }

    private MvcTestResult choose(long sessionId, Choice choice) {
        return mvc.post().uri("/api/sessions/{id}/choices", sessionId)
                .header("X-Visitor-Id", me.getId().toString())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"choiceId\": " + choice.getId() + "}")
                .exchange();
    }

    /** 1화를 처음부터 이 선택지로 끝냄. 세션 id */
    private long playEp1(Choice choice) {
        long sessionId = json(start(ep1)).at("/sessionId").asLong();
        assertThat(choose(sessionId, choice)).hasStatusOk();
        return sessionId;
    }

    private Long prevSessionOf(long sessionId) {
        return jdbc.queryForObject("SELECT prev_session_id FROM play_session WHERE id = ?", Long.class, sessionId);
    }

    private JsonNode json(MvcTestResult result) {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }
}
