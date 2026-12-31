package com.yournextcut.story.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.story.Choice;
import com.yournextcut.story.ChoiceRepository;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.Scene;
import com.yournextcut.story.SceneRepository;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.support.QueryCounter;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * PlayFixture 그래프
 * <pre>
 * S1 ─A→ S2-A ─(자동)→ S3 ─A→ E1
 *    └B→ S2-B ─(자동)┘    └B→ E2
 * </pre>
 */
@IntegrationTest
class AdminGraphApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    SceneRepository sceneRepository;

    @Autowired
    ChoiceRepository choiceRepository;

    @Autowired
    EpisodeRepository episodeRepository;

    @Autowired
    QueryCounter queryCounter;

    @Test
    void 에디터_화면은_장면과_선택지를_쿼리_3번에() {
        PlayFixture f = PlayFixture.create(em, false);
        em.clear();
        queryCounter.reset();

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", f.episode.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> assertThat(v).isEqualTo("DRAFT"))
                .hasPathSatisfying("$.storyId", v -> assertThat(v).isEqualTo(f.story.getId().intValue()))
                .hasPathSatisfying("$.storyTitle", v -> assertThat(v).isEqualTo(f.story.getTitle()))
                .hasPathSatisfying("$.episodeNo", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$.startSceneId", v -> assertThat(v).isEqualTo(f.s1.getId().intValue()))
                .hasPathSatisfying("$.scenes.length()", v -> assertThat(v).isEqualTo(6))
                .hasPathSatisfying("$.scenes[1].code", v -> assertThat(v).isEqualTo("S2-A"))
                .hasPathSatisfying("$.scenes[1].nextSceneId", v -> assertThat(v).isEqualTo(f.s3.getId().intValue()))
                .hasPathSatisfying("$.scenes[4].endingTitle", v -> assertThat(v).isEqualTo("우산 하나 거리"))
                .hasPathSatisfying("$.choices.length()", v -> assertThat(v).isEqualTo(4))
                .hasPathSatisfying("$.choices[1].choiceKey", v -> assertThat(v).isEqualTo("B"));
        assertThat(queryCounter.count()).isEqualTo(3);
    }

    @Test
    void 빈_회차에_장면과_선택지를_만들면_버튼_글자는_서버가_매긴다() {
        PlayFixture f = PlayFixture.create(em, false);
        Episode empty = new Episode(f.story, 2, "2화");
        em.persist(empty);
        em.flush();

        Long s1 = createScene(empty.getId(), scene("S1", null, null));
        Long e1 = createScene(empty.getId(), scene("E1", null, ending("고백 성공", "NULL", false)));
        Long e2 = createScene(empty.getId(), scene("E2", null, ending("미룬 고백", "NULL", true)));

        assertThat(mvc.put().uri("/api/admin/episodes/{id}/start-scene", empty.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"sceneId\": " + s1 + "}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        createChoice(s1, e1, "고백한다").bodyJson()
                .hasPathSatisfying("$.choiceKey", v -> assertThat(v).isEqualTo("A"));
        createChoice(s1, e2, "미룬다").bodyJson()
                .hasPathSatisfying("$.choiceKey", v -> assertThat(v).isEqualTo("B"))
                .hasPathSatisfying("$.sortOrder", v -> assertThat(v).isEqualTo(2));

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", empty.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.startSceneId", v -> assertThat(v).isEqualTo(s1.intValue()))
                .hasPathSatisfying("$.scenes[2].isEnding", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.scenes[2].isHiddenEnding", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.choices.length()", v -> assertThat(v).isEqualTo(2));
    }

    @Test
    void 다른_회차의_장면은_연결할_수_없다() {
        PlayFixture mine = PlayFixture.create(em, false);
        PlayFixture other = PlayFixture.create(em, false);

        assertThat(mvc.post().uri("/api/admin/scenes/{id}/choices", mine.s3.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toSceneId\": " + other.e1.getId() + ", \"label\": \"남의 엔딩으로\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_NOT_IN_EPISODE"));
        assertThat(mvc.put().uri("/api/admin/episodes/{id}/start-scene", mine.episode.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"sceneId\": " + other.s1.getId() + "}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", mine.s2a.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(scene("S2-A", other.s3.getId(), null)))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 같은_회차에_같은_장면_번호는_409() {
        PlayFixture f = PlayFixture.create(em, false);

        assertThat(mvc.post().uri("/api/admin/episodes/{id}/scenes", f.episode.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(scene("S3", null, null)))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_CODE_DUPLICATE"));
        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s2a.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(scene("S2-B", f.s3.getId(), null)))
                .hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void 선택지를_지우면_남은_선택지를_A부터_다시_매긴다() {
        PlayFixture f = PlayFixture.create(em, false);

        assertThat(mvc.delete().uri("/api/admin/choices/{id}", f.s1A.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);

        Choice left = choiceRepository.findByFromSceneIdOrderBySortOrder(f.s1.getId()).getFirst();
        assertThat(left.getLabel()).isEqualTo("모른 척 먼저 간다");
        assertThat(left.getChoiceKey()).isEqualTo("A");
        assertThat(left.getSortOrder()).isEqualTo(1);
    }

    @Test
    void 선택지_순서를_바꾸면_글자도_따라_바뀌고_빠진_id가_있으면_400() {
        PlayFixture f = PlayFixture.create(em, false);

        assertThat(mvc.put().uri("/api/admin/scenes/{id}/choice-order", f.s3.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"choiceIds\": [" + f.s3B.getId() + ", " + f.s3A.getId() + "]}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        List<Choice> ordered = choiceRepository.findByFromSceneIdOrderBySortOrder(f.s3.getId());
        assertThat(ordered).extracting(Choice::getLabel).containsExactly("축제 날로 미룬다", "지금 고백한다");
        assertThat(ordered).extracting(Choice::getChoiceKey).containsExactly("A", "B");

        assertThat(mvc.put().uri("/api/admin/scenes/{id}/choice-order", f.s3.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"choiceIds\": [" + f.s3A.getId() + ", " + f.s1A.getId() + "]}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 장면을_지우면_연결된_선택지와_자동_진행이_같이_정리된다() {
        PlayFixture f = PlayFixture.create(em, false);

        assertThat(mvc.delete().uri("/api/admin/scenes/{id}", f.s3.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.delete().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();

        assertThat(sceneRepository.findByEpisodeIdOrderById(f.episode.getId()))
                .extracting(Scene::getCode).containsExactly("S2-A", "S2-B", "E1", "E2");
        assertThat(sceneRepository.findById(f.s2a.getId()).orElseThrow().getNextScene()).isNull();
        assertThat(choiceRepository.findByEpisodeId(f.episode.getId())).isEmpty();
        assertThat(episodeRepository.findById(f.episode.getId()).orElseThrow().getStartScene()).isNull();
    }

    @Test
    void 대사에_스크립트를_넣어도_글자_그대로_저장하고_돌려준다() {
        PlayFixture f = PlayFixture.create(em, false);
        String script = "<script>alert(1)</script>";

        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "S1", "dialogue": [{"speaker": "<b>민지</b>", "text": "%s"}]}
                        """.formatted(script)))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", f.episode.getId()).with(admin()))
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .hasPathSatisfying("$.scenes[0].dialogue[0].text", v -> assertThat(v).isEqualTo(script));
    }

    @Test
    void 대사_줄마다_그림을_붙이면_그_줄부터_바꿔_보여줄_주소를_준다() {
        PlayFixture f = PlayFixture.create(em, true); // 공개 뒤에도 그림은 바꿀 수 있음 (문구·미디어)

        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "S1", "dialogue": [{"text": "첫 줄"},
                          {"speaker": "하진", "text": "둘째 줄", "mediaKey": "scenes/s1-hajin.webp"}]}
                        """))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", f.episode.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.scenes[0].dialogue[0].mediaKey", v -> assertThat(v).isNull())
                .hasPathSatisfying("$.scenes[0].dialogue[1].mediaKey", v -> assertThat(v).isEqualTo("scenes/s1-hajin.webp"))
                .hasPathSatisfying("$.scenes[0].dialogue[1].mediaUrl",
                        v -> assertThat(v).asString().endsWith("/scenes/s1-hajin.webp"));
    }

    @Test
    void 대사_줄마다_음성을_붙이면_저장하고_주소를_준다() {
        PlayFixture f = PlayFixture.create(em, true); // 공개 뒤에도 음성은 바꿀 수 있음 (미디어)

        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "S1", "dialogue": [{"speaker": "진행자", "text": "안녕하세요", "audioKey": "scenes/s1-host.m4a"},
                          {"text": "음성 없는 줄", "mediaKey": "scenes/s1-b.webp"}]}
                        """))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", f.episode.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.scenes[0].dialogue[0].audioKey", v -> assertThat(v).isEqualTo("scenes/s1-host.m4a"))
                .hasPathSatisfying("$.scenes[0].dialogue[0].audioUrl",
                        v -> assertThat(v).asString().endsWith("/scenes/s1-host.m4a"))
                .hasPathSatisfying("$.scenes[0].dialogue[1].audioKey", v -> assertThat(v).isNull())
                .hasPathSatisfying("$.scenes[0].dialogue[1].mediaKey", v -> assertThat(v).isEqualTo("scenes/s1-b.webp"));
    }

    @Test
    void 대사_줄에_연출을_붙이면_저장하고_그대로_준다() {
        PlayFixture f = PlayFixture.create(em, true); // 문구처럼 공개 뒤에도 바꿀 수 있음

        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "S1", "dialogue": [{"speaker": "지은", "text": "야 나 차였어", "effect": "ALERT"},
                          {"text": "보통 줄"}]}
                        """))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", f.episode.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.scenes[0].dialogue[0].effect", v -> assertThat(v).isEqualTo("ALERT"))
                .hasPathSatisfying("$.scenes[0].dialogue[0].speaker", v -> assertThat(v).isEqualTo("지은"))
                .hasPathSatisfying("$.scenes[0].dialogue[1].effect", v -> assertThat(v).isNull());
    }

    @Test
    void 모르는_연출은_400() {
        PlayFixture f = PlayFixture.create(em, false);

        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "S1", "dialogue": [{"text": "줄", "effect": "EXPLODE"}]}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 대사_음성은_정해진_형식의_m4a_mp3만_받는다() {
        PlayFixture f = PlayFixture.create(em, false);

        for (String key : new String[]{"scenes/s1.webp", "scenes/s1.wav", "covers/s1.m4a", "scenes/../etc.m4a", "https://evil.example/a.mp3"}) {
            assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"code": "S1", "dialogue": [{"text": "줄", "audioKey": "%s"}]}
                            """.formatted(key)))
                    .as(key)
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
    }

    @Test
    void 대사_그림은_정해진_형식의_이미지만_받는다() {
        PlayFixture f = PlayFixture.create(em, false);

        for (String key : new String[]{"scenes/s1.mp4", "covers/s1.webp", "scenes/../etc.webp", "https://evil.example/a.webp"}) {
            assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"code": "S1", "dialogue": [{"text": "줄", "mediaKey": "%s"}]}
                            """.formatted(key)))
                    .as(key)
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
    }

    @Test
    void 없는_장면_선택지는_404() {
        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", 999_999).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(scene("S1", null, null)))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SCENE_NOT_FOUND"));
        assertThat(mvc.delete().uri("/api/admin/choices/{id}", 999_999).with(admin()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("CHOICE_NOT_FOUND"));
    }

    /** 공개된 회차: 문구만 바꿀 수 있음 (ERD 공개 후 수정 규칙) */
    @Nested
    class 공개된_회차 {

        @Test
        void 대사와_엔딩_제목은_고칠_수_있다() {
            PlayFixture f = PlayFixture.create(em, true);

            assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.e1.getId()).with(admin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"code": "E1", "summary": "고친 요약", "dialogue": [{"text": "고친 대사"}],
                             "ending": {"title": "고친 엔딩 제목", "hint": "고친 힌트", "result": null, "hidden": false}}
                            """))
                    .hasStatus(HttpStatus.NO_CONTENT);
            assertThat(mvc.patch().uri("/api/admin/choices/{id}", f.s3A.getId()).with(admin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"toSceneId\": " + f.e1.getId() + ", \"label\": \"고친 선택지\"}"))
                    .hasStatus(HttpStatus.NO_CONTENT);
            em.flush();
            em.clear();

            Scene e1 = sceneRepository.findById(f.e1.getId()).orElseThrow();
            assertThat(e1.getEndingTitle()).isEqualTo("고친 엔딩 제목");
            assertThat(e1.getDialogue().getFirst().text()).isEqualTo("고친 대사");
            assertThat(choiceRepository.findById(f.s3A.getId()).orElseThrow().getLabel()).isEqualTo("고친 선택지");
        }

        @Test
        void 구조를_바꾸는_요청은_모두_409() {
            PlayFixture f = PlayFixture.create(em, true);
            String choiceTo = "{\"toSceneId\": %d, \"label\": \"x\"}";

            List<org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder> requests = List.of(
                    // 장면 추가·삭제
                    mvc.post().uri("/api/admin/episodes/{id}/scenes", f.episode.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(scene("S9", null, null)),
                    mvc.delete().uri("/api/admin/scenes/{id}", f.s2a.getId()),
                    // 장면 번호, 자동 진행 대상, 엔딩 여부·판정·숨김
                    mvc.patch().uri("/api/admin/scenes/{id}", f.s3.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(scene("S3-X", null, null)),
                    mvc.patch().uri("/api/admin/scenes/{id}", f.s2a.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(scene("S2-A", f.e1.getId(), null)),
                    mvc.patch().uri("/api/admin/scenes/{id}", f.s3.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(scene("S3", null, ending("t", "NULL", false))),
                    mvc.patch().uri("/api/admin/scenes/{id}", f.e1.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(scene("E1", null, ending("우산 하나 거리", "\"CORRECT\"", false))),
                    mvc.patch().uri("/api/admin/scenes/{id}", f.e1.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(scene("E1", null, ending("우산 하나 거리", "NULL", true))),
                    // 선택지 추가·삭제·연결 변경·순서 변경, 시작 장면 변경
                    mvc.post().uri("/api/admin/scenes/{id}/choices", f.s1.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(choiceTo.formatted(f.e1.getId())),
                    mvc.delete().uri("/api/admin/choices/{id}", f.s1A.getId()),
                    mvc.patch().uri("/api/admin/choices/{id}", f.s3A.getId())
                            .contentType(MediaType.APPLICATION_JSON).content(choiceTo.formatted(f.e2.getId())),
                    mvc.put().uri("/api/admin/scenes/{id}/choice-order", f.s3.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"choiceIds\": [" + f.s3B.getId() + ", " + f.s3A.getId() + "]}"),
                    mvc.put().uri("/api/admin/episodes/{id}/start-scene", f.episode.getId())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"sceneId\": " + f.s3.getId() + "}"));

            for (var request : requests) {
                assertThat(request.with(admin()))
                        .hasStatus(HttpStatus.CONFLICT)
                        .bodyJson()
                        .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("EPISODE_PUBLISHED"));
            }
            em.flush();
            em.clear();
            assertThat(sceneRepository.findByEpisodeIdOrderById(f.episode.getId())).hasSize(6);
            assertThat(choiceRepository.findByEpisodeId(f.episode.getId())).hasSize(4);
        }
    }

    // ---- 도우미

    private Long createScene(Long episodeId, String body) {
        var result = mvc.post().uri("/api/admin/episodes/{id}/scenes", episodeId).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
        assertThat(result).hasStatus(HttpStatus.CREATED);
        try {
            return ((Number) com.jayway.jsonpath.JsonPath.read(
                    result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), "$.id")).longValue();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private org.springframework.test.web.servlet.assertj.MvcTestResultAssert createChoice(Long from, Long to, String label) {
        return assertThat(mvc.post().uri("/api/admin/scenes/{id}/choices", from).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toSceneId\": " + to + ", \"label\": \"" + label + "\"}"))
                .hasStatus(HttpStatus.CREATED);
    }

    private static String scene(String code, Long nextSceneId, String ending) {
        return """
                {"code": "%s", "summary": null, "dialogue": [{"text": "%s 대사"}], "nextSceneId": %s, "ending": %s}
                """.formatted(code, code, nextSceneId, ending);
    }

    /** result는 JSON 값 그대로 ("NULL" → null, "\"CORRECT\"") */
    private static String ending(String title, String result, boolean hidden) {
        return """
                {"title": "%s", "hint": "힌트", "result": %s, "hidden": %s}
                """.formatted(title, result.equals("NULL") ? "null" : result, hidden);
    }
}
