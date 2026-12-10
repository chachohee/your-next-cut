package com.yournextcut.story.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.support.MediaFixture;
import com.yournextcut.support.PlayFixture;
import jakarta.persistence.EntityManager;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 공개와 구조 편집이 같은 회차 행 잠금(FOR UPDATE)으로 줄을 서는지.
 * 테스트가 먼저 잠금을 잡은 채(편집 중 또는 공개 중인 상황) 다른 요청을 보내고,
 * ① 그 요청이 기다리는지 ② 잠금이 풀린 뒤 바뀐 상태를 보고 판단하는지 확인
 */
@CommittingIntegrationTest
class PublishLockTest {

    static final long WAIT_MS = 700;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EpisodeRepository episodeRepository;

    @AfterEach
    void cleanUp() {
        jdbc.update("UPDATE episode SET start_scene_id = NULL");
        jdbc.update("UPDATE scene SET next_scene_id = NULL");
        jdbc.update("DELETE FROM choice");
        jdbc.update("DELETE FROM scene");
        jdbc.update("DELETE FROM episode");
        jdbc.update("DELETE FROM story_genre");
        jdbc.update("DELETE FROM story");
    }

    @Test
    void 편집_중에_공개를_누르면_편집이_끝난_그래프로_검증한다() throws Exception {
        PlayFixture f = committedFixture();
        AtomicReference<CompletableFuture<Integer>> publish = new AtomicReference<>();

        tx.executeWithoutResult(status -> {
            episodeRepository.findByIdForUpdate(f.episode.getId()); // 편집 중 (잠금)
            publish.set(send(MockMvcRequestBuilders.post("/api/admin/episodes/{id}/publish", f.episode.getId())));

            assertThat(finishedWithin(publish.get())).as("공개는 편집이 끝날 때까지 기다림").isFalse();
            jdbc.update("UPDATE scene SET media_key = NULL WHERE id = ?", f.e2.getId()); // 편집: E2 미디어 빼기
        }); // 커밋 → 잠금 풀림

        assertThat(publish.get().get(10, TimeUnit.SECONDS)).as("바뀐 그래프로 검증해 실패").isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT status FROM episode WHERE id = ?", String.class, f.episode.getId()))
                .isEqualTo("DRAFT");
    }

    @Test
    void 공개_중에_구조를_바꾸면_공개가_끝난_뒤_409() throws Exception {
        PlayFixture f = committedFixture();
        AtomicReference<CompletableFuture<Integer>> delete = new AtomicReference<>();

        tx.executeWithoutResult(status -> {
            episodeRepository.findByIdForUpdate(f.episode.getId()); // 공개 중 (잠금)
            delete.set(send(MockMvcRequestBuilders.delete("/api/admin/scenes/{id}", f.e2.getId())));

            assertThat(finishedWithin(delete.get())).as("구조 편집은 공개가 끝날 때까지 기다림").isFalse();
            jdbc.update("UPDATE episode SET status = 'PUBLISHED' WHERE id = ?", f.episode.getId()); // 공개 완료
        });

        assertThat(delete.get().get(10, TimeUnit.SECONDS)).as("공개된 회차라 막힘").isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM scene WHERE id = ?", Integer.class, f.e2.getId()))
                .isEqualTo(1);
    }

    private PlayFixture committedFixture() {
        return tx.execute(status -> {
            PlayFixture f = PlayFixture.create(em, false);
            MediaFixture.fill(em, f);
            return f;
        });
    }

    private CompletableFuture<Integer> send(MockHttpServletRequestBuilder request) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return mockMvc.perform(request.with(admin())).andReturn().getResponse().getStatus();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static boolean finishedWithin(CompletableFuture<Integer> future) {
        try {
            future.get(WAIT_MS, TimeUnit.MILLISECONDS);
            return true;
        } catch (TimeoutException e) {
            return false;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
