package com.yournextcut.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import com.yournextcut.visitor.VisitorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(GlobalExceptionHandlerTest.TestController.class)
@AutoConfigureMockMvc(addFilters = false) // 에러 응답 형식만 확인 (보안 필터는 AdminAuthApiTest에서)
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvcTester mvc;

    /** @WebMvcTest가 불러오는 CurrentVisitorArgumentResolver의 의존성 */
    @MockitoBean
    VisitorRepository visitorRepository;

    @Test
    void 비즈니스_예외는_ErrorCode의_상태와_code로_응답한다() {
        assertThat(mvc.get().uri("/test/business"))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("SESSION_FINISHED"))
                .hasPathSatisfying("$.status", v -> assertThat(v).isEqualTo(409))
                .hasPathSatisfying("$.detail", v -> assertThat(v).isEqualTo("이미 엔딩에 도달한 세션입니다."));
    }

    @Test
    void 검증_실패는_INVALID_REQUEST와_필드_정보로_응답한다() {
        assertThat(mvc.post().uri("/test/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("INVALID_REQUEST"))
                .hasPathSatisfying("$.detail", v -> assertThat(v).asString().startsWith("name: "));
    }

    @Test
    void 잘못된_JSON도_code를_붙여_응답한다() {
        assertThat(mvc.post().uri("/test/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{not json"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("INVALID_REQUEST"));
    }

    @Test
    void 예상하지_못한_예외는_내부_메시지를_숨기고_500으로_응답한다() {
        assertThat(mvc.get().uri("/test/unexpected"))
                .hasStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("INTERNAL_ERROR"))
                .hasPathSatisfying("$.detail", v -> assertThat(v).isEqualTo("서버 오류가 발생했습니다."));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/business")
        void business() {
            throw new BusinessException(ErrorCode.SESSION_FINISHED);
        }

        @PostMapping("/test/validation")
        void validation(@Valid @RequestBody NameRequest request) {
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException("DB 비밀번호가 틀렸습니다");
        }

        record NameRequest(@NotBlank String name) {
        }
    }
}
