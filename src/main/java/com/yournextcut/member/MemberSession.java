package com.yournextcut.member;

/**
 * 로그인 도중에만 쓰는 세션 값 (api.md 3.12~3.14). 로그인이 끝나면 회원 상태를 세션에 두지 않음:
 * 로그인 뒤에는 대표 방문자 UUID(X-Visitor-Id)로 기록을 읽으므로, 세션은 카카오·구글을 다녀오는 동안만 필요함
 */
final class MemberSession {

    /** 로그인을 누른 기기의 방문자: 돌아왔을 때 이 기기 기록을 합치려고 */
    static final String DEVICE_VISITOR = "ync.member.deviceVisitor";

    /** 처음 로그인한 사람의 로그인 식별자: 가입 동의를 받을 때까지 */
    static final String PENDING_SIGNUP = "ync.member.pendingSignup";

    /** 가입한 회원의 로그인 결과: 프론트가 한 번 읽어 가면 지움 */
    static final String LOGIN_RESULT = "ync.member.loginResult";

    private MemberSession() {
    }
}
