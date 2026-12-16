package com.yournextcut.attendance.dto;

/**
 * 출석 상태 (api.md 3.20). streak: 이어지는 연속 출석 일수(오늘 아직 안 했으면 어제까지, 끊겼으면 0),
 * cycleDay: 28일 주기에서 며칠째(streak 0이면 0), rewardToday: 오늘 받은 포인트(출석 직후 화면용, 없으면 0),
 * daysToNextReward·nextReward: 다음 보상까지 남은 출석 수와 그 양
 */
public record AttendanceResponse(boolean attendedToday, int streak, int cycleDay, int rewardToday,
                                 int daysToNextReward, int nextReward) {
}
