package com.yournextcut.push;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** 푸시 서비스로 실제 HTTP 요청을 보내는 부분. 테스트에서는 가짜로 바꿔 보낸 내용을 확인함 */
public interface PushGateway {

    /** @return HTTP 상태 코드 (연결 실패는 0) */
    CompletableFuture<Integer> send(URI endpoint, String authorization, Duration ttl, byte[] body);
}
