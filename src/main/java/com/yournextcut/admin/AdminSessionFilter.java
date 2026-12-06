package com.yournextcut.admin;

import com.yournextcut.admin.account.AdminAccount;
import com.yournextcut.admin.account.AdminAccountRepository;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 관리자 요청마다 계정 상태와 권한을 DB에서 다시 읽음 (api.md 4.0-3, security.md 1번).
 * 세션에 넣어 둔 권한을 믿지 않으므로 루트가 권한을 회수하거나 비활성화하면 다음 요청부터 바로 적용됨.
 *
 * <ul>
 *   <li>계정이 없거나 비활성, 세션 버전이 다르면(비밀번호 초기화·변경) 세션을 끊고 401</li>
 *   <li>임시 비밀번호 상태면 비밀번호 변경·내 정보·로그아웃 말고는 403 PASSWORD_CHANGE_REQUIRED</li>
 *   <li>그 외에는 이번 요청에만 쓸 권한을 새로 정함 (세션에는 저장하지 않음)</li>
 * </ul>
 * CSRF·로그아웃보다 앞에 둬서, 끊긴 세션은 어떤 요청이든 먼저 401이 됨. 수정 이력의 "누가"도 여기서 정함
 */
public class AdminSessionFilter extends OncePerRequestFilter {

    /** 수정 이력 필터가 읽는 요청 속성: 이번 요청의 관리자 */
    public static final String ACTOR_ATTRIBUTE = AdminSessionFilter.class.getName() + ".actor";

    private static final Set<String> ALLOWED_WHILE_PASSWORD_CHANGE = Set.of(
            "/api/admin/me", "/api/admin/me/password", "/api/admin/csrf", "/api/admin/logout");

    private final AdminAccountRepository accountRepository;
    private final AdminAuthenticationProvider authenticationProvider;
    private final HandlerExceptionResolver exceptionResolver;

    public AdminSessionFilter(AdminAccountRepository accountRepository,
                              AdminAuthenticationProvider authenticationProvider,
                              HandlerExceptionResolver exceptionResolver) {
        this.accountRepository = accountRepository;
        this.authenticationProvider = authenticationProvider;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/admin/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (current == null || !(current.getPrincipal() instanceof AdminPrincipal principal)) {
            chain.doFilter(request, response);
            return;
        }
        request.setAttribute(ACTOR_ATTRIBUTE, principal);

        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(AdminAuthorities.ADMIN));
        if (principal.root()) {
            if (!authenticationProvider.isRootUsername(principal.username())) { // 루트 아이디를 바꿔 다시 배포함
                reject(request, response, ErrorCode.ADMIN_UNAUTHORIZED, true);
                return;
            }
            authorities.add(new SimpleGrantedAuthority(AdminAuthorities.ROOT));
            for (AdminPermission permission : AdminPermission.values()) {
                authorities.add(new SimpleGrantedAuthority(permission.authority()));
            }
        } else {
            AdminAccount account = accountRepository.findWithPermissions(principal.adminId()).orElse(null);
            if (account == null || !account.isEnabled() || account.getSessionVersion() != principal.sessionVersion()) {
                reject(request, response, ErrorCode.ADMIN_UNAUTHORIZED, true);
                return;
            }
            if (account.isPasswordChangeRequired()
                    && !ALLOWED_WHILE_PASSWORD_CHANGE.contains(request.getRequestURI())) {
                reject(request, response, ErrorCode.PASSWORD_CHANGE_REQUIRED, false);
                return;
            }
            for (AdminPermission permission : account.permissionSet()) {
                authorities.add(new SimpleGrantedAuthority(permission.authority()));
            }
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities));
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, ErrorCode code,
                        boolean endSession) {
        if (endSession) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
        }
        exceptionResolver.resolveException(request, response, null, new BusinessException(code));
    }
}
