package com.yournextcut.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLIntegrityConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;

/** DB 제약 위반 응답: 방문자 FK면 401(방문자가 막 지워짐), 그 밖은 500으로 숨김 */
class DataIntegrityHandlingTest {

    GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void 방문자_FK_위반이면_401_VISITOR_NOT_FOUND() {
        ProblemDetail problem = handler.handleDataIntegrity(violation(
                "Cannot add or update a child row: a foreign key constraint fails (`ync`.`play_session`, "
                        + "CONSTRAINT `fk_play_session_visitor` FOREIGN KEY (`visitor_id`) REFERENCES `visitor` (`id`))"));

        assertThat(problem.getStatus()).isEqualTo(401);
        assertThat(problem.getProperties()).containsEntry("code", "VISITOR_NOT_FOUND");
    }

    @Test
    void 다른_제약_위반이면_500으로_내용을_숨긴다() {
        ProblemDetail problem = handler.handleDataIntegrity(violation(
                "Duplicate entry 'x' for key 'genre.uk_genre_code'"));

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getProperties()).containsEntry("code", "INTERNAL_ERROR");
        assertThat(problem.getDetail()).doesNotContain("uk_genre_code");
    }

    private static DataIntegrityViolationException violation(String mysqlMessage) {
        return new DataIntegrityViolationException("could not execute statement",
                new SQLIntegrityConstraintViolationException(mysqlMessage));
    }
}
