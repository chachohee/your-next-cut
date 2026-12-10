package com.yournextcut.member.dto;

import com.yournextcut.member.SocialProvider;

/** 가입 동의 화면에 보여 줄 로그인 수단 (api.md 3.14) */
public record PendingSignupResponse(SocialProvider provider) {
}
