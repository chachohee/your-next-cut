package com.yournextcut.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AttendanceRuleTest {

    @Test
    void 연속_7_14_21_28일째에_100_120_140_160P_나머지_날은_0() {
        assertThat(IntStream.rangeClosed(1, 28).map(AttendanceRule::reward).filter(r -> r > 0).boxed().toList())
                .containsExactly(100, 120, 140, 160);
        assertThat(AttendanceRule.reward(7)).isEqualTo(100);
        assertThat(AttendanceRule.reward(28)).isEqualTo(160);
        assertThat(AttendanceRule.reward(6)).isZero();
    }

    @Test
    void 주기_28일을_채우면_다음_날부터_새_주기() {
        assertThat(AttendanceRule.cycleDay(29)).isEqualTo(1);
        assertThat(AttendanceRule.reward(35)).isEqualTo(100);
        assertThat(AttendanceRule.reward(56)).isEqualTo(160);
    }

    @Test
    void 다음_보상까지_남은_날() {
        assertThat(AttendanceRule.daysToNextReward(0)).isEqualTo(7);
        assertThat(AttendanceRule.daysToNextReward(6)).isEqualTo(1);
        assertThat(AttendanceRule.daysToNextReward(7)).isEqualTo(7);
        assertThat(AttendanceRule.daysToNextReward(28)).isEqualTo(7);
    }
}
