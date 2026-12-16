package com.yournextcut.point;

/** 포인트 원장 한 줄의 사유. 적립은 +, 사용·소멸은 - (service-plan.md 8장) */
public enum PointReason {
    /** 출석 체크 (F-17) */
    ATTENDANCE(Kind.EARN),
    /** 쿠폰 코드 (F-18) */
    COUPON(Kind.EARN),
    /** 머니 충전 보너스 (F-14) */
    CHARGE_BONUS(Kind.EARN),
    /** 회차 구매 (F-16) */
    EPISODE_PURCHASE(Kind.USE),
    /** 유효기간이 지나 소멸 */
    EXPIRED(Kind.EXPIRE);

    public enum Kind { EARN, USE, EXPIRE }

    private final Kind kind;

    PointReason(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
