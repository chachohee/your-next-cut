package com.yournextcut.visitor;

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * User-Agent로 로봇인지 판단 (V15 visitor.is_bot, kpi.md).
 * 이름을 밝히는 로봇(검색·SEO·미리보기·자동화 도구)만 잡음. 사람 브라우저처럼 꾸민 수집 프로그램은 못 잡음.
 * 2026-12-25 운영 로그에서 본 것: Googlebot, GoogleOther, Baiduspider-render, AhrefsBot
 */
final class BotUserAgent {

    private static final Pattern BOT = Pattern.compile(String.join("|",
            "(?<!cu)bot",          // Googlebot, bingbot, AhrefsBot, SemrushBot … (휴대폰 CUBOT은 제외)
            "crawl", "spider", "slurp",
            "googleother", "google-inspectiontool", "yeti", "daumoa",   // 구글 기타, 네이버, 다음
            "facebookexternalhit", "preview",                           // 링크 미리보기
            "headless", "lighthouse", "phantomjs",                      // 자동화 브라우저
            "curl/", "wget/", "python", "java/", "okhttp", "go-http-client", "axios", "node-fetch", "scrapy"),
            Pattern.CASE_INSENSITIVE);

    private BotUserAgent() {
    }

    /** 비어 있으면 로봇으로 봄: 브라우저는 항상 보냄 */
    static boolean isBot(@Nullable String userAgent) {
        return userAgent == null || userAgent.isBlank() || BOT.matcher(userAgent).find();
    }
}
