package com.yournextcut.push;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** SSRF 막기: 알려진 푸시 서비스의 https 주소만 (web-push.md 4장) */
class PushEndpointPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "https://fcm.googleapis.com/fcm/send/abc:APA91b",
            "https://web.push.apple.com/QGuQyavXutnMH",
            "https://updates.push.services.mozilla.com/wpush/v2/gAAAAA",
            "https://wns2-par02p.notify.windows.com/w/?token=BQYAAA",
            "https://FCM.googleapis.com/fcm/send/abc"})
    void 푸시_서비스_주소는_받는다(String endpoint) {
        assertThat(PushEndpointPolicy.allows(endpoint)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://fcm.googleapis.com/fcm/send/abc",          // https 아님
            "https://169.254.169.254/latest/meta-data/",      // 클라우드 메타데이터
            "https://localhost/api/admin",
            "https://fcm.googleapis.com.evil.com/x",          // 앞부분만 같은 다른 호스트
            "https://evilpush.apple.com/x",                   // .push.apple.com으로 끝나지 않음
            "https://user@fcm.googleapis.com/x",              // 사용자 정보로 호스트 속이기
            "https://fcm.googleapis.com:8443/x",              // 다른 포트
            "not a url",
            ""})
    void 그_밖의_주소는_거절한다(String endpoint) {
        assertThat(PushEndpointPolicy.allows(endpoint)).isFalse();
    }

    @org.junit.jupiter.api.Test
    void 너무_긴_주소는_거절() {
        assertThat(PushEndpointPolicy.allows("https://fcm.googleapis.com/" + "a".repeat(2048))).isFalse();
    }
}
