package com.yournextcut.global.config;

import com.yournextcut.admin.AdminAuthenticationProvider;
import com.yournextcut.admin.AdminProperties;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 관리자 API만 보호 (security.md 1번). 사용자 API는 로그인이 없고 쿠키 대신 X-Visitor-Id 헤더를 쓰므로 그대로 통과.
 * 인증·권한 실패도 다른 에러와 같은 ProblemDetail + code로 응답하도록 GlobalExceptionHandler에 넘김
 */
@Configuration
@EnableConfigurationProperties(AdminProperties.class)
public class SecurityConfig {

    private static final String ADMIN = "/api/admin/";

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/csrf", "/api/admin/login").permitAll()
                        .requestMatchers("/api/admin/**").hasAuthority(AdminAuthenticationProvider.ROLE_ADMIN)
                        .anyRequest().permitAll())
                // 세션 쿠키로 인증하는 관리자 API만 CSRF 확인. 사용자 API는 쿠키를 쓰지 않아 CSRF 대상이 아님
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .ignoringRequestMatchers(request -> !request.getRequestURI().startsWith(ADMIN)))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .requestCache(cache -> cache.disable())
                .logout(logout -> logout
                        .logoutUrl("/api/admin/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) -> exceptionResolver.resolveException(
                                request, response, null, new BusinessException(ErrorCode.ADMIN_UNAUTHORIZED)))
                        .accessDeniedHandler((request, response, e) -> exceptionResolver.resolveException(
                                request, response, null, new BusinessException(e instanceof CsrfException
                                        ? ErrorCode.CSRF_TOKEN_INVALID
                                        : ErrorCode.ACCESS_DENIED))));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** 토큰은 서버 세션에 보관하고, 프론트에는 GET /api/admin/csrf 응답 본문으로 줌 */
    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }
}
