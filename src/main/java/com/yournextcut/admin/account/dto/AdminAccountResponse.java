package com.yournextcut.admin.account.dto;

import com.yournextcut.admin.AdminPermission;
import com.yournextcut.admin.account.AdminAccount;
import java.time.LocalDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record AdminAccountResponse(
        Long id,
        String username,
        boolean enabled,
        List<AdminPermission> permissions,
        boolean passwordChangeRequired,
        boolean twoFactorEnabled,
        @Nullable LocalDateTime lastLoginAt,
        LocalDateTime createdAt) {

    public static AdminAccountResponse from(AdminAccount account, boolean twoFactorEnabled) {
        return new AdminAccountResponse(account.getId(), account.getUsername(), account.isEnabled(),
                List.copyOf(account.permissionSet()), // EnumSet이라 선언 순서
                account.isPasswordChangeRequired(), twoFactorEnabled, account.getLastLoginAt(), account.getCreatedAt());
    }
}
