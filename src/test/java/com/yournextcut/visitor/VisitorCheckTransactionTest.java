package com.yournextcut.visitor;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.support.CommittingIntegrationTest;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * @CurrentVisitor 방문자 확인(CurrentVisitorArgumentResolver)이 트랜잭션을 따로 열지 않는지, MySQL이 실제로 받은 문장 수로 확인.
 * 테스트 트랜잭션이 있으면 방문자 확인이 그 안에 들어가 버려 보이지 않으므로 커밋하는 테스트로 돌림.
 * 다른 테스트와 동시에 돌지 않으므로(한 JVM, 순서대로) 서버 전체 카운터(GLOBAL STATUS)의 차이 = 이 요청이 보낸 문장
 */
@CommittingIntegrationTest
class VisitorCheckTransactionTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    UUID visitor;

    @BeforeEach
    void setUp() {
        visitor = UUID.randomUUID();
        jdbc.update("INSERT INTO visitor (id, first_seen_at) VALUES (?, ?)", visitor.toString(), LocalDateTime.now());
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM visitor WHERE id = ?", visitor.toString());
    }

    @Test
    void 방문자_확인은_트랜잭션을_따로_열지_않는다() {
        // 내 계정 조회: 방문자 확인 + 회원 조회. 회원 조회(findByVisitorId)는 인터페이스에 선언한 조회 메서드라
        // Spring Data가 트랜잭션을 붙이지 않음 → 이 요청의 COMMIT·SET은 모두 방문자 확인에서 나옴
        mvc.get().uri("/api/me/account").header("X-Visitor-Id", visitor.toString()).exchange(); // 준비 운동
        Map<String, Long> before = counters();

        assertThat(mvc.get().uri("/api/me/account").header("X-Visitor-Id", visitor.toString())).hasStatusOk();

        Map<String, Long> after = counters();
        long commits = after.get("Com_commit") - before.get("Com_commit");
        long sets = after.get("Com_set_option") - before.get("Com_set_option");
        System.out.printf("[visitor-check] COMMIT %d, SET %d per request%n", commits, sets);
        // 바꾸기 전(existsById 기본 = 읽기 전용 트랜잭션): COMMIT 1, SET 4 (autocommit 끄기·켜기, READ ONLY·READ WRITE)
        assertThat(commits).isZero();
        assertThat(sets).isZero();
    }

    private Map<String, Long> counters() {
        return jdbc.query("SHOW GLOBAL STATUS WHERE Variable_name IN ('Com_commit', 'Com_set_option')",
                        (rs, i) -> Map.entry(rs.getString(1), rs.getLong(2)))
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
