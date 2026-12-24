package com.yournextcut.push;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;

/**
 * 서버가 요청을 보낼 주소는 알려진 푸시 서비스만 (web-push.md 4장, SSRF 막기).
 * 구독 주소는 브라우저가 보내는 값이라 조작될 수 있음: 아무 주소나 받으면 서버가 내부 주소(169.254.169.254 등)로 요청하게 됨
 */
final class PushEndpointPolicy {

    static final int MAX_LENGTH = 2048;

    /** 정확히 같은 호스트 */
    private static final List<String> HOSTS = List.of("fcm.googleapis.com", "updates.push.services.mozilla.com");
    /** 이 뒤로 끝나는 호스트 (애플 web.push.apple.com, 마이크로소프트 wns2-xx.notify.windows.com) */
    private static final List<String> HOST_SUFFIXES = List.of(".push.apple.com", ".notify.windows.com");

    private PushEndpointPolicy() {
    }

    static boolean allows(String endpoint) {
        if (endpoint == null || endpoint.length() > MAX_LENGTH) {
            return false;
        }
        try {
            URI uri = new URI(endpoint);
            String host = uri.getHost();
            if (!"https".equals(uri.getScheme()) || host == null || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                return false;
            }
            String lower = host.toLowerCase(Locale.ROOT);
            return HOSTS.contains(lower) || HOST_SUFFIXES.stream().anyMatch(lower::endsWith);
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
