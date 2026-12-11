package com.yournextcut.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.event.EventLog;
import com.yournextcut.event.EventLogRepository;
import com.yournextcut.event.EventType;
import com.yournextcut.story.AnswerType;
import com.yournextcut.story.Hotspot;
import com.yournextcut.story.Scene;
import com.yournextcut.story.SceneLock;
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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * 조사 장면 (api.md 3.9-2, investigation.md). PlayFixture의 S2-A(자동 진행 → S3)에 자물쇠를 붙임
 * <pre>
 * S1 ─A→ S2-A[자물쇠 7211] ─(정답)→ S3 ─A→ E1
 *    └B→ S2-B ─(자동)──────────┘    └B→ E2
 * </pre>
 */
@IntegrationTest
class PlayInvestigationApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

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
        f.s2a.changeInvestigation(List.of(
                new Hotspot("금고 위 포스트잇", 40, 15, 15, 8, null, "비번 = 회장 생일, 거꾸로"),
                new Hotspot("사진 액자", 62, 30, 14, 10, "scenes/frame-back.webp", "민서 11월 27일")),
                new SceneLock(AnswerType.DIGITS, "7211", "금고 비밀번호 4자리", 40, 24, 18, 12,
                        List.of("포스트잇을 봐", "1127을 거꾸로")));
        me = Visitor.create(null, null, null, LocalDateTime.now());
        other = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(me);
        em.persist(other);
        em.flush();
        em.clear();
    }

    @Test
    void 조사_장면에는_단서와_자물쇠를_주고_정답은_응답에_없다() {
        long sessionId = sessionId(start(me));
        assertThat(start(me)).bodyJson()
                .hasPathSatisfying("$.scene.investigation", v -> assertThat(v).isNull());

        MvcTestResult toLocked = choose(me, sessionId, f.s1A.getId());
        assertThat(toLocked)
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.nextScene.investigation.hotspots.length()", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.nextScene.investigation.hotspots[1].no", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.nextScene.investigation.hotspots[1].mediaUrl",
                        v -> assertThat(v).asString().endsWith("/scenes/frame-back.webp"))
                .hasPathSatisfying("$.nextScene.investigation.lock.answerType", v -> assertThat(v).isEqualTo("DIGITS"))
                .hasPathSatisfying("$.nextScene.investigation.lock.answerLength", v -> assertThat(v).isEqualTo(4))
                .hasPathSatisfying("$.nextScene.investigation.lock.hints.length()", v -> assertThat(v).isEqualTo(2));
        assertNoAnswer(toLocked);

        em.clear();
        queryCounter.reset();
        MvcTestResult get = mvc.get().uri("/api/sessions/{id}", sessionId)
                .header("X-Visitor-Id", me.getId().toString()).exchange();
        assertThat(get).hasStatusOk();
        assertNoAnswer(get);
        // 단서·자물쇠는 장면 행의 JSON 칸이라 쿼리가 늘지 않음 (PlayApiTest와 같은 4번)
        assertThat(queryCounter.count()).isEqualTo(4);
    }

    @Test
    void 자물쇠_장면은_자동_진행으로_건너뛸_수_없다() {
        long sessionId = toLockedScene();
        assertThat(advance(me, sessionId))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_LOCKED"));
    }

    @Test
    void 틀리면_correct_false만_주고_세션은_그대로다() {
        long sessionId = toLockedScene();

        assertThat(unlock(me, sessionId, "1127"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.correct", v -> assertThat(v).isEqualTo(false))
                .doesNotHavePath("$.scene");
        assertThat(mvc.get().uri("/api/sessions/{id}", sessionId).header("X-Visitor-Id", me.getId().toString()))
                .bodyJson()
                .hasPathSatisfying("$.scene.code", v -> assertThat(v).isEqualTo("S2-A"));

        EventLog event = eventLogRepository.findAll().stream()
                .filter(e -> e.getEventType() == EventType.UNLOCK).findFirst().orElseThrow();
        assertThat(event.getPayload()).containsEntry("correct", false).doesNotContainKey("answer");
        assertThat(String.valueOf(event.getPayload().get("sceneId"))).isEqualTo(String.valueOf(f.s2a.getId()));
    }

    @Test
    void 맞히면_다음_장면으로_간다_공백은_무시() {
        long sessionId = toLockedScene();

        assertThat(unlock(me, sessionId, "72 11"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.correct", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.sessionId", v -> assertThat(v).isEqualTo((int) sessionId))
                .hasPathSatisfying("$.scene.code", v -> assertThat(v).isEqualTo("S3"))
                .hasPathSatisfying("$.progress.choicesMade", v -> assertThat(v).isEqualTo(1));
        // 이미 지나간 자물쇠: 지금 장면(S3)은 자물쇠가 없음
        assertThat(unlock(me, sessionId, "7211"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_NOT_LOCKED"));
    }

    @Test
    void 남의_세션은_풀_수_없다() {
        long sessionId = toLockedScene();
        assertThat(unlock(other, sessionId, "7211"))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SESSION_NOT_OWNED"));
    }

    @Test
    void 답이_없으면_400() {
        long sessionId = toLockedScene();
        assertThat(mvc.post().uri("/api/sessions/{id}/unlock", sessionId)
                .header("X-Visitor-Id", me.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("INVALID_REQUEST"));
    }

    private static void assertNoAnswer(MvcTestResult result) {
        try {
            String body = result.getResponse().getContentAsString();
            assertThat(body).doesNotContain("7211").doesNotContain("\"answer\"");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private long toLockedScene() {
        long sessionId = sessionId(start(me));
        choose(me, sessionId, f.s1A.getId());
        return sessionId;
    }

    private MvcTestResult start(Visitor visitor) {
        return mvc.post().uri("/api/episodes/{id}/sessions", f.episode.getId())
                .header("X-Visitor-Id", visitor.getId().toString())
                .exchange();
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

    private MvcTestResult unlock(Visitor visitor, long sessionId, String answer) {
        return mvc.post().uri("/api/sessions/{id}/unlock", sessionId)
                .header("X-Visitor-Id", visitor.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\": \"" + answer + "\"}")
                .exchange();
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
