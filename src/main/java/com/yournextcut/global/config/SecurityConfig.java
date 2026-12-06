package com.yournextcut.global.config;

import static com.yournextcut.admin.AdminAuthorities.ADMIN;
import static com.yournextcut.admin.AdminAuthorities.ROOT;

import com.yournextcut.admin.AdminAuthenticationProvider;
import com.yournextcut.admin.AdminPermission;
import com.yournextcut.admin.AdminSessionFilter;
import com.yournextcut.admin.account.AdminAccountRepository;
import com.yournextcut.admin.AdminProperties;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 관리자 API만 보호 (security.md 1번, 권한은 api.md 4.0-3). 사용자 API는 로그인이 없고 쿠키 대신 X-Visitor-Id 헤더를 쓰므로 그대로 통과.
 * 인증·권한 실패도 다른 에러와 같은 ProblemDetail + code로 응답하도록 GlobalExceptionHandler에 넘김
 */
@Configuration
@EnableConfigurationProperties(AdminProperties.class)
public class SecurityConfig {

    private static final String ADMIN_API = "/api/admin/";

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository,
            AdminAccountRepository accountRepository,
            AdminAuthenticationProvider authenticationProvider,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        http
                // 권한 표: api.md 4.0-3. 위에서부터 처음 맞는 규칙 하나만 적용
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/csrf", "/api/admin/login").permitAll()
                        // 계정 관리·수정 이력: 조회도 루트만
                        .requestMatchers("/api/admin/accounts/**", "/api/admin/audit-logs/**").hasAuthority(ROOT)
                        // 운영 지표: 조회지만 권한 필요
                        .requestMatchers("/api/admin/metrics/**").hasAuthority(AdminPermission.METRICS_VIEW.authority())
                        // 그 밖의 조회, 내 정보·비밀번호: 로그인한 관리자 모두
                        .requestMatchers(HttpMethod.GET, "/api/admin/**").hasAuthority(ADMIN)
                        .requestMatchers("/api/admin/me", "/api/admin/me/**").hasAuthority(ADMIN)
                        // 바꾸는 요청: 기능별 권한
                        .requestMatchers(HttpMethod.POST, "/api/admin/episodes/*/publish")
                        .hasAuthority(AdminPermission.EPISODE_PUBLISH.authority())
                        .requestMatchers("/api/admin/genres/**").hasAuthority(AdminPermission.GENRE_MANAGE.authority())
                        .requestMatchers("/api/admin/stories/**", "/api/admin/episodes/**", "/api/admin/scenes/**",
                                "/api/admin/choices/**", "/api/admin/media/**")
                        .hasAuthority(AdminPermission.STORY_EDIT.authority())
                        // 표에 없는 바꾸는 요청은 루트만 (새 API를 만들고 규칙을 빠뜨려도 열리지 않게)
                        .requestMatchers("/api/admin/**").hasAuthority(ROOT)
                        .anyRequest().permitAll())
                // 요청마다 계정 상태·권한을 DB에서 다시 읽음. 세션을 읽은 직후(CSRF·로그아웃보다 앞)
                .addFilterAfter(new AdminSessionFilter(accountRepository, authenticationProvider, exceptionResolver),
                        SecurityContextHolderFilter.class)
                // 세션 쿠키로 인증하는 관리자 API만 CSRF 확인. 사용자 API는 쿠키를 쓰지 않아 CSRF 대상이 아님
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .ignoringRequestMatchers(request -> !request.getRequestURI().startsWith(ADMIN_API)))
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
