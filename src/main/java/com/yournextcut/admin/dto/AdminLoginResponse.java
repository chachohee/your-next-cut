package com.yournextcut.admin.dto;

/** 비밀번호는 맞고 2단계 인증이 남았을 때만 200으로 내려감. 바로 로그인되면 204 */
public record AdminLoginResponse(boolean twoFactorRequired) {
}
