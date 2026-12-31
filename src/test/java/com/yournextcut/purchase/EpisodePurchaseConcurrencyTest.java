package com.yournextcut.purchase;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.point.PointLedger;
import com.yournextcut.point.PointReason;
import com.yournextcut.purchase.dto.PurchaseResponse;
import com.yournextcut.support.CommittingIntegrationTest;
import com.yournextcut.visitor.VisitorErasureService;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** 여는 버튼을 여러 번 누르거나 두 기기에서 동시에 여는 상황. 기대: 회차마다 한 번만 빠지고, 잔액 = 원장 합계 */
@CommittingIntegrationTest
class EpisodePurchaseConcurrencyTest {

    static final int THREADS = 8;

    @Autowired
    EpisodePurchaseService service;

    @Autowired
    PointLedger ledger;

    @Autowired
    VisitorErasureService erasureService;

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    JdbcTemplate jdbc;

    PurchaseFixture f;

    @BeforeEach
    void setUp() {
        f = tx.execute(status -> PurchaseFixture.create(em));
    }

    @AfterEach
    void cleanUp() {
        erasureService.erase(f.visitor.getId());
        Long storyId = f.story.getId();
        jdbc.update("DELETE ee FROM episode_entry ee JOIN episode e ON e.id = ee.episode_id WHERE e.story_id = ?", storyId);
        jdbc.update("UPDATE episode SET start_scene_id = NULL WHERE story_id = ?", storyId);
        jdbc.update("DELETE s FROM scene s JOIN episode e ON e.id = s.episode_id WHERE e.story_id = ?", storyId);
        jdbc.update("DELETE FROM episode WHERE story_id = ?", storyId);
        jdbc.update("DELETE FROM story_genre WHERE story_id = ?", storyId);
        jdbc.update("DELETE FROM story WHERE id = ?", storyId);
    }

    @Test
    void 같은_회차를_동시에_열어도_한_번만_빠진다() throws Exception {
        earn(300);

        List<Object> results = purchaseConcurrently(List.of(f.ep3.getId()));

        assertThat(results.stream().filter(PurchaseResponse.class::isInstance)).hasSize(1);
        assertThat(errors(results)).hasSize(THREADS - 1).containsOnly(ErrorCode.EPISODE_ALREADY_PURCHASED);
        assertBalance(200);
    }

    @Test
    void 다른_회차를_동시에_열면_각각_빠진다() throws Exception {
        earn(300);

        List<Object> results = purchaseConcurrently(List.of(f.ep3.getId(), f.ep4.getId()));

        assertThat(results.stream().filter(PurchaseResponse.class::isInstance)).hasSize(2);
        assertBalance(100);
    }

    @Test
    void 한_화_값만_있으면_동시에_열어도_하나만_열린다() throws Exception {
        earn(100);

        List<Object> results = purchaseConcurrently(List.of(f.ep3.getId(), f.ep4.getId()));

        assertThat(results.stream().filter(PurchaseResponse.class::isInstance)).hasSize(1);
        assertThat(errors(results)).hasSize(THREADS - 1)
                .containsOnly(ErrorCode.EPISODE_ALREADY_PURCHASED, ErrorCode.POINT_INSUFFICIENT);
        assertBalance(0);
    }

    private void earn(int amount) {
        ledger.earn(f.memberId, PointReason.ATTENDANCE, amount, "TEST", null, LocalDateTime.now());
    }

    private List<Object> purchaseConcurrently(List<Long> episodeIds) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            for (int i = 0; i < THREADS; i++) {
                Long episodeId = episodeIds.get(i % episodeIds.size());
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        return service.purchase(episodeId, f.visitor.getId(), f.memberId, LocalDateTime.now());
                    } catch (Exception e) {
                        return e;
                    }
                }));
            }
            start.countDown();
            List<Object> results = new ArrayList<>();
            for (Future<Object> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    /** 업무 오류가 아닌 예외(교착 등)는 그대로 남겨 비교에서 실패하게 */
    private static List<Object> errors(List<Object> results) {
        return results.stream().filter(Exception.class::isInstance)
                .map(e -> e instanceof BusinessException be ? be.getErrorCode() : e).toList();
    }

    private void assertBalance(int expected) {
        assertThat(jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ?", Integer.class,
                f.memberId)).isEqualTo(expected);
        assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM point_ledger WHERE member_id = ?", Integer.class,
                f.memberId)).isEqualTo(expected);
        assertThat(jdbc.queryForObject("SELECT SUM(remaining) FROM point_ledger WHERE member_id = ?", Integer.class,
                f.memberId)).isEqualTo(expected);
    }
}
