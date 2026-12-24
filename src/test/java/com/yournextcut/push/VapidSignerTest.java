package com.yournextcut.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yournextcut.support.IntegrationTest;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** VAPID JWT (RFC 8292): 우리 공개 키로 서명이 확인되고, aud는 푸시 서비스 출처, 6시간 동안은 같은 토큰 */
class VapidSignerTest {

    static final PushProperties KEYS = new PushProperties(IntegrationTest.VAPID_PUBLIC_KEY,
            IntegrationTest.VAPID_PRIVATE_KEY, "mailto:contact@yournextcut.com");
    static final Instant NOW = Instant.parse("2026-12-24T03:00:00Z");

    @Test
    void 공개_키로_확인되는_ES256_서명과_aud_exp_sub() throws Exception {
        String header = new VapidSigner(KEYS).authorization(URI.create("https://fcm.googleapis.com/fcm/send/abc"), NOW);

        assertThat(header).startsWith("vapid t=").endsWith(", k=" + IntegrationTest.VAPID_PUBLIC_KEY);
        String jwt = header.substring("vapid t=".length(), header.indexOf(','));
        String[] parts = jwt.split("\\.");
        String claims = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        assertThat(claims).contains("\"aud\":\"https://fcm.googleapis.com\"")
                .contains("\"exp\":" + NOW.plus(Duration.ofHours(12)).getEpochSecond())
                .contains("\"sub\":\"mailto:contact@yournextcut.com\"");

        Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(WebPushCrypto.decodePublicKey(WebPushCrypto.base64Url(IntegrationTest.VAPID_PUBLIC_KEY)));
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(verifier.verify(Base64.getUrlDecoder().decode(parts[2]))).isTrue();
    }

    @Test
    void 같은_출처는_6시간_동안_같은_토큰_그_뒤_새로_만든다_출처가_다르면_따로() {
        VapidSigner signer = new VapidSigner(KEYS);
        URI fcm = URI.create("https://fcm.googleapis.com/fcm/send/a");

        String first = signer.authorization(fcm, NOW);
        assertThat(signer.authorization(URI.create("https://fcm.googleapis.com/fcm/send/b"), NOW.plusSeconds(3600)))
                .isEqualTo(first);
        assertThat(signer.authorization(fcm, NOW.plus(Duration.ofHours(6)))).isNotEqualTo(first);
        assertThat(signer.authorization(URI.create("https://web.push.apple.com/x"), NOW)).isNotEqualTo(first);
    }

    @Test
    void 키_형식이_틀리면_서버가_뜨지_않게() {
        assertThatThrownBy(() -> new VapidSigner(new PushProperties("abc", "def", "mailto:x@y.z")))
                .isInstanceOf(IllegalStateException.class);
    }
}
