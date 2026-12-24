package com.yournextcut.admin;

/** 루트가 관리자에게 주고 회수하는 권한 (api.md 4.0-3). 계정 관리는 여기 없음: 루트만 하고 위임할 수 없음 */
public enum AdminPermission {
    STORY_EDIT,
    EPISODE_PUBLISH,
    GENRE_MANAGE,
    METRICS_VIEW,
    /** 회원 조회 (문의 처리). 조회도 수정 이력에 남음 (api.md 4.0-5) */
    MEMBER_VIEW,
    /** 알림 보내기: 새 작품·운영 공지 (api.md 4.0-6) */
    PUSH_SEND;

    /** Spring Security 권한 이름 */
    public String authority() {
        return "PERM_" + name();
    }
}
