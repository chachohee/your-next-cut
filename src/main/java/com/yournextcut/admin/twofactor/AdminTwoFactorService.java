package com.yournextcut.admin.twofactor;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 2단계 인증 (api.md 4.0-7, security.md 9번): 비밀번호가 새어도 휴대폰이 없으면 못 들어오게 */
@Service
public class AdminTwoFactorService {

    static final int RECOVERY_CODE_COUNT = 10;
    /** 80비트 랜덤이라 느린 해시(BCrypt) 없이 SHA-256으로도 추측할 수 없음 */
    private static final int RECOVERY_CODE_BYTES = 10;
    /** 인증 앱에 보이는 이름. 한글은 주소에서 9배로 길어져 QR이 촘촘해지므로 영문 */
    private static final String ISSUER = "yournextcut admin";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AdminTwoFactorRepository repository;
    private final TwoFactorSecretCipher cipher;
    private final Clock clock;

    @Autowired
    AdminTwoFactorService(AdminTwoFactorRepository repository, TwoFactorSecretCipher cipher) {
        this(repository, cipher, Clock.systemUTC());
    }

    AdminTwoFactorService(AdminTwoFactorRepository repository, TwoFactorSecretCipher cipher, Clock clock) {
        this.repository = repository;
        this.cipher = cipher;
        this.clock = clock;
    }

    public boolean isEnabled(String username) {
        return repository.exists(username);
    }

    public Set<String> enabledUsernames() {
        return repository.findUsernames();
    }

    /** 새 비밀값. 아직 저장하지 않음: 앱에 제대로 등록됐는지 숫자로 확인한 뒤 {@link #enable}에서 저장 */
    public byte[] newSecret(String username) {
        if (!cipher.isConfigured()) {
            throw new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_NOT_CONFIGURED);
        }
        if (repository.exists(username)) {
            throw new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_ALREADY_ON);
        }
        byte[] secret = new byte[Totp.SECRET_BYTES];
        RANDOM.nextBytes(secret);
        return secret;
    }

    /** QR 코드에 담는 주소 (인증 앱 공통 형식) */
    static String otpauthUri(String username, byte[] secret) {
        return "otpauth://totp/%s:%s?secret=%s&issuer=%s".formatted(
                encode(ISSUER), encode(username), Totp.base32(secret), encode(ISSUER));
    }

    /** @return 복구 코드. 이때 한 번만 보여주고 DB에는 해시만 */
    @Transactional
    public List<String> enable(String username, byte[] secret, String oneTimeCode) {
        OptionalLong step = Totp.matchingStep(secret, digits(oneTimeCode), clock.instant());
        if (step.isEmpty()) {
            throw new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_CODE_INVALID);
        }
        try {
            repository.insert(username, cipher.encrypt(username, secret), step.getAsLong(), LocalDateTime.now(clock));
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_ALREADY_ON);
        }
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            byte[] bytes = new byte[RECOVERY_CODE_BYTES];
            RANDOM.nextBytes(bytes);
            codes.add(String.join("-", Totp.base32(bytes).split("(?<=\\G.{4})")));
        }
        repository.insertRecoveryCodes(username, codes.stream().map(AdminTwoFactorService::recoveryHash).toList());
        return codes;
    }

    /** 6자리면 앱의 숫자, 아니면 복구 코드. 맞으면 그 자리에서 써 버림 (둘 다 한 번만) */
    @Transactional
    public void verify(String username, String oneTimeCode) {
        byte[] stored = repository.findSecret(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_CODE_INVALID));
        String digits = digits(oneTimeCode);
        boolean ok;
        if (digits.matches("[0-9]{" + Totp.DIGITS + "}")) {
            OptionalLong step = Totp.matchingStep(cipher.decrypt(username, stored), digits, clock.instant());
            ok = step.isPresent() && repository.useStep(username, step.getAsLong());
        } else {
            ok = repository.useRecoveryCode(username, recoveryHash(oneTimeCode), LocalDateTime.now(clock));
        }
        if (!ok) {
            throw new BusinessException(ErrorCode.ADMIN_TWO_FACTOR_CODE_INVALID);
        }
    }

    @Transactional
    public void disable(String username) {
        repository.delete(username);
    }

    /** 앱이 "123 456"처럼 띄어 보여 줘서 붙여 넣으면 빈칸이 섞임 */
    private static String digits(String code) {
        return code.replaceAll("\\s", "");
    }

    private static String recoveryHash(String code) {
        String normalized = code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
