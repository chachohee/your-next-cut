package com.yournextcut.admin;

/** Spring Security 권한 이름. 권한 4가지는 AdminPermission.authority() */
public final class AdminAuthorities {

    /** 로그인한 관리자 (루트 포함) */
    public static final String ADMIN = "ROLE_ADMIN";
    /** 루트만: 계정 관리, 수정 이력 */
    public static final String ROOT = "ROLE_ROOT";

    private AdminAuthorities() {
    }
}
