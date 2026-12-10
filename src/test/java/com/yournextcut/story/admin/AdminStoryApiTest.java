package com.yournextcut.story.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.yournextcut.story.Story;
import com.yournextcut.story.StoryRepository;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.support.QueryCounter;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@IntegrationTest
class AdminStoryApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    StoryRepository storyRepository;

    @Autowired
    QueryCounter queryCounter;

    @Test
    void 작품을_만들면_DRAFT이고_대표_장르가_태그에도_들어간다() throws Exception {
        MvcTestResult result = mvc.post().uri("/api/admin/stories").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "정전 3분", "logline": "불이 꺼진 3분 동안", "primaryGenreCode": "MYSTERY",
                         "genreCodes": ["COMEDY"]}
                        """)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.status", v -> assertThat(v).isEqualTo("DRAFT"))
                .hasPathSatisfying("$.primaryGenreCode", v -> assertThat(v).isEqualTo("MYSTERY"))
                .hasPathSatisfying("$.genreCodes", v -> assertThat(v).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST).containsExactly("COMEDY", "MYSTERY"));

        // DRAFT라 사용자에게는 보이지 않음
        Integer id = JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        assertThat(mvc.get().uri("/api/stories/{id}", id)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void 없는_장르는_무엇이_없는지_알려준다() {
        assertThat(mvc.post().uri("/api/admin/stories").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "t", "logline": "l", "primaryGenreCode": "NOPE", "genreCodes": ["ROMANCE", "ZZZ"]}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.detail", v -> assertThat(v).isEqualTo("없는 장르: NOPE, ZZZ"));
    }

    @Test
    void 장르를_통째로_바꾸고_문구를_고친다() {
        PlayFixture f = PlayFixture.create(em, true);

        assertThat(mvc.patch().uri("/api/admin/stories/{id}", f.story.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "새 제목", "logline": "새 한 줄", "primaryGenreCode": "COMEDY", "genreCodes": []}
                        """))
                .hasStatus(HttpStatus.NO_CONTENT);

        em.flush();
        em.clear();
        Story story = storyRepository.findForAdmin(f.story.getId()).orElseThrow();
        assertThat(story.getTitle()).isEqualTo("새 제목");
        assertThat(story.getPrimaryGenre().getCode()).isEqualTo("COMEDY");
        assertThat(story.getGenres()).extracting("code").containsExactly("COMEDY");
    }

    @Test
    void 회차_번호는_서버가_1부터_차례로_정한다() {
        PlayFixture f = PlayFixture.create(em, false); // 1화가 이미 있음

        assertThat(mvc.post().uri("/api/admin/stories/{id}/episodes", f.story.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "2화", "episodeNo": 99}
                        """))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.episodeNo", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.status", v -> assertThat(v).isEqualTo("DRAFT"));

        assertThat(mvc.get().uri("/api/admin/stories/{id}", f.story.getId()).with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.episodes.length()", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$.episodes[1].title", v -> assertThat(v).isEqualTo("2화"));
    }

    @Test
    void 목록은_DRAFT까지_보이고_회차_수를_세며_쿼리_2번() {
        PlayFixture.create(em, true);
        PlayFixture.create(em, false);
        em.flush();
        em.clear();
        queryCounter.reset();

        assertThat(mvc.get().uri("/api/admin/stories").with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(2))
                .hasPathSatisfying("$[0].status", v -> assertThat(v).isEqualTo("DRAFT"))
                .hasPathSatisfying("$[0].publishedEpisodeCount", v -> assertThat(v).isEqualTo(0))
                .hasPathSatisfying("$[1].episodeCount", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$[1].publishedEpisodeCount", v -> assertThat(v).isEqualTo(1));
        assertThat(queryCounter.count()).isEqualTo(2);
    }

    @Test
    void 회차_제목을_고치고_없는_작품_회차는_404() {
        PlayFixture f = PlayFixture.create(em, true);

        assertThat(mvc.patch().uri("/api/admin/episodes/{id}", f.episode.getId()).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "새 회차 제목"}
                        """))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/admin/stories/{id}", 999_999).with(admin()))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.patch().uri("/api/admin/episodes/{id}", 999_999).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"x\"}"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("EPISODE_NOT_FOUND"));
    }
}
