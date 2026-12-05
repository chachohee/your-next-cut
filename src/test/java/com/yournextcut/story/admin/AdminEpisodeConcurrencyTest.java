package com.yournextcut.story.admin;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.support.PlayFixture;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;

/** 회차를 동시에 만들어 같은 번호가 나와도 DB 유니크 제약이 막아 번호가 겹치지 않는지 */
@CommittingIntegrationTest
class AdminEpisodeConcurrencyTest {

    static final int REQUESTS = 10;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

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
    void 동시에_만들어도_회차_번호가_겹치지_않는다() throws Exception {
        Long storyId = tx.execute(status -> PlayFixture.create(em, false).story.getId());

        CyclicBarrier barrier = new CyclicBarrier(REQUESTS);
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(REQUESTS)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                futures.add(pool.submit(() -> {
                    barrier.await();
                    return mockMvc.perform(MockMvcRequestBuilders.post("/api/admin/stories/{id}/episodes", storyId)
                                    .with(admin())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"title\": \"동시\"}"))
                            .andReturn().getResponse().getStatus();
                }));
            }
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        }

        List<Integer> numbers = jdbc.queryForList(
                "SELECT episode_no FROM episode WHERE story_id = ? ORDER BY episode_no", Integer.class, storyId);
        long created = statuses.stream().filter(s -> s == 201).count();
        System.out.println("회차 동시 생성 결과: " + statuses + " / 번호 " + numbers);

        assertThat(statuses).as("성공 또는 409만, 500 없음").allMatch(s -> s == 201 || s == 409);
        assertThat(numbers).as("번호가 겹치지 않음").doesNotHaveDuplicates().hasSize((int) created + 1);
    }
}
