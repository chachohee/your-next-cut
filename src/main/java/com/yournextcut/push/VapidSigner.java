package com.yournextcut.push;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * VAPID (RFC 8292): 이 알림을 우리 서버가 보냈다는 서명. 푸시 서비스 출처(aud)마다 ES256 JWT를 만들어
 * {@code Authorization: vapid t=JWT, k=공개 키}로 붙임. 브라우저가 구독할 때 받은 공개 키와 맞아야 푸시 서비스가 전달함
 */
class VapidSigner {

    /** JWT 유효 시간. RFC 8292는 24시간 이하. 절반이 지나면 새로 만듦 */
    static final Duration LIFETIME = Duration.ofHours(12);

    private final PrivateKey privateKey;
    private final String publicKey;
    private final String subject;
    private final Map<String, Token> tokens = new ConcurrentHashMap<>();

    private record Token(String value, Instant renewAt) {
    }

    VapidSigner(PushProperties properties) {
        try {
            this.privateKey = WebPushCrypto.decodePrivateKey(WebPushCrypto.base64Url(properties.vapidPrivateKey()));
            WebPushCrypto.decodePublicKey(WebPushCrypto.base64Url(properties.vapidPublicKey())); // 형식 확인
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("VAPID 키 형식이 올바르지 않습니다 (scripts/generate-vapid-keys.sh로 만든 값)", e);
        }
        this.publicKey = properties.vapidPublicKey();
        this.subject = properties.vapidSubject();
    }

    /** endpoint의 출처(https://fcm.googleapis.com 등)에 맞는 Authorization 헤더 값 */
    String authorization(URI endpoint, Instant now) {
        String audience = endpoint.getScheme() + "://" + endpoint.getRawAuthority();
        Token token = tokens.compute(audience, (key, current) ->
                current != null && now.isBefore(current.renewAt()) ? current : sign(key, now));
        return "vapid t=" + token.value() + ", k=" + publicKey;
    }

    private Token sign(String audience, Instant now) {
        String header = encode("{\"typ\":\"JWT\",\"alg\":\"ES256\"}");
        String claims = encode("{\"aud\":\"%s\",\"exp\":%d,\"sub\":\"%s\"}"
                .formatted(audience, now.plus(LIFETIME).getEpochSecond(), subject));
        String input = header + "." + claims;
        try {
            // JWT의 ES256 서명은 r||s 64바이트. JDK 기본(DER)이 아니라 P1363 형식으로 받음
            Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
            signature.initSign(privateKey);
            signature.update(input.getBytes(StandardCharsets.US_ASCII));
            String jwt = input + "." + WebPushCrypto.base64Url(signature.sign());
            return new Token(jwt, now.plus(LIFETIME.dividedBy(2)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("VAPID 서명 실패", e);
        }
    }

    private static String encode(String json) {
        return WebPushCrypto.base64Url(json.getBytes(StandardCharsets.UTF_8));
    }
}
