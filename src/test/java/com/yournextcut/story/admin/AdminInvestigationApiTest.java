package com.yournextcut.story.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.story.Scene;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.MediaFixture;
import com.yournextcut.support.PlayFixture;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * 조사 장면 저장·검증 (api.md 4.1-1, 4.2)
 * <pre>
 * S1 ─A→ S2-A ─(자동)→ S3 ─A→ E1
 *    └B→ S2-B ─(자동)┘    └B→ E2
 * </pre>
 */
@IntegrationTest
class AdminInvestigationApiTest {

    private static final String HOTSPOT = """
            {"label": "사진 액자", "x": 62, "y": 30, "width": 14, "height": 10, "mediaKey": null, "text": "민서 11월 27일"}""";
    private static final String LOCK = """
            {"answerType": "DIGITS", "answer": "7211", "prompt": "금고 비밀번호 4자리",
             "x": 40, "y": 24, "width": 18, "height": 12, "hints": ["포스트잇을 봐"]}""";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Test
    void 저장하면_에디터_화면에_단서와_정답까지_나온다() {
        PlayFixture f = PlayFixture.create(em, false);

        assertThat(put(f.s2a, body(HOTSPOT, LOCK))).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", f.episode.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.scenes[1].hotspots[0].label", v -> assertThat(v).isEqualTo("사진 액자"))
                .hasPathSatisfying("$.scenes[1].hotspots[0].text", v -> assertThat(v).isEqualTo("민서 11월 27일"))
                .hasPathSatisfying("$.scenes[1].lock.answer", v -> assertThat(v).isEqualTo("7211"))
                .hasPathSatisfying("$.scenes[0].hotspots.length()", v -> assertThat(v).isEqualTo(0))
                .hasPathSatisfying("$.scenes[0].lock", v -> assertThat(v).isNull());

        assertThat(put(f.s2a, body("", "null"))).hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();
        Scene cleared = em.find(Scene.class, f.s2a.getId());
        assertThat(cleared.getHotspots()).isNull();
        assertThat(cleared.isLocked()).isFalse();
    }

    @Test
    void 그림_밖으로_나가는_영역이나_숫자가_아닌_숫자_정답은_400() {
        PlayFixture f = PlayFixture.create(em, false);

        assertThat(put(f.s2a, body(HOTSPOT.replace("\"x\": 62", "\"x\": 95"), "null")))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.detail", v -> assertThat(v).asString().contains("사진 액자"));
        assertThat(put(f.s2a, body("", LOCK.replace("\"7211\"", "\"72a1\""))))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(f.s2a, body("", LOCK.replace("\"7211\"", "\"   \""))))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 공개된_회차는_내용만_바꾸고_자물쇠를_붙이거나_뗄_수_없다() {
        PlayFixture f = PlayFixture.create(em, false);
        assertThat(put(f.s2a, body(HOTSPOT, LOCK))).hasStatus(HttpStatus.NO_CONTENT);
        f.episode.publish(2, 2, LocalDateTime.now());
        em.flush();

        assertThat(put(f.s2a, body(HOTSPOT.replace("민서", "한민서"), LOCK.replace("7211", "7212"))))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put(f.s2a, body(HOTSPOT, "null")))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("EPISODE_PUBLISHED"));
        assertThat(put(f.s2b, body("", LOCK))).hasStatus(HttpStatus.CONFLICT);
        // 단서만 붙이는 것은 흐름을 바꾸지 않음
        assertThat(put(f.s2b, body(HOTSPOT, "null"))).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void 조사_장면이_없는_회차는_검증_규칙이_그대로_4개() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);
        assertThat(validation(f))
                .bodyJson()
                .hasPathSatisfying("$.checks.length()", v -> assertThat(v).isEqualTo(4));
    }

    @Test
    void 조사_장면_규칙_통과() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);
        put(f.s2a, body(HOTSPOT, LOCK));

        assertThat(validation(f))
                .bodyJson()
                .hasPathSatisfying("$.valid", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.checks.length()", v -> assertThat(v).isEqualTo(7))
                .hasPathSatisfying("$.checks[4].rule", v -> assertThat(v).isEqualTo("LOCK_HAS_NEXT"))
                .hasPathSatisfying("$.checks[5].rule", v -> assertThat(v).isEqualTo("HOTSPOT_IN_SAFE_AREA"))
                .hasPathSatisfying("$.checks[6].rule", v -> assertThat(v).isEqualTo("LOCK_HAS_HINT"));
    }

    @Test
    void 선택지_장면의_자물쇠_잘리는_영역_힌트_없는_자물쇠는_실패() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);
        put(f.s1, body("", LOCK));
        put(f.s2a, body(HOTSPOT.replace("\"x\": 62", "\"x\": 3"), LOCK.replace("[\"포스트잇을 봐\"]", "[]")));

        assertThat(validation(f))
                .bodyJson()
                .hasPathSatisfying("$.valid", v -> assertThat(v).isEqualTo(false))
                .hasPathSatisfying("$.checks[4].detail", v -> assertThat(v).asString().contains("S1"))
                .hasPathSatisfying("$.checks[5].detail", v -> assertThat(v).asString().contains("S2-A 사진 액자"))
                .hasPathSatisfying("$.checks[6].detail", v -> assertThat(v).isEqualTo("힌트 없는 자물쇠: S2-A"));
    }

    private MvcTestResult put(Scene scene, String json) {
        return mvc.put().uri("/api/admin/scenes/{id}/investigation", scene.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    /** 테스트는 요청들이 한 트랜잭션이라, 검증(JDBC)이 저장한 JSON 칸을 읽도록 먼저 DB에 보냄 */
    private MvcTestResult validation(PlayFixture f) {
        em.flush();
        return mvc.get().uri("/api/admin/episodes/{id}/validation", f.episode.getId()).with(admin()).exchange();
    }

    private static String body(String hotspot, String lock) {
        return "{\"hotspots\": [" + hotspot + "], \"lock\": " + lock + "}";
    }
}
