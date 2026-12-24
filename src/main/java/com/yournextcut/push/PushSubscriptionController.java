package com.yournextcut.push;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.push.dto.PushEndpointRequest;
import com.yournextcut.push.dto.PushPublicKeyResponse;
import com.yournextcut.push.dto.PushSettingsResponse;
import com.yournextcut.push.dto.PushSubscriptionRequest;
import com.yournextcut.visitor.CurrentVisitor;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 웹 푸시 알림 받기 (api.md 3.21) */
@RestController
@RequiredArgsConstructor
public class PushSubscriptionController {

    private final PushSubscriptionService subscriptionService;
    private final PushSender pushSender;
    private final PushProperties properties;

    /** 키가 없으면 404 → 화면은 알림 항목을 숨김 */
    @GetMapping("/api/push/public-key")
    public PushPublicKeyResponse publicKey() {
        if (!pushSender.isEnabled()) {
            throw new BusinessException(ErrorCode.PUSH_NOT_CONFIGURED);
        }
        return new PushPublicKeyResponse(properties.vapidPublicKey());
    }

    /** PUT: 같은 요청을 여러 번 보내도 결과가 같음. 셋 다 끄면 구독을 지움 */
    @PutMapping("/api/me/push-subscription")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Valid @RequestBody PushSubscriptionRequest request, @CurrentVisitor UUID visitorId) {
        subscriptionService.save(visitorId, request, LocalDateTime.now());
    }

    /** 조회지만 POST: 구독 주소를 쿼리 문자열(서버 접속 기록에 남음)에 넣지 않으려고 */
    @PostMapping("/api/me/push-subscription/lookup")
    public PushSettingsResponse find(@Valid @RequestBody PushEndpointRequest request, @CurrentVisitor UUID visitorId) {
        return subscriptionService.find(visitorId, request.endpoint());
    }
}
