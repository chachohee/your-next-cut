package com.yournextcut.admin.twofactor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 2단계 인증 API의 요청·응답. 비밀번호와 oneTimeCode는 수정 이력에서 가림 (AdminAuditFilter) */
public final class TwoFactorDtos {

    private TwoFactorDtos() {
    }

    public record SetupRequest(@NotBlank @Size(max = 72) String password) {
    }

    /** secret: QR을 못 찍을 때 앱에 직접 넣는 글자. otpauthUri: QR 코드에 담는 주소 */
    public record SetupResponse(String secret, String otpauthUri) {
    }

    /** 앱의 6자리 숫자. 로그인·끄기에서는 복구 코드도 됨 */
    public record OneTimeCodeRequest(@NotBlank @Size(max = 40) String oneTimeCode) {
    }

    public record RecoveryCodesResponse(List<String> recoveryCodes) {
    }

    public record DisableRequest(@NotBlank @Size(max = 72) String password,
                                 @NotBlank @Size(max = 40) String oneTimeCode) {
    }
}
