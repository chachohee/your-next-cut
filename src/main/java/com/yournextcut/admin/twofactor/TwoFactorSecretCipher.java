package com.yournextcut.admin.twofactor;

import com.yournextcut.admin.AdminProperties;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * 2단계 인증 비밀값 암호화 (AES-256-GCM). 비밀번호와 달리 숫자를 계산하려면 원래 값이 필요해서 해시로 둘 수 없음.
 * 키는 환경 변수(ADMIN_TWO_FACTOR_KEY): DB나 백업 파일만 새어 나가면 읽을 수 없음.
 * 아이디를 같이 묶어(AAD), 다른 관리자의 행에 옮겨 넣은 값은 풀리지 않음
 */
@Component
class TwoFactorSecretCipher {

    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final @Nullable SecretKeySpec key;

    TwoFactorSecretCipher(AdminProperties properties) {
        this.key = parse(properties.twoFactorKey());
    }

    private static @Nullable SecretKeySpec parse(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(value.strip());
        } catch (IllegalArgumentException e) {
            bytes = new byte[0];
        }
        if (bytes.length != KEY_BYTES) { // 값은 메시지에 넣지 않음 (로그에 남음)
            throw new IllegalStateException("ADMIN_TWO_FACTOR_KEY 형식이 올바르지 않습니다 (openssl rand -base64 32로 만든 값)");
        }
        return new SecretKeySpec(bytes, "AES");
    }

    boolean isConfigured() {
        return key != null;
    }

    /** 앞 12바이트는 IV(매번 새로), 나머지는 암호문 + 태그 */
    byte[] encrypt(String username, byte[] secret) {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, username, iv).doFinal(secret);
            byte[] result = Arrays.copyOf(iv, IV_BYTES + encrypted.length);
            System.arraycopy(encrypted, 0, result, IV_BYTES, encrypted.length);
            return result;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("2단계 인증 비밀값을 암호화하지 못했습니다", e);
        }
    }

    byte[] decrypt(String username, byte[] stored) {
        try {
            return cipher(Cipher.DECRYPT_MODE, username, Arrays.copyOf(stored, IV_BYTES))
                    .doFinal(stored, IV_BYTES, stored.length - IV_BYTES);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("2단계 인증 비밀값을 풀지 못했습니다 (ADMIN_TWO_FACTOR_KEY가 바뀌었는지 확인)", e);
        }
    }

    private Cipher cipher(int mode, String username, byte[] iv) throws GeneralSecurityException {
        if (key == null) {
            throw new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_NOT_CONFIGURED);
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(username.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }
}
