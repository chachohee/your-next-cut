package com.yournextcut.admin.audit;

import com.yournextcut.admin.AdminAuthenticationProvider;
import com.yournextcut.admin.AdminPrincipal;
import com.yournextcut.admin.AdminSessionFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.UrlPathHelper;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * 관리자 수정 이력 (api.md 4.0-4, Notion T-14). 관리자 API의 바꾸는 요청을 성공·실패 모두 남김.
 * 회원 조회(`/api/admin/members/**`)는 개인정보를 보는 일이라 조회(GET)도 남김: 누가 언제 어느 회원을 봤는지 (4.0-5).
 * 기능마다 기록 코드를 넣지 않고 여기 한 곳에서 남겨서, API가 늘어나도 빠지지 않음.
 *
 * <p>Spring Security보다 <b>바깥</b>에 둠(SecurityConfig의 필터 순서): 권한·CSRF로 거절된 요청도 기록하려고.
 * "누가"는 AdminSessionFilter(로그인한 관리자)나 로그인 API가 요청 속성에 넣어 둔 값.
 * 로그인하지 않은 요청은 남기지 않음 (로그인 시도는 입력한 아이디로 남김)
 *
 * <p>요청이 끝난 뒤 따로 저장하므로, 저장이 실패하면 변경은 됐는데 이력이 없을 수 있음 → 서버 로그에 남김
 */
@Slf4j
public class AdminAuditFilter extends OncePerRequestFilter {

    static final int BODY_LIMIT = 256 * 1024;
    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private static final Set<String> SECRET_FIELDS = Set.of("password", "currentPassword", "newPassword", "oneTimeCode");
    private static final String LOGIN_PATH = "/api/admin/login";
    /** 조회도 남기는 주소: 개인정보 조회 기록 */
    private static final String PERSONAL_DATA_PATH = "/api/admin/members"; // 남는 쪽으로 넓게: /members, /members/**
    private static final String MASK = "***";
    private static final UrlPathHelper PATH_HELPER = new UrlPathHelper();

    private final AdminAuditLogRepository auditLogRepository;
    private final AdminAuthenticationProvider authenticationProvider;
    private final ObjectMapper objectMapper;

    public AdminAuditFilter(AdminAuditLogRepository auditLogRepository,
                            AdminAuthenticationProvider authenticationProvider, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.authenticationProvider = authenticationProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 인코딩된 주소(%6Dembers)로 피해 가지 않게, 권한 규칙과 같이 디코딩한 경로로 판단
        String path = PATH_HELPER.getPathWithinApplication(request);
        if (!path.startsWith("/api/admin/")) {
            return true;
        }
        return READ_METHODS.contains(request.getMethod()) && !path.startsWith(PERSONAL_DATA_PATH);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ContentCachingRequestWrapper wrapped = new ContentCachingRequestWrapper(request, BODY_LIMIT);
        int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        try {
            chain.doFilter(wrapped, response);
            status = response.getStatus();
        } finally {
            record(wrapped, status);
        }
    }

    private void record(ContentCachingRequestWrapper request, int status) {
        try {
            byte[] body = readBody(request);
            @Nullable JsonNode json = parse(body);
            AdminPrincipal actor = (AdminPrincipal) request.getAttribute(AdminSessionFilter.ACTOR_ATTRIBUTE);
            boolean login = LOGIN_PATH.equals(request.getRequestURI());

            String username;
            @Nullable Long adminId = null;
            boolean root;
            if (actor != null) {
                username = actor.username();
                adminId = actor.adminId();
                root = actor.root();
            } else if (login) { // 로그인 실패: 입력한 아이디
                username = json != null && json.path("username").isString() ? json.path("username").asString() : "";
                root = authenticationProvider.isRootUsername(username);
            } else {
                return; // 로그인하지 않은 요청은 아무것도 바꾸지 못하므로 남기지 않음
            }

            String path = request.getRequestURI()
                    + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
            auditLogRepository.insert(adminId, truncate(username, 100), root, request.getMethod(),
                    truncate(path, 255), status, bodyJson(body, json), request.getRemoteAddr(), LocalDateTime.now());
        } catch (RuntimeException | IOException e) {
            log.error("관리자 수정 이력을 저장하지 못했습니다: {} {}", request.getMethod(), request.getRequestURI(), e);
        }
    }

    /** 권한·CSRF로 거절돼 본문을 읽지 않은 요청도 남기도록, 남은 본문을 마저 읽음 */
    private static byte[] readBody(ContentCachingRequestWrapper request) throws IOException {
        if (request.getContentAsByteArray().length == 0 && request.getContentLengthLong() != 0) {
            StreamUtils.drain(request.getInputStream());
        }
        return request.getContentAsByteArray();
    }

    private @Nullable JsonNode parse(byte[] body) {
        if (body.length == 0 || body.length >= BODY_LIMIT) {
            return null;
        }
        try {
            return objectMapper.readTree(body);
        } catch (JacksonException e) {
            return null;
        }
    }

    /** 비밀번호·인증 숫자는 ***로. JSON이 아니면 내용 없이 표시만, 너무 크면 잘렸다는 표시만 */
    private @Nullable String bodyJson(byte[] body, @Nullable JsonNode json) {
        if (body.length == 0) {
            return null;
        }
        if (body.length >= BODY_LIMIT) {
            return "{\"truncated\": true}";
        }
        if (json == null) {
            return "{\"notJson\": true}";
        }
        mask(json);
        return objectMapper.writeValueAsString(json);
    }

    private static void mask(JsonNode node) {
        if (node instanceof ObjectNode object) {
            List<String> names = new ArrayList<>();
            object.properties().forEach(e -> names.add(e.getKey()));
            for (String name : names) {
                if (SECRET_FIELDS.contains(name)) {
                    object.put(name, MASK);
                } else {
                    mask(object.get(name));
                }
            }
        } else if (node.isArray()) {
            node.forEach(AdminAuditFilter::mask);
        }
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
