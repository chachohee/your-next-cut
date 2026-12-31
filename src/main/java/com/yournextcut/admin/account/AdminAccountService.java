package com.yournextcut.admin.account;

import com.yournextcut.admin.AdminAuthenticationProvider;
import com.yournextcut.admin.AdminPermission;
import com.yournextcut.admin.AdminPrincipal;
import com.yournextcut.admin.account.dto.AdminAccountResponse;
import com.yournextcut.admin.account.dto.CreatedAdminAccountResponse;
import com.yournextcut.admin.twofactor.AdminTwoFactorService;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 계정 (api.md 4.0-3). 만들기·권한·비활성화·초기화는 루트만 (SecurityConfig가 막음) */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminAccountService {

    static final int MIN_PASSWORD_LENGTH = 12;
    static final int MAX_PASSWORD_BYTES = 72; // BCrypt는 72바이트까지만 비교
    static final int TEMPORARY_PASSWORD_LENGTH = 16;
    /**
     * 임시 비밀번호에 쓸 글자 목록. 헷갈리는 글자(0·O, 1·l·I) 뺌: 루트가 말로 불러 주거나 옮겨 적을 수 있게.
     * 비밀값이 아니라 gitleaks 예외 표시 (이름에 PASSWORD가 들어간 긴 문자열이라 API 키로 오인함)
     */
    private static final String TEMPORARY_PASSWORD_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"; // gitleaks:allow
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AdminAccountRepository accountRepository;
    private final AdminAuthenticationProvider authenticationProvider;
    private final PasswordEncoder passwordEncoder;
    private final AdminTwoFactorService twoFactorService;

    @Transactional(readOnly = true)
    public List<AdminAccountResponse> findAll() {
        Set<String> twoFactor = twoFactorService.enabledUsernames();
        return accountRepository.findAllWithPermissions().stream()
                .map(account -> AdminAccountResponse.from(account, twoFactor.contains(account.getUsername()))).toList();
    }

    /** 임시 비밀번호는 응답에 한 번만. DB에는 해시만 */
    public CreatedAdminAccountResponse create(String username, Set<AdminPermission> permissions) {
        if (authenticationProvider.isRootUsername(username) || accountRepository.findByUsername(username).isPresent()) {
            throw new BusinessException(ErrorCode.ADMIN_USERNAME_DUPLICATE);
        }
        String temporaryPassword = temporaryPassword();
        AdminAccount account = new AdminAccount(username, passwordEncoder.encode(temporaryPassword), permissions);
        try {
            accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException e) { // 같은 아이디를 동시에 만듦: DB 유니크 제약이 막음
            throw new BusinessException(ErrorCode.ADMIN_USERNAME_DUPLICATE);
        }
        return new CreatedAdminAccountResponse(AdminAccountResponse.from(account, false), temporaryPassword);
    }

    public void changeEnabled(long id, boolean enabled) {
        find(id).changeEnabled(enabled);
    }

    /** 통째로 바꿈 (화면의 체크박스 상태 그대로). 다음 요청부터 적용 */
    public void changePermissions(long id, Set<AdminPermission> permissions) {
        find(id).changePermissions(permissions);
    }

    /** 새 임시 비밀번호. 그 관리자의 세션은 모두 끊김 */
    public String resetPassword(long id) {
        String temporaryPassword = temporaryPassword();
        find(id).resetPassword(passwordEncoder.encode(temporaryPassword));
        return temporaryPassword;
    }

    /** 휴대폰과 복구 코드를 모두 잃어버린 관리자. 비밀번호만으로 들어와 다시 켤 수 있음 */
    public void resetTwoFactor(long id) {
        twoFactorService.disable(find(id).getUsername());
    }

    /** 본인 비밀번호 변경. 바뀐 세션 버전을 돌려줌 (지금 세션을 새 버전으로 다시 저장하도록) */
    public int changeMyPassword(AdminPrincipal principal, String currentPassword, String newPassword) {
        if (principal.root()) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "루트 비밀번호는 환경 변수를 바꿔 다시 배포합니다.");
        }
        AdminAccount account = find(principal.adminId());
        if (!passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
            throw new BusinessException(ErrorCode.ADMIN_PASSWORD_INVALID, "현재 비밀번호가 올바르지 않습니다.");
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new BusinessException(ErrorCode.ADMIN_PASSWORD_INVALID, "새 비밀번호는 12자 이상이어야 합니다.");
        }
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BusinessException(ErrorCode.ADMIN_PASSWORD_INVALID, "새 비밀번호가 너무 깁니다. (72바이트까지)");
        }
        if (newPassword.equals(currentPassword)) {
            throw new BusinessException(ErrorCode.ADMIN_PASSWORD_INVALID, "새 비밀번호가 지금 비밀번호와 같습니다.");
        }
        account.changePassword(passwordEncoder.encode(newPassword));
        return account.getSessionVersion();
    }

    public void recordLogin(long id) {
        find(id).recordLogin(LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public AdminAccount findWithPermissions(long id) {
        return accountRepository.findWithPermissions(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ADMIN_ACCOUNT_NOT_FOUND));
    }

    private AdminAccount find(long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ADMIN_ACCOUNT_NOT_FOUND));
    }

    private static String temporaryPassword() {
        StringBuilder sb = new StringBuilder(TEMPORARY_PASSWORD_LENGTH);
        for (int i = 0; i < TEMPORARY_PASSWORD_LENGTH; i++) {
            sb.append(TEMPORARY_PASSWORD_ALPHABET.charAt(RANDOM.nextInt(TEMPORARY_PASSWORD_ALPHABET.length())));
        }
        return sb.toString();
    }
}
