package com.yournextcut.support;

/** 테스트용 관리자 계정. 해시는 htpasswd -bnBC 10 "" test-password 로 만듦 */
public final class AdminTestAccount {

    public static final String USERNAME = "admin";
    public static final String PASSWORD = "test-password";
    public static final String PASSWORD_HASH = "$2y$10$KnN13FP0cmc8BRG7RrJMu.0BOXMlHm/PrEyTfmyj/Ma.lamUiOF0m";

    private AdminTestAccount() {
    }
}
