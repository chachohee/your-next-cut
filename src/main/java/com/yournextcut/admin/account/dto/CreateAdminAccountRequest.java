package com.yournextcut.admin.account.dto;

import com.yournextcut.admin.AdminPermission;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.Set;

public record CreateAdminAccountRequest(
        @NotNull @Pattern(regexp = "[a-z0-9._-]{3,30}", message = "영문 소문자·숫자·.·_·-로 3~30자") String username,
        @NotNull Set<@NotNull AdminPermission> permissions) {
}
