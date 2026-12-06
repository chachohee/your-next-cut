package com.yournextcut.admin.account.dto;

import com.yournextcut.admin.AdminPermission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** 계정 API의 작은 요청·응답 본문 */
public final class AdminAccountRequests {

    private AdminAccountRequests() {
    }

    public record ChangeEnabledRequest(@NotNull Boolean enabled) {
    }

    public record ChangePermissionsRequest(@NotNull Set<@NotNull AdminPermission> permissions) {
    }

    public record TemporaryPasswordResponse(String temporaryPassword) {
    }

    /** 길이 규칙은 서비스에서 확인 (어느 규칙에 걸렸는지 문장으로 알려주려고) */
    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank String newPassword) {
    }
}
