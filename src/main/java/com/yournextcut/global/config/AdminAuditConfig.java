package com.yournextcut.global.config;

import com.yournextcut.admin.AdminAuthenticationProvider;
import com.yournextcut.admin.audit.AdminAuditFilter;
import com.yournextcut.admin.audit.AdminAuditLogRepository;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/** 수정 이력 필터를 Spring Security 필터보다 바깥(먼저)에 둠: 권한·CSRF로 거절된 요청도 남기려고 */
@Configuration
public class AdminAuditConfig {

    @Bean
    public FilterRegistrationBean<AdminAuditFilter> adminAuditFilter(
            AdminAuditLogRepository auditLogRepository, AdminAuthenticationProvider authenticationProvider,
            ObjectMapper objectMapper) {
        FilterRegistrationBean<AdminAuditFilter> registration = new FilterRegistrationBean<>(
                new AdminAuditFilter(auditLogRepository, authenticationProvider, objectMapper));
        registration.addUrlPatterns("/api/admin/*");
        registration.setOrder(SecurityFilterProperties.DEFAULT_FILTER_ORDER - 1);
        return registration;
    }
}
