package com.yournextcut.push;

/**
 * 알림 종류 (web-push.md 2장). 광고성은 수신 동의·야간 금지·"(광고)" 표시 대상 (정보통신망법 50조)
 */
public enum PushKind {
    /** 새 작품·새 회차: 관리자가 보냄 */
    NEW_STORY(true, "new_story_enabled"),
    /** 출석 리마인더: 매일 20시 자동 */
    ATTENDANCE(true, "attendance_enabled"),
    /** 운영 공지 (약관 변경·점검): 관리자가 보냄 */
    NOTICE(false, "notice_enabled");

    private final boolean marketing;
    /** 이 종류를 켰는지 나타내는 push_subscription 컬럼. SQL에 그대로 넣으므로 사용자 값이 아닌 여기 고정 값만 */
    private final String column;

    PushKind(boolean marketing, String column) {
        this.marketing = marketing;
        this.column = column;
    }

    public boolean marketing() {
        return marketing;
    }

    String column() {
        return column;
    }
}
