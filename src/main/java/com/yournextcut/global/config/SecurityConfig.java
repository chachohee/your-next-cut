package com.yournextcut.global.config;

import static com.yournextcut.admin.AdminAuthorities.ADMIN;
import static com.yournextcut.admin.AdminAuthorities.ROOT;

import com.yournextcut.admin.AdminAuthenticationProvider;
import com.yournextcut.admin.AdminPermission;
import com.yournextcut.admin.AdminSessionFilter;
import com.yournextcut.admin.account.AdminAccountRepository;
import com.yournextcut.admin.AdminProperties;
import com.yournextcut.member.KakaoProperties;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.MemberController;
import com.yournextcut.member.MemberLoginSuccessHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 관리자 API만 보호 (security.md 1번, 권한은 api.md 4.0-3). 사용자 API는 쿠키 대신 X-Visitor-Id 헤더를 쓰므로 그대로 통과.
 * 회원 로그인(/api/auth/**)은 따로 필터 체인 하나 (memberFilterChain).
 * 인증·권한 실패도 다른 에러와 같은 ProblemDetail + code로 응답하도록 GlobalExceptionHandler에 넘김
 */
@Configuration
@EnableConfigurationProperties({AdminProperties.class, KakaoProperties.class})
public class SecurityConfig {

    private static final String ADMIN_API = "/api/admin/";

    /**
     * 회원 로그인 (api.md 3.12~3.14, security.md 8번): 카카오·구글 OAuth2 로그인만 맡음. 먼저 검사(@Order 1)
     * <ul>
     *   <li>로그인 결과(인증 객체)를 세션에 저장하지 않음(요청 하나에서만 씀): 로그인 뒤에는 대표 방문자 UUID로 기록을 읽고,
     *       같은 브라우저의 관리자 로그인(세션의 인증 객체)을 덮어쓰지 않게</li>
     *   <li>CSRF 토큰 없음: 바꾸는 요청은 X-Visitor-Id 헤더를 요구하고(다른 사이트는 못 붙임),
     *       카카오·구글에서 돌아오는 요청은 OAuth2 state 값으로 위조를 막음</li>
     *   <li>loginPage를 지정해 Spring의 기본 로그인 화면을 만들지 않음 (로그인 화면은 프론트 /login)</li>
     * </ul>
     */
    @Bean
    @Order(1)
    public SecurityFilterChain memberFilterChain(HttpSecurity http, MemberLoginSuccessHandler successHandler)
            throws Exception {
        http
                .securityMatcher("/api/auth/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable())
                .securityContext(context -> context
                        .securityContextRepository(new RequestAttributeSecurityContextRepository()))
                .requestCache(cache -> cache.disable())
                .oauth2Login(oauth2 -> oauth2
                        .loginPage("/login")
                        .authorizationEndpoint(endpoint -> endpoint.baseUri(MemberController.AUTHORIZATION_BASE_URI))
                        .redirectionEndpoint(endpoint -> endpoint.baseUri(MemberController.CALLBACK_BASE_URI + "/*"))
                        .successHandler(successHandler)
                        // 취소·실패: 화면에서 "로그인하지 못했어요" 안내
                        .failureHandler((request, response, e) -> response.sendRedirect("/login/complete?error")));
        return http.build();
    }

    @Bean
    @Order(2)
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
                        .requestMatchers("/api/admin/csrf", "/api/admin/login", "/api/admin/login/2fa").permitAll()
                        // 계정 관리·수정 이력: 조회도 루트만
                        .requestMatchers("/api/admin/accounts/**", "/api/admin/audit-logs/**").hasAuthority(ROOT)
                        // 회원 조회: 개인정보라 조회지만 권한 필요 (조회도 수정 이력에 남음)
                        .requestMatchers("/api/admin/members/**").hasAuthority(AdminPermission.MEMBER_VIEW.authority())
                        // 알림 보내기·보낸 기록
                        .requestMatchers("/api/admin/push/**").hasAuthority(AdminPermission.PUSH_SEND.authority())
                        // 운영 지표: 조회지만 권한 필요
                        .requestMatchers("/api/admin/metrics/**").hasAuthority(AdminPermission.METRICS_VIEW.authority())
                        // 그 밖의 조회, 내 정보·비밀번호: 로그인한 관리자 모두
                        .requestMatchers(HttpMethod.GET, "/api/admin/**").hasAuthority(ADMIN)
                        .requestMatchers("/api/admin/me", "/api/admin/me/**").hasAuthority(ADMIN)
                        // 바꾸는 요청: 기능별 권한
                        // 공개 여부를 정하는 요청: 회차 공개, 작품 비공개·다시 공개, 홈 대표 지정·풀기
                        .requestMatchers(HttpMethod.POST, "/api/admin/episodes/*/publish",
                                "/api/admin/stories/*/hide", "/api/admin/stories/*/show",
                                "/api/admin/stories/*/feature", "/api/admin/stories/*/unfeature")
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
