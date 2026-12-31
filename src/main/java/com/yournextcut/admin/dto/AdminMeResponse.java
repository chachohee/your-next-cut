package com.yournextcut.admin.dto;

import com.yournextcut.admin.AdminPermission;
import java.util.List;

/** permissions: 루트는 전부. passwordChangeRequired면 비밀번호를 바꾸기 전에 다른 API가 403 */
public record AdminMeResponse(String username, boolean root, List<AdminPermission> permissions,
                              boolean passwordChangeRequired, boolean twoFactorEnabled) {
}
