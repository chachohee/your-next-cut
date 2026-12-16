package com.yournextcut.point;

import com.yournextcut.point.dto.PointSummaryResponse;
import com.yournextcut.visitor.CurrentVisitor;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PointController {

    private final PointQueryService pointQueryService;

    /** 3.19 내 포인트: 잔액·소멸 예정·최근 내역. 회원이 아니면 401 MEMBER_LOGIN_REQUIRED */
    @GetMapping("/api/me/points")
    public PointSummaryResponse summary(@CurrentVisitor UUID visitorId) {
        return pointQueryService.summary(visitorId, LocalDateTime.now());
    }
}
