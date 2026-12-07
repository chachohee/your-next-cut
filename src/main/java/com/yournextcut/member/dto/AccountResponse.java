package com.yournextcut.member.dto;

import com.yournextcut.member.SocialProvider;
import org.jspecify.annotations.Nullable;

/** 이 방문자가 회원의 대표 방문자인지 (api.md 3.15). 아니면 linked=false, provider=null */
public record AccountResponse(boolean linked, @Nullable SocialProvider provider) {
}
