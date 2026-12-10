package com.yournextcut.admin;

import java.io.Serializable;
import org.jspecify.annotations.Nullable;

/**
 * 세션에 저장하는 로그인한 관리자. 권한은 넣지 않음: 요청마다 DB에서 다시 읽음 (AdminSessionFilter)
 *
 * @param adminId        DB 관리자 id. 루트면 null
 * @param sessionVersion 로그인할 때의 계정 session_version. 비활성화·비밀번호 초기화로 값이 바뀌면 이 세션은 끊김
 */
public record AdminPrincipal(@Nullable Long adminId, String username, boolean root, int sessionVersion)
        implements Serializable {

    public static AdminPrincipal root(String username) {
        return new AdminPrincipal(null, username, true, 0);
    }

    public static AdminPrincipal account(long adminId, String username, int sessionVersion) {
        return new AdminPrincipal(adminId, username, false, sessionVersion);
    }

    @Override
    public String toString() {
        return username; // Authentication.getName()이 아이디를 돌려주도록
    }
}
