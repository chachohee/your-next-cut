package com.yournextcut.genre.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.genre.Genre;
import com.yournextcut.genre.GenreRepository;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@IntegrationTest
class AdminGenreApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    GenreRepository genreRepository;

    @Test
    void 목록은_순서대로_DRAFT_작품까지_센다() {
        PlayFixture.create(em, false); // DRAFT 작품, 대표 장르 ROMANCE

        assertThat(mvc.get().uri("/api/admin/genres").with(admin()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.length()", v -> assertThat(v).isEqualTo(8))
                .hasPathSatisfying("$[0].code", v -> assertThat(v).isEqualTo("ROMANCE"))
                .hasPathSatisfying("$[0].storyCount", v -> assertThat(v).isEqualTo(1))
                .hasPathSatisfying("$[1].storyCount", v -> assertThat(v).isEqualTo(0));
    }

    @Test
    void 장르를_추가하면_사용자_장르_목록에도_나온다() {
        assertThat(mvc.post().uri("/api/admin/genres").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "SPORTS", "name": "스포츠", "sortOrder": 9}
                        """))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SPORTS"));

        assertThat(mvc.get().uri("/api/genres"))
                .bodyJson()
                .hasPathSatisfying("$[8].code", v -> assertThat(v).isEqualTo("SPORTS"));
    }

    @Test
    void 같은_code는_409이고_형식이_틀리면_400() {
        assertThat(mvc.post().uri("/api/admin/genres").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "ROMANCE", "name": "로맨스2", "sortOrder": 9}
                        """))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("GENRE_CODE_DUPLICATE"));

        assertThat(mvc.post().uri("/api/admin/genres").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code": "sports'--", "name": "스포츠", "sortOrder": 9}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.detail", v -> assertThat(v).asString().startsWith("code: "));
    }

    @Test
    void 이름과_순서를_고친다() {
        Long id = genreRepository.findByCode("SF").orElseThrow().getId();

        assertThat(mvc.patch().uri("/api/admin/genres/{id}", id).with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "SF·우주", "sortOrder": 0}
                        """))
                .hasStatus(HttpStatus.NO_CONTENT);

        em.flush();
        em.clear();
        Genre genre = genreRepository.findById(id).orElseThrow();
        assertThat(genre.getName()).isEqualTo("SF·우주");
        assertThat(genre.getCode()).isEqualTo("SF");
    }

    @Test
    void 쓰지_않는_장르만_삭제된다() {
        PlayFixture.create(em, false);
        Long used = genreRepository.findByCode("ROMANCE").orElseThrow().getId();
        Long unused = genreRepository.findByCode("SF").orElseThrow().getId();

        assertThat(mvc.delete().uri("/api/admin/genres/{id}", used).with(admin()))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("GENRE_IN_USE"));
        assertThat(mvc.delete().uri("/api/admin/genres/{id}", unused).with(admin()))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(genreRepository.findById(unused)).isEmpty();
        assertThat(mvc.delete().uri("/api/admin/genres/{id}", unused).with(admin()))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void 로그인했어도_CSRF_토큰_없이는_바꿀_수_없다() {
        Long id = genreRepository.findByCode("SF").orElseThrow().getId();

        assertThat(mvc.delete().uri("/api/admin/genres/{id}", id)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .user("admin").roles("ADMIN")))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("CSRF_TOKEN_INVALID"));
        assertThat(genreRepository.findById(id)).isPresent();
    }
}
