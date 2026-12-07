package com.yournextcut.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** 카카오 연결 끊기 요청 모양과 응답 처리 (카카오 로그인 REST API "연결 해제") */
class KakaoUnlinkClientTest {

    static final String URL = "https://kapi.example/v1/user/unlink";

    MockRestServiceServer server;
    KakaoUnlinkClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new KakaoUnlinkClient(new KakaoProperties("test-admin-key", "https://kapi.example"), builder);
    }

    @Test
    void 어드민_키와_회원번호로_연결_끊기를_요청한다() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "KakaoAK test-admin-key"))
                .andExpect(content().formDataContains(Map.of("target_id_type", "user_id", "target_id", "4242")))
                .andRespond(withSuccess("{\"id\":4242}", MediaType.APPLICATION_JSON));

        assertThatCode(() -> client.unlink("4242")).doesNotThrowAnyException();
        server.verify();
    }

    @Test
    void 이미_끊긴_사용자_101이면_성공으로_본다() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"msg\":\"NotRegisteredUserException\",\"code\":-101}"));

        assertThatCode(() -> client.unlink("4242")).doesNotThrowAnyException();
    }

    @Test
    void 다른_400이나_서버_오류면_SOCIAL_UNLINK_FAILED() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"msg\":\"invalid\",\"code\":-2}"));
        assertFailed();

        server.reset();
        server.expect(requestTo(URL)).andRespond(withServerError());
        assertFailed();
    }

    @Test
    void 어드민_키가_없으면_요청하지_않고_SOCIAL_UNLINK_FAILED() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer noCalls = MockRestServiceServer.bindTo(builder).build();
        KakaoUnlinkClient notConfigured = new KakaoUnlinkClient(new KakaoProperties("not-set", "https://kapi.example"), builder);

        assertThatThrownBy(() -> notConfigured.unlink("4242"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SOCIAL_UNLINK_FAILED));
        noCalls.verify();
    }

    private void assertFailed() {
        assertThatThrownBy(() -> client.unlink("4242"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SOCIAL_UNLINK_FAILED));
    }
}
