package com.yournextcut.support;

import com.yournextcut.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/**
 * @IntegrationTest와 같은 설정이지만 테스트 트랜잭션(롤백)이 없음 → 여러 스레드가 실제로 커밋하는 동시성 테스트용.
 * 설정 값을 @IntegrationTest와 똑같이 맞춰야 Spring 컨텍스트·MySQL 컨테이너를 같이 씀. 데이터는 테스트가 직접 지움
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
        "app.admin.two-factor-key=" + AdminTestAccount.TWO_FACTOR_KEY
})
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, QueryCounter.class})
public @interface CommittingIntegrationTest {
}
