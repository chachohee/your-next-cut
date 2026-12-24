package com.yournextcut.push;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 구독마다 암호화 + VAPID 서명을 붙여 보냄 (web-push.md 5장). DB 트랜잭션 밖에서 보냄: 외부 요청을 기다리는 동안 DB를 잡지 않게.
 * 404·410은 푸시 서비스가 "이 구독은 끝났다"고 알린 것 → 지움. 그 밖의 실패는 세기만 함(알림은 한 번만 보냄)
 */
@Slf4j
@Component
public class PushSender {

    /** 한 번에 보내는 수. 다 보내면 다음 묶음 */
    static final int BATCH = 50;

    private final Optional<VapidSigner> signer;
    private final PushGateway gateway;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    /** 키가 없으면 알림 기능 꺼짐. 키 형식이 틀리면 서버가 뜨지 않음(잘못된 키로 조용히 실패하지 않게) */
    PushSender(PushProperties properties, PushGateway gateway, JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.signer = properties.isConfigured() ? Optional.of(new VapidSigner(properties)) : Optional.empty();
        this.gateway = gateway;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public record Target(long id, String endpoint, String p256dh, String auth) {
    }

    public record Result(int targets, int sent, int gone, int failed) {
    }

    public boolean isEnabled() {
        return signer.isPresent();
    }

    public Result send(List<Target> targets, Function<Target, PushMessage> messageOf, Duration ttl, Instant now) {
        VapidSigner vapid = signer.orElseThrow(() -> new BusinessException(ErrorCode.PUSH_NOT_CONFIGURED));
        int sent = 0;
        int failed = 0;
        List<Long> gone = new ArrayList<>();
        for (int from = 0; from < targets.size(); from += BATCH) {
            List<Target> batch = targets.subList(from, Math.min(from + BATCH, targets.size()));
            List<CompletableFuture<Integer>> requests = batch.stream()
                    .map(target -> sendOne(vapid, target, messageOf.apply(target), ttl, now))
                    .toList();
            for (int i = 0; i < batch.size(); i++) {
                int status = requests.get(i).join();
                if (status == 201 || status == 202 || status == 200) {
                    sent++;
                } else if (status == 404 || status == 410) {
                    gone.add(batch.get(i).id());
                } else {
                    failed++;
                    log.warn("알림 전송 실패: 구독 {} 상태 {}", batch.get(i).id(), status); // 주소는 남기지 않음
                }
            }
        }
        gone.forEach(id -> jdbc.update("DELETE FROM push_subscription WHERE id = ?", id));
        return new Result(targets.size(), sent, gone.size(), failed);
    }

    private CompletableFuture<Integer> sendOne(VapidSigner vapid, Target target, PushMessage message, Duration ttl,
                                               Instant now) {
        try {
            URI endpoint = URI.create(target.endpoint());
            byte[] body = WebPushCrypto.encrypt(payload(message), WebPushCrypto.base64Url(target.p256dh()),
                    WebPushCrypto.base64Url(target.auth()));
            return gateway.send(endpoint, vapid.authorization(endpoint, now), ttl, body);
        } catch (RuntimeException e) { // 저장된 키가 깨진 경우 등: 그 구독만 실패로
            log.warn("알림 준비 실패: 구독 {}", target.id(), e);
            return CompletableFuture.completedFuture(-1);
        }
    }

    /** 서비스 워커(sw.js)가 읽는 내용 */
    private byte[] payload(PushMessage message) {
        Map<String, String> json = new LinkedHashMap<>();
        json.put("title", message.title());
        json.put("body", message.body());
        json.put("url", message.url());
        json.put("tag", message.kind().name());
        return objectMapper.writeValueAsString(json).getBytes(StandardCharsets.UTF_8);
    }
}
