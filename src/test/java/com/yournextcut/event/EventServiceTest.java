package com.yournextcut.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.QueryCounter;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class EventServiceTest {

    @Autowired
    EventService eventService;

    @Autowired
    VisitorRepository visitorRepository;

    @Autowired
    EntityManager entityManager;

    @Autowired
    QueryCounter queryCounter;

    /**
     * 부하 테스트에서 INSERT 직후 같은 행 UPDATE가 보였음.
     * payload의 Long 값이 JSON 스냅샷을 거치면 Integer로 돌아와 "바뀐 값"으로 판단됐음 (문자열·Integer만 있으면 안 생김)
     */
    @Test
    void 이벤트는_INSERT만_하고_다시_UPDATE하지_않는다() {
        UUID visitorId = visitorRepository.save(Visitor.create(null, null, null, LocalDateTime.now())).getId();
        entityManager.flush();
        queryCounter.reset();

        eventService.record(visitorId, EventType.CHOICE, null, Map.of("sessionId", 1L, "choiceId", 2L));
        entityManager.flush();

        assertThat(queryCounter.inserts()).isEqualTo(1);
        assertThat(queryCounter.updates()).isZero();
    }
}
