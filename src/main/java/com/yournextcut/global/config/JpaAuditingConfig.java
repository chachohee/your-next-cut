package com.yournextcut.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * created_at, updated_at 자동 기록.
 * Application 클래스가 아니라 별도 설정으로 둬서 @WebMvcTest처럼 JPA 없는 테스트에서 빠지게 함.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
