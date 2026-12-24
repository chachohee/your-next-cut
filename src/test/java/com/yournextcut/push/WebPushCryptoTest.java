package com.yournextcut.push;

import static com.yournextcut.push.WebPushCrypto.base64Url;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

/** RFC 8291 부록 A의 키·salt를 넣으면 RFC에 적힌 본문과 똑같이 나와야 함 */
class WebPushCryptoTest {

    // RFC 8291 Appendix A (RFC 문서에 공개된 예시 값, 비밀 아님)
    static final String PLAINTEXT = "When I grow up, I want to be a watermelon";
    static final String AS_PRIVATE = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    static final String AS_PUBLIC = "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    static final String UA_PRIVATE = "q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94";
    static final String UA_PUBLIC = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg"; // gitleaks:allow (RFC에 공개된 예시 값)
    static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
    static final String HEADER = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    static final String CIPHERTEXT = "8pfeW0KbunFT06SuDKoJH9Ql87S1QUrdirN6GcG7sFz1y1sqLgVi1VhjVkHsUoEsbI_0LpXMuGvnzQ";

    @Test
    void RFC_8291_부록_A와_같은_본문을_만든다() throws Exception {
        KeyPair as = new KeyPair(WebPushCrypto.decodePublicKey(base64Url(AS_PUBLIC)),
                WebPushCrypto.decodePrivateKey(base64Url(AS_PRIVATE)));

        byte[] body = WebPushCrypto.encrypt(PLAINTEXT.getBytes(StandardCharsets.UTF_8), base64Url(UA_PUBLIC),
                base64Url(AUTH), as, base64Url(SALT));

        assertThat(base64Url(body)).isEqualTo(
                base64Url(concat(base64Url(HEADER), base64Url(CIPHERTEXT))));
        assertThat(body).hasSize(86 + 58); // 헤더 86 + (평문 41 + 끝 표시 1 + GCM 태그 16)
    }

    @Test
    void 브라우저_쪽에서_풀면_원래_내용이_나온다_임시_키는_매번_새로() throws Exception {
        KeyPair browser = WebPushCrypto.generateKeyPair();
        byte[] uaPublic = WebPushCrypto.encodePoint((ECPublicKey) browser.getPublic());
        byte[] auth = new byte[16];
        Arrays.fill(auth, (byte) 7);
        byte[] message = "{\"title\":\"새 작품\"}".getBytes(StandardCharsets.UTF_8);

        byte[] first = WebPushCrypto.encrypt(message, uaPublic, auth);
        byte[] second = WebPushCrypto.encrypt(message, uaPublic, auth);

        assertThat(first).isNotEqualTo(second);
        assertThat(decrypt(first, browser, uaPublic, auth)).isEqualTo(message);
    }

    @Test
    void 곡선_위의_점이_아닌_공개_키는_거절() {
        byte[] bad = base64Url(UA_PUBLIC);
        bad[64] ^= 1;
        assertThatThrownBy(() -> WebPushCrypto.encrypt(new byte[] {1}, bad, base64Url(AUTH)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 레코드_하나를_넘는_내용은_거절() {
        assertThatThrownBy(() -> WebPushCrypto.encrypt(new byte[4096], base64Url(UA_PUBLIC), base64Url(AUTH)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** 브라우저가 하는 일 (RFC 8291 반대 방향): 헤더의 서버 공개 키로 같은 CEK·NONCE를 구해 풂 */
    static byte[] decrypt(byte[] body, KeyPair browser, byte[] uaPublic, byte[] auth) throws Exception {
        ByteBuffer buffer = ByteBuffer.wrap(body);
        byte[] salt = new byte[16];
        buffer.get(salt);
        buffer.getInt();
        byte[] asPublic = new byte[buffer.get()];
        buffer.get(asPublic);
        byte[] ciphertext = new byte[buffer.remaining()];
        buffer.get(ciphertext);

        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(browser.getPrivate());
        agreement.doPhase(WebPushCrypto.decodePublicKey(asPublic), true);
        byte[] ikm = hmac(hmac(auth, agreement.generateSecret()),
                concat("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), uaPublic, asPublic, new byte[] {1}));
        byte[] prk = hmac(salt, ikm);
        byte[] cek = Arrays.copyOf(hmac(prk, concat("Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), new byte[] {1})), 16);
        byte[] nonce = Arrays.copyOf(hmac(prk, concat("Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), new byte[] {1})), 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] padded = cipher.doFinal(ciphertext);
        assertThat(padded[padded.length - 1]).isEqualTo((byte) 2);
        return Arrays.copyOf(padded, padded.length - 1);
    }

    private static byte[] hmac(byte[] key, byte[] data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] concat(byte[]... parts) {
        int length = Arrays.stream(parts).mapToInt(p -> p.length).sum();
        ByteBuffer buffer = ByteBuffer.allocate(length);
        Arrays.stream(parts).forEach(buffer::put);
        return buffer.array();
    }
}
