package com.yournextcut.support;

import com.yournextcut.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/**
 * API 통합 테스트 공통 설정. 모든 테스트 클래스가 같은 설정을 써야 Spring 컨텍스트와 MySQL 컨테이너를 하나로 재사용함.
 * 각 테스트는 트랜잭션 안에서 돌고 끝나면 롤백.
 * Hibernate 통계를 켜서 API 한 번에 SQL이 몇 번 나가는지 확인 (N+1 검사)
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN",
        "app.stat.scheduler.enabled=false",
        "app.retention.scheduler.enabled=false",
        "app.admin.username=" + AdminTestAccount.USERNAME,
        "app.admin.password-hash=" + AdminTestAccount.PASSWORD_HASH,
        "app.admin.two-factor-key=" + AdminTestAccount.TWO_FACTOR_KEY,
        // 카카오 연결 해제 웹훅이 확인하는 어드민 키 (실제 카카오 호출은 테스트마다 KakaoUnlinkClient를 가짜로 바꿈)
        "app.kakao.admin-key=" + IntegrationTest.KAKAO_ADMIN_KEY,
        // 웹 푸시: 테스트 전용 VAPID 키 (운영 키 아님). 실제 전송은 테스트마다 PushGateway를 가짜로 바꿈
        "app.push.vapid-public-key=" + IntegrationTest.VAPID_PUBLIC_KEY,
        "app.push.vapid-private-key=" + IntegrationTest.VAPID_PRIVATE_KEY
})
@AutoConfigureMockMvc
@Transactional
@Import({TestcontainersConfiguration.class, QueryCounter.class})
public @interface IntegrationTest {

    String KAKAO_ADMIN_KEY = "test-kakao-admin-key";
    String VAPID_PUBLIC_KEY = "BPArjZ55fKDgZdu8s5gUzHYa5nOK5kybL5eLA8-a3539Vkhtv8Mhv9tAqIgQIQDoCPIFN0vC462zxkBQab0_L8k";
    // 테스트에서만 쓰려고 만든 키 (운영 키 아님, 운영은 환경 변수 VAPID_PRIVATE_KEY)
    String VAPID_PRIVATE_KEY = "AI98C3RYwAjdcwf8TOKScDARvEsf2uUZ7XPv9k52f1Y"; // gitleaks:allow
}
