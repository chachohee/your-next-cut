package com.yournextcut.story.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.story.Choice;
import com.yournextcut.story.Scene;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.MediaFixture;
import com.yournextcut.support.PlayFixture;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * PlayFixture 그래프 (선택 2회, 엔딩 2개, 경로 4개)
 * <pre>
 * S1 ─A→ S2-A ─(자동)→ S3 ─A→ E1
 *    └B→ S2-B ─(자동)┘    └B→ E2
 * </pre>
 */
@IntegrationTest
class AdminPublishApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Test
    void 검증을_통과하면_공개되고_작품도_사용자에게_보인다() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/validation", f.episode.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.valid", v -> assertThat(v).isEqualTo(true))
                .hasPathSatisfying("$.checks[0].detail", v -> assertThat(v).isEqualTo("6 / 6 장면 도달 가능"))
                .hasPathSatisfying("$.checks[1].detail", v -> assertThat(v).isEqualTo("경로 4개, 순환 없음"))
                .hasPathSatisfying("$.checks[2].detail", v -> assertThat(v).isEqualTo("플레이어당 선택 min 2 · max 2"));

        assertThat(mvc.post().uri("/api/admin/episodes/{id}/publish", f.episode.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.status", v -> assertThat(v).isEqualTo("PUBLISHED"))
                .hasPathSatisfying("$.choiceCount", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.endingCount", v -> assertThat(v).isEqualTo(2));

        assertThat(mvc.get().uri("/api/stories/{id}", f.story.getId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.episodes[0].choiceCount", v -> assertThat(v).isEqualTo(2));
    }

    @Test
    void 실패하면_409와_함께_어떤_규칙이_왜_실패했는지_준다() {
        PlayFixture f = PlayFixture.create(em, false); // 미디어 없음

        assertThat(mvc.post().uri("/api/admin/episodes/{id}/publish", f.episode.getId()).with(admin()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("GRAPH_INVALID"))
                .hasPathSatisfying("$.checks[3].rule", v -> assertThat(v).isEqualTo("MEDIA_PRESENT"))
                .hasPathSatisfying("$.checks[3].passed", v -> assertThat(v).isEqualTo(false))
                .hasPathSatisfying("$.checks[3].detail",
                        v -> assertThat(v).isEqualTo("미디어 없는 장면: S1, S2-A, S2-B, S3, E1, E2"));
        // 공개되지 않음
        assertThat(mvc.get().uri("/api/stories/{id}", f.story.getId())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void 도달할_수_없는_장면과_막다른_장면() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);
        Scene orphan = new Scene(f.episode, "S9", List.of());
        orphan.changeMedia("scenes/s9.webp", com.yournextcut.story.MediaType.IMAGE);
        em.persist(orphan);
        em.flush();

        validation(f)
                .hasPathSatisfying("$.valid", v -> assertThat(v).isEqualTo(false))
                .hasPathSatisfying("$.checks[0].detail", v -> assertThat(v).isEqualTo("도달할 수 없는 장면: S9"))
                .hasPathSatisfying("$.checks[1].detail", v -> assertThat(v).isEqualTo("막다른 장면 S9"));
    }

    @Test
    void 순환이_있어도_쿼리가_실패하지_않고_순환으로_알려준다() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);
        // S3 -B→ S1 로 바꿔 순환을 만듦 (E2는 도달 불가가 됨)
        f.s3B.changeTarget(f.s1);
        em.flush();

        validation(f)
                .hasPathSatisfying("$.checks[0].detail", v -> assertThat(v).isEqualTo("도달할 수 없는 장면: E2"))
                .hasPathSatisfying("$.checks[1].detail", v -> assertThat(v).asString().contains("순환이 있음"))
                .hasPathSatisfying("$.checks[2].detail", v -> assertThat(v).isEqualTo("순환이 있어 셀 수 없음"));
    }

    @Test
    void 경로마다_선택_횟수가_다르면_실패() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);
        // S2-A가 S3를 건너뛰고 바로 E1로: S1-A 경로는 선택 1번, 나머지는 2번
        f.s2a.changeNextScene(f.e1);
        em.flush();

        validation(f)
                .hasPathSatisfying("$.checks[2].passed", v -> assertThat(v).isEqualTo(false))
                .hasPathSatisfying("$.checks[2].detail", v -> assertThat(v).isEqualTo("플레이어당 선택 min 1 · max 2"));
    }

    @Test
    void 선택지와_자동_진행을_같이_가진_장면_엔딩에서_나가는_장면() {
        PlayFixture f = PlayFixture.create(em, false);
        MediaFixture.fill(em, f);
        em.persist(new Choice(f.s2a, f.e1, "A", "끼어든 선택지", 1));
        f.e2.changeNextScene(f.e1);
        em.flush();

        validation(f)
                .hasPathSatisfying("$.checks[1].detail", v -> assertThat(v).asString()
                        .contains("선택지와 자동 진행이 모두 있음 S2-A")
                        .contains("엔딩인데 다음 장면이 있음 E2"));
    }

    @Test
    void 시작_장면이_없으면_모든_그래프_규칙이_실패() {
        PlayFixture f = PlayFixture.create(em, false);
        f.episode.changeStartScene(null);
        em.flush();

        validation(f)
                .hasPathSatisfying("$.checks[0].detail", v -> assertThat(v).isEqualTo("시작 장면이 지정되지 않음"))
                .hasPathSatisfying("$.checks[2].passed", v -> assertThat(v).isEqualTo(false));
    }

    @Test
    void 이미_공개된_회차는_다시_공개할_수_없다() {
        PlayFixture f = PlayFixture.create(em, true);

        assertThat(mvc.post().uri("/api/admin/episodes/{id}/publish", f.episode.getId()).with(admin()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("EPISODE_PUBLISHED"));
    }

    @Test
    void 미디어_key는_정해진_형식만_받고_종류는_확장자로_정한다() {
        PlayFixture f = PlayFixture.create(em, true); // 미디어는 공개 뒤에도 바꿀 수 있음
        String body = """
                {"code": "S1", "dialogue": [], "mediaKey": %s}
                """;

        for (String bad : new String[] {"\"../../etc/passwd\"", "\"scenes/a.svg\"", "\"covers/a.webp\"",
                "\"https://evil.com/a.webp\""}) {
            assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                    .contentType(MediaType.APPLICATION_JSON).content(body.formatted(bad)))
                    .as(bad).hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(mvc.patch().uri("/api/admin/scenes/{id}", f.s1.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted("\"scenes/7c1e-intro.mp4\"")))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();
        em.clear();

        assertThat(mvc.get().uri("/api/admin/episodes/{id}/graph", f.episode.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.scenes[0].mediaType", v -> assertThat(v).isEqualTo("VIDEO"))
                .hasPathSatisfying("$.scenes[0].mediaUrl", v -> assertThat(v).asString().endsWith("/scenes/7c1e-intro.mp4"));
    }

    @Test
    void 작품_표지는_covers_폴더의_이미지만() {
        PlayFixture f = PlayFixture.create(em, false);
        String body = """
                {"title": "t", "logline": "l", "primaryGenreCode": "ROMANCE", "genreCodes": [], "coverKey": "%s"}
                """;

        assertThat(mvc.patch().uri("/api/admin/stories/{id}", f.story.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted("covers/a.mp4")))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.patch().uri("/api/admin/stories/{id}", f.story.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted("covers/rain.webp")))
                .hasStatus(HttpStatus.NO_CONTENT);
        em.flush();

        assertThat(mvc.get().uri("/api/admin/stories/{id}", f.story.getId()).with(admin()))
                .bodyJson()
                .hasPathSatisfying("$.coverKey", v -> assertThat(v).isEqualTo("covers/rain.webp"));
    }

    private org.springframework.test.json.AbstractJsonContentAssert<?> validation(PlayFixture f) {
        return assertThat(mvc.get().uri("/api/admin/episodes/{id}/validation", f.episode.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson();
    }
}
