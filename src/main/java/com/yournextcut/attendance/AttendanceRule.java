package com.yournextcut.attendance;

/**
 * 출석 보상 규칙 (F-17, 2026-12-16 결정). 28일 주기로 연속 7일마다 보상, 주가 지날수록 20P씩 늘어남:
 * 연속 7·14·21·28일째 → 100·120·140·160P. 28일을 채우면 다음 날이 새 주기의 1일째(다음 보상 다시 100P).
 * 하루라도 빠지면 연속 1일부터. 날짜 경계는 한국 시간 0시
 */
public final class AttendanceRule {

    public static final int WEEK = 7;
    public static final int CYCLE_DAYS = 28;
    public static final int FIRST_REWARD = 100;
    public static final int STEP = 20;

    private AttendanceRule() {
    }

    /** 주기 안에서 며칠째인지 (1~28). 연속이 없으면(0) 0 */
    public static int cycleDay(int streak) {
        return streak == 0 ? 0 : (streak - 1) % CYCLE_DAYS + 1;
    }

    /** 이 연속 일수에 받는 포인트. 보상 날이 아니면 0 */
    public static int reward(int streak) {
        int day = cycleDay(streak);
        return day % WEEK == 0 ? FIRST_REWARD + STEP * (day / WEEK - 1) : 0;
    }

    /**
     * 연속 streak일까지 출석한 상태에서 다음 보상까지 더 출석해야 하는 날 수 (1~7).
     * 보상 날 당일이면 다음 주 보상까지 7. 연속이 없으면 7
     */
    public static int daysToNextReward(int streak) {
        return WEEK - cycleDay(streak) % WEEK;
    }
}
