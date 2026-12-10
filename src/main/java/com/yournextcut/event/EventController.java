package com.yournextcut.event;

import com.yournextcut.event.dto.RecordEventRequest;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.visitor.CurrentVisitor;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    /**
     * 앱을 열 때마다 호출하는 방문 이벤트. 프론트가 보낼 수 있는 건 VISIT뿐이고,
     * 나머지는 서버가 기록해야 프론트가 빠뜨려도 지표가 틀어지지 않음
     */
    @PostMapping("/api/events")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void record(@CurrentVisitor UUID visitorId, @Valid @RequestBody RecordEventRequest request) {
        if (request.type() != EventType.VISIT) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "프론트에서는 VISIT 이벤트만 보낼 수 있습니다.");
        }
        Map<String, Object> payload = request.path() == null ? null : Map.of("path", request.path());
        eventService.record(visitorId, EventType.VISIT, request.utmSource(), payload);
    }
}
