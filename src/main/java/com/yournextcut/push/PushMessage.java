package com.yournextcut.push;

import java.time.ZonedDateTime;

/**
 * 실제로 보내는 알림 문구. 광고성은 서버가 제목 앞 "(광고)", 본문 끝 수신거부 방법을 붙임 → 관리자가 빠뜨릴 수 없음 (web-push.md 2장)
 */
public record PushMessage(PushKind kind, String title, String body, String url) {

    static final String SERVICE_NAME = "다음 컷은 네가";
    static final String OPT_OUT = "수신거부: 내 계정 › 설정 › 알림";
    /** 광고성 알림을 보낼 수 없는 시간 (한국 시간 21시~8시) */
    static final int QUIET_FROM = 21;
    static final int QUIET_UNTIL = 8;

    public static PushMessage of(PushKind kind, String text, String url) {
        if (kind.marketing()) {
            return new PushMessage(kind, "(광고) " + SERVICE_NAME, text + "\n" + OPT_OUT, url);
        }
        return new PushMessage(kind, SERVICE_NAME + " 공지", text, url);
    }

    /** now는 한국 시간 */
    public static boolean isQuietHours(ZonedDateTime now) {
        int hour = now.getHour();
        return hour >= QUIET_FROM || hour < QUIET_UNTIL;
    }
}
