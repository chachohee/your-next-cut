package com.yournextcut.admin.twofactor;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.support.CommittingIntegrationTest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 훔쳐본 숫자·복구 코드를 동시에 보내도 한 번만 통과하는지 */
@CommittingIntegrationTest
class AdminTwoFactorConcurrencyTest {

    static final int REQUESTS = 8;
    static final String USERNAME = "two-factor-race";

    @Autowired
    AdminTwoFactorService service;
    @Autowired
    JdbcTemplate jdbc;

    byte[] secret;
    List<String> recoveryCodes;

    @BeforeEach
    void setUp() {
        secret = service.newSecret(USERNAME);
        recoveryCodes = service.enable(USERNAME, secret, Totp.code(secret, Totp.step(Instant.now())));
        jdbc.update("UPDATE admin_two_factor SET last_used_step = 0 WHERE username = ?", USERNAME);
    }

    @AfterEach
    void tearDown() {
        service.disable(USERNAME);
    }

    @Test
    void 같은_숫자는_한_요청만_통과() throws Exception {
        assertThat(race(Totp.code(secret, Totp.step(Instant.now())))).isEqualTo(1);
    }

    @Test
    void 같은_복구_코드는_한_요청만_통과() throws Exception {
        assertThat(race(recoveryCodes.getFirst())).isEqualTo(1);
    }

    private long race(String code) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(REQUESTS);
        List<Future<Boolean>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(REQUESTS)) {
            for (int i = 0; i < REQUESTS; i++) {
                futures.add(pool.submit(() -> {
                    barrier.await();
                    try {
                        service.verify(USERNAME, code);
                        return true;
                    } catch (BusinessException e) {
                        return false;
                    }
                }));
            }
        }
        long passed = 0;
        for (Future<Boolean> future : futures) {
            passed += future.get() ? 1 : 0;
        }
        return passed;
    }
}
