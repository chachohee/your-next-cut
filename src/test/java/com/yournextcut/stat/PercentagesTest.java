package com.yournextcut.stat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PercentagesTest {

    @Test
    void 반올림하면_101이_되는_경우도_합이_100() {
        // 101 : 99 → 50.5% : 49.5%, 그냥 반올림하면 51 + 50 = 101
        assertThat(Percentages.of(List.of(101L, 99L))).containsExactly(51, 49);
    }

    @Test
    void 셋으로_나누어떨어지지_않아도_합이_100() {
        List<Integer> percents = Percentages.of(List.of(1L, 1L, 1L));
        assertThat(percents.stream().mapToInt(Integer::intValue).sum()).isEqualTo(100);
        assertThat(percents).containsExactlyInAnyOrder(34, 33, 33);
    }

    @Test
    void 전체가_0이면_모두_0() {
        assertThat(Percentages.of(List.of(0L, 0L))).containsExactly(0, 0);
    }
}
