package com.yournextcut.push;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** VAPID 키 (web-push.md 4장). 개인 키는 환경 변수로만. 둘 중 하나라도 비면 알림 기능이 꺼짐 */
@ConfigurationProperties("app.push")
public record PushProperties(String vapidPublicKey, String vapidPrivateKey, String vapidSubject) {

    public boolean isConfigured() {
        return vapidPublicKey != null && !vapidPublicKey.isBlank()
                && vapidPrivateKey != null && !vapidPrivateKey.isBlank();
    }
}
