package com.yournextcut.member;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.util.Locale;

/** 로그인 수단. 이름은 application.yml의 spring.security.oauth2.client.registration 키(kakao, google)와 맞춤 */
public enum SocialProvider {
    KAKAO,
    GOOGLE;

    public String registrationId() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** URL·OAuth2 등록 이름(kakao, google) → 값. 없는 이름이면 404 PROVIDER_NOT_FOUND */
    public static SocialProvider fromRegistrationId(String registrationId) {
        for (SocialProvider provider : values()) {
            if (provider.registrationId().equals(registrationId)) {
                return provider;
            }
        }
        throw new BusinessException(ErrorCode.PROVIDER_NOT_FOUND);
    }
}
