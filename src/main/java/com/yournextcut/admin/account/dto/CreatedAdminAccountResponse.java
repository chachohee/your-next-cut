package com.yournextcut.admin.account.dto;

/** 임시 비밀번호는 이 응답에만 있음 (다시 볼 수 없고, 잊으면 초기화) */
public record CreatedAdminAccountResponse(AdminAccountResponse account, String temporaryPassword) {
}
