package com.yournextcut.member;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * 카카오 "연결 끊기" (카카오 로그인 REST API 연결 해제). 카카오 가이드: 서비스 탈퇴 과정에 연결 해제 요청을 반드시 포함.
 * 액세스 토큰을 저장하지 않으므로 앱 어드민 키 + 회원번호(user_id) 방식으로 호출함
 *
 * <p>이미 끊긴 사용자(사용자가 카카오 쪽에서 먼저 끊음)면 카카오가 400 + code -101을 돌려줌 → 끊긴 상태가 목표라 성공으로 봄.
 * -101이 연결 끊기 API에도 쓰인다는 문장은 문서의 공통 에러 표에서 확인한 것이라, 앱 등록 뒤 실제 응답으로 한 번 더 확인 [ ]
 */
@Slf4j
@Component
public class KakaoUnlinkClient {

    static final int NOT_LINKED = -101;

    private final KakaoProperties properties;
    private final RestClient restClient;

    @Autowired
    public KakaoUnlinkClient(KakaoProperties properties) {
        this(properties, RestClient.builder().requestFactory(timeouts()));
    }

    /** 테스트에서 MockRestServiceServer를 붙인 builder를 넣음 */
    KakaoUnlinkClient(KakaoProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.restClient = builder.baseUrl(properties.apiBaseUrl()).build();
    }

    /** 탈퇴 요청이 카카오 응답을 오래 기다리며 붙잡히지 않게 */
    private static SimpleClientHttpRequestFactory timeouts() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    /** 끊었거나 이미 끊긴 상태면 정상 종료. 그 밖에는 503 SOCIAL_UNLINK_FAILED (탈퇴를 진행하지 않음) */
    public void unlink(String kakaoUserId) {
        if (!properties.isConfigured()) {
            log.warn("KAKAO_ADMIN_KEY가 없어 카카오 연결을 끊지 못함");
            throw new BusinessException(ErrorCode.SOCIAL_UNLINK_FAILED);
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("target_id_type", "user_id");
        form.add("target_id", kakaoUserId);
        try {
            restClient.post()
                    .uri("/v1/user/unlink")
                    .header("Authorization", "KakaoAK " + properties.adminKey())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (isNotLinked(e)) {
                // 사용자가 카카오 쪽에서 먼저 끊은 경우. 실제로 -101이 오는지 확인하려고 남김 (회원번호는 남기지 않음)
                log.info("카카오 연결 끊기: 이미 끊긴 회원(-101)이라 성공으로 처리");
                return;
            }
            // 응답 본문에 회원번호가 들어 있을 수 있어 상태 코드만 남김
            log.warn("카카오 연결 끊기 실패: HTTP {}", e.getStatusCode().value());
            throw new BusinessException(ErrorCode.SOCIAL_UNLINK_FAILED);
        } catch (RestClientException e) {
            log.warn("카카오 연결 끊기 실패: {}", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.SOCIAL_UNLINK_FAILED);
        }
    }

    private static boolean isNotLinked(RestClientResponseException e) {
        if (e.getStatusCode().value() != HttpStatus.BAD_REQUEST.value()) {
            return false;
        }
        try {
            KakaoError error = e.getResponseBodyAs(KakaoError.class);
            return error != null && error.code() != null && error.code() == NOT_LINKED;
        } catch (RuntimeException parseFailure) {
            return false;
        }
    }

    record KakaoError(Integer code, String msg) {
    }
}
