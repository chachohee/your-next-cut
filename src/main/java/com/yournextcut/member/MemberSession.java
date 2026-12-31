package com.yournextcut.member;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.jspecify.annotations.Nullable;

/**
 * 회원 로그인에 쓰는 세션 값 (api.md 3.12~3.14). 로그인 뒤 기록은 대표 방문자 UUID(X-Visitor-Id)로 읽고,
 * 포인트를 쓸 때만 MEMBER_ID로 이 브라우저에서 정말 로그인했는지 확인함 (security.md 8번). 나머지 값은 로그인 도중에만 씀
 */
public final class MemberSession {

    /** 로그인을 누른 기기의 방문자: 돌아왔을 때 이 기기 기록을 합치려고 */
    static final String DEVICE_VISITOR = "ync.member.deviceVisitor";

    /** 처음 로그인한 사람의 로그인 식별자: 가입 동의를 받을 때까지 */
    static final String PENDING_SIGNUP = "ync.member.pendingSignup";

    /** 가입한 회원의 로그인 결과: 프론트가 한 번 읽어 가면 지움 */
    static final String LOGIN_RESULT = "ync.member.loginResult";

    /** 로그인한 회원 id. 세션이 끝나면(30분 동안 요청이 없으면) 없어져 포인트를 쓸 때 다시 로그인 */
    static final String MEMBER_ID = "ync.member.id";

    private MemberSession() {
    }

    /** 이 브라우저에서 로그인한 회원 id. 없으면 null (세션을 새로 만들지 않음) */
    public static @Nullable Long memberId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (Long) session.getAttribute(MEMBER_ID);
    }
}
