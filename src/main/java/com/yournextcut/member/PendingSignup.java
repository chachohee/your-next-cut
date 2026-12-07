package com.yournextcut.member;

import java.io.Serializable;

/** 처음 로그인한 사람: 가입 동의를 받을 때까지 세션에 둠. 동의 전에는 member 행을 만들지 않음 */
public record PendingSignup(SocialProvider provider, String providerUserId) implements Serializable {
}
