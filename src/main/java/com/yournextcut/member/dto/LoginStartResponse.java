package com.yournextcut.member.dto;

/** 로그인 시작 (api.md 3.12): 프론트가 이 주소로 이동하면 카카오·구글 로그인 화면으로 넘어감 */
public record LoginStartResponse(String authorizationUrl) {
}
