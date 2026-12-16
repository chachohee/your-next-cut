package com.yournextcut.point.dto;

import com.yournextcut.point.PointReason;
import java.time.LocalDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 내 포인트 (api.md 3.19). balance: 잔액, expiring: 소멸 예정(소멸 시각이 가까운 순, compliance.md 잔액 화면에 표시),
 * history: 최근 내역 (최신순)
 */
public record PointSummaryResponse(int balance, List<Expiring> expiring, List<Entry> history) {

    public record Expiring(LocalDateTime expiresAt, int amount) {
    }

    /** amount: 적립 +, 사용·소멸 - */
    public record Entry(long id, PointReason reason, int amount, int balanceAfter, @Nullable LocalDateTime expiresAt,
                       LocalDateTime createdAt) {
    }
}
