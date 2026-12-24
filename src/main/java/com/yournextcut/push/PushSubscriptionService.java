package com.yournextcut.push;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.push.dto.PushSettingsResponse;
import com.yournextcut.push.dto.PushSubscriptionRequest;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 이 기기의 알림 설정 (api.md 3.21, web-push.md 3장). 기기 = 구독 주소(endpoint) 하나 */
@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    private final JdbcTemplate jdbc;

    /**
     * 저장하거나 바꿈. 같은 주소가 다른 방문자에게 있으면 지금 방문자로 옮김(로그아웃 뒤 다시 켠 기기).
     * 셋 다 끄면 지움. 광고성 동의 시각은 처음 켤 때 정하고, 같은 방문자가 계속 켜 두면 그대로 둠
     */
    @Transactional
    public void save(UUID visitorId, PushSubscriptionRequest request, LocalDateTime now) {
        validate(request);
        boolean marketing = request.newStory() || request.attendance();
        if (marketing && !request.agreeMarketing()) {
            throw new BusinessException(ErrorCode.PUSH_MARKETING_CONSENT_REQUIRED);
        }
        String hash = hash(request.endpoint());
        if (!request.notice() && !marketing) {
            jdbc.update("DELETE FROM push_subscription WHERE endpoint_hash = ? AND visitor_id = ?", hash,
                    visitorId.toString());
            return;
        }
        Timestamp at = Timestamp.valueOf(now);
        // marketing_agreed_at을 visitor_id보다 먼저 계산: MySQL은 왼쪽부터 바꾼 값으로 다음 식을 계산함
        jdbc.update("""
                INSERT INTO push_subscription (visitor_id, endpoint, endpoint_hash, p256dh, auth, notice_enabled,
                    new_story_enabled, attendance_enabled, marketing_agreed_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) AS incoming
                ON DUPLICATE KEY UPDATE
                    marketing_agreed_at = CASE WHEN ? THEN
                        IF(push_subscription.visitor_id = incoming.visitor_id
                            AND push_subscription.marketing_agreed_at IS NOT NULL,
                            push_subscription.marketing_agreed_at, ?)
                        ELSE NULL END,
                    visitor_id = incoming.visitor_id,
                    p256dh = incoming.p256dh, auth = incoming.auth,
                    notice_enabled = incoming.notice_enabled, new_story_enabled = incoming.new_story_enabled,
                    attendance_enabled = incoming.attendance_enabled, updated_at = incoming.updated_at
                """, visitorId.toString(), request.endpoint(), hash, request.p256dh(), request.auth(),
                request.notice(), request.newStory(), request.attendance(), marketing ? at : null, at, at,
                marketing, at);
    }

    /** 이 방문자의 구독이 아니면 404 (남의 기기 설정을 알려주지 않음) */
    @Transactional(readOnly = true)
    public PushSettingsResponse find(UUID visitorId, String endpoint) {
        List<PushSettingsResponse> rows = jdbc.query("""
                SELECT notice_enabled, new_story_enabled, attendance_enabled, marketing_agreed_at
                FROM push_subscription WHERE endpoint_hash = ? AND visitor_id = ?
                """, (rs, i) -> {
            Timestamp agreed = rs.getTimestamp("marketing_agreed_at");
            return new PushSettingsResponse(rs.getBoolean("notice_enabled"), rs.getBoolean("new_story_enabled"),
                    rs.getBoolean("attendance_enabled"), agreed == null ? null : agreed.toLocalDateTime());
        }, hash(endpoint), visitorId.toString());
        return rows.stream().findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.PUSH_SUBSCRIPTION_NOT_FOUND));
    }

    /** 주소는 알려진 푸시 서비스만, 브라우저 키는 형식·곡선까지 확인 (보낼 때 실패하지 않게 미리) */
    private static void validate(PushSubscriptionRequest request) {
        if (!PushEndpointPolicy.allows(request.endpoint())) {
            throw new BusinessException(ErrorCode.PUSH_ENDPOINT_INVALID);
        }
        try {
            WebPushCrypto.decodePublicKey(WebPushCrypto.base64Url(request.p256dh()));
            if (WebPushCrypto.base64Url(request.auth()).length != 16) {
                throw new BusinessException(ErrorCode.PUSH_ENDPOINT_INVALID);
            }
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.PUSH_ENDPOINT_INVALID);
        }
    }

    static String hash(String endpoint) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(endpoint.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
