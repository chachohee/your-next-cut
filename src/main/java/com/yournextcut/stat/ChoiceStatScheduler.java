package com.yournextcut.stat;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 1분마다 선택 비율 집계. fixedDelay라 이전 실행이 끝난 뒤 1분을 셈 (같은 서버에서 겹쳐 돌지 않음).
 * 테스트에서는 app.stat.scheduler.enabled=false로 끄고 ChoiceStatAggregator를 직접 호출
 */
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.stat.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class ChoiceStatScheduler {

    private final ChoiceStatAggregator aggregator;

    @Scheduled(fixedDelayString = "${app.stat.scheduler.fixed-delay:PT1M}")
    public void run() {
        aggregator.aggregate(LocalDateTime.now());
    }
}
