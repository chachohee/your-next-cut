package com.yournextcut.admin.twofactor;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 인증 앱의 6자리 숫자 (TOTP, RFC 6238): 서버와 앱이 나눠 가진 비밀값과 지금 시각(30초 칸)으로 같은 숫자를 각자 계산함.
 * 숫자를 주고받지 않으므로 문자 발송이 필요 없음. HMAC 한 번이라 라이브러리 없이 JDK로 (RFC 예시 값으로 테스트)
 *
 * <p>SHA-1·30초·6자리는 인증 앱이 공통으로 지원하는 값. 다른 값은 무시하는 앱이 있음
 */
final class Totp {

    static final int SECRET_BYTES = 20;
    static final int DIGITS = 6;
    static final int STEP_SECONDS = 30;
    /** 앞뒤 한 칸(30초)까지 받음: 휴대폰 시계 차이, 넣는 동안 숫자가 바뀌는 경우 */
    private static final int WINDOW = 1;
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private Totp() {
    }

    static long step(Instant now) {
        return now.getEpochSecond() / STEP_SECONDS;
    }

    static String code(byte[] secret, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
            // 마지막 바이트의 아래 4비트가 가리키는 곳부터 4바이트 (RFC 4226 5.3). 맨 앞 비트는 부호라 버림
            int offset = hash[hash.length - 1] & 0x0f;
            int number = ByteBuffer.wrap(hash, offset, Integer.BYTES).getInt() & 0x7fffffff;
            return String.format("%06d", number % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // HmacSHA1은 모든 JDK에 있음
        }
    }

    /** 숫자가 맞는 칸. 앞뒤 한 칸에도 없으면 비어 있음 */
    static OptionalLong matchingStep(byte[] secret, String code, Instant now) {
        long current = step(now);
        for (long step = current - WINDOW; step <= current + WINDOW; step++) {
            if (MessageDigest.isEqual(code(secret, step).getBytes(StandardCharsets.US_ASCII),
                    code.getBytes(StandardCharsets.UTF_8))) {
                return OptionalLong.of(step);
            }
        }
        return OptionalLong.empty();
    }

    /** 인증 앱이 받는 글자 표기 (RFC 4648, 채움 문자 없이). 0·1·8·9가 없어 옮겨 적을 때 덜 헷갈림 */
    static String base32(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte b : bytes) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                sb.append(BASE32.charAt((buffer >> bits) & 31));
            }
            buffer &= (1 << bits) - 1;
        }
        if (bits > 0) {
            sb.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        }
        return sb.toString();
    }
}
