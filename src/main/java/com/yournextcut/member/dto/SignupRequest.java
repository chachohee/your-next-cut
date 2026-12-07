package com.yournextcut.member.dto;

import jakarta.validation.constraints.AssertTrue;

/** 가입 동의 (api.md 3.14). 셋 다 필수라 하나라도 false면 400 INVALID_REQUEST */
public record SignupRequest(
        @AssertTrue boolean agreeTerms,
        @AssertTrue boolean agreePrivacy,
        @AssertTrue boolean over14) {
}
