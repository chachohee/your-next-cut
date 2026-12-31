package com.yournextcut.admin.twofactor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yournextcut.admin.AdminProperties;
import com.yournextcut.support.AdminTestAccount;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TotpTest {

    /** RFC 6238 부록 B의 비밀값 */
    static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    /** 부록 B는 8자리라 뒤 6자리와 비교 */
    @ParameterizedTest
    @CsvSource({"59,287082", "1111111109,081804", "1111111111,050471", "1234567890,005924",
            "2000000000,279037", "20000000000,353130"})
    void RFC_6238_예시와_같은_숫자(long seconds, String code) {
        assertThat(Totp.code(SECRET, Totp.step(Instant.ofEpochSecond(seconds)))).isEqualTo(code);
    }

    @Test
    void 앞뒤_30초까지만_받는다() {
        Instant now = Instant.ofEpochSecond(1_234_567_890);
        long step = Totp.step(now);
        for (long offset = -1; offset <= 1; offset++) {
            assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step + offset), now)).hasValue(step + offset);
        }
        assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step - 2), now)).isEmpty();
        assertThat(Totp.matchingStep(SECRET, Totp.code(SECRET, step + 2), now)).isEmpty();
    }

    @Test
    void base32는_인증_앱이_읽는_표기() {
        assertThat(Totp.base32(SECRET)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(Totp.base32("foobar".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXW6YTBOI"); // RFC 4648 예시
    }

    @Test
    void 암호화한_비밀값은_같은_아이디로만_풀린다() {
        TwoFactorSecretCipher cipher = cipher(AdminTestAccount.TWO_FACTOR_KEY);
        byte[] stored = cipher.encrypt("kim", SECRET);

        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("1234567890");
        assertThat(cipher.decrypt("kim", stored)).isEqualTo(SECRET);
        assertThatThrownBy(() -> cipher.decrypt("lee", stored)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 키_형식이_틀리면_서버가_뜨지_않고_값은_로그에_남기지_않는다() {
        assertThatThrownBy(() -> cipher("too-short-key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("too-short-key");
        assertThat(cipher("").isConfigured()).isFalse();
    }

    private static TwoFactorSecretCipher cipher(String key) {
        return new TwoFactorSecretCipher(new AdminProperties("admin", "hash", key));
    }
}
