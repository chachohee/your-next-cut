package com.yournextcut.admin;

/** 루트가 관리자에게 주고 회수하는 권한 (api.md 4.0-3). 계정 관리는 여기 없음: 루트만 하고 위임할 수 없음 */
public enum AdminPermission {
    STORY_EDIT,
    EPISODE_PUBLISH,
    GENRE_MANAGE,
    METRICS_VIEW;

    /** Spring Security 권한 이름 */
    public String authority() {
        return "PERM_" + name();
    }
}
