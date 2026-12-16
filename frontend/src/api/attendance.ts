import { api } from './client'

/** 출석 상태 (api.md 3.20) */
export type Attendance = {
  attendedToday: boolean
  /** 이어지는 연속 출석 일수 (오늘 아직이면 어제까지, 끊겼으면 0) */
  streak: number
  /** 28일 주기에서 며칠째 (0~28) */
  cycleDay: number
  /** 오늘 받은 포인트 (보상 날이 아니면 0) */
  rewardToday: number
  /** 다음 보상까지 더 출석해야 하는 날 수 (1~7) */
  daysToNextReward: number
  nextReward: number
}

export const fetchAttendance = () => api<Attendance>('/me/attendance', { visitor: true })

export const attend = () => api<Attendance>('/me/attendance', { method: 'POST', visitor: true })
