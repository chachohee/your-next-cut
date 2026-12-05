package com.yournextcut.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.yournextcut.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 틀린 비밀번호를 동시에 한꺼번에 보내도 5번까지만 비밀번호를 확인하는지 (security.md 9번) */
@IntegrationTest
class AdminLoginConcurrencyTest {

    static final int REQUESTS = 30;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AdminLoginGuard loginGuard;

    @BeforeEach
    void setUp() {
        loginGuard.reset();
    }

    @Test
    void 동시에_30번_보내도_비밀번호_확인은_5번() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(REQUESTS);
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(REQUESTS)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    barrier.await();
                    return mockMvc.perform(MockMvcRequestBuilders.post("/api/admin/login").with(csrf())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"username\": \"admin\", \"password\": \"guess-" + n + "\"}"))
                            .andReturn().getResponse().getStatus();
                }));
            }
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).filteredOn(s -> s == 401).as("비밀번호를 확인한 요청").hasSize(AdminLoginGuard.MAX_FAILURES);
        assertThat(statuses).filteredOn(s -> s == 429).hasSize(REQUESTS - AdminLoginGuard.MAX_FAILURES);
    }
}
