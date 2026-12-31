import { api } from './client'

/** 포인트 사유 (서버 PointReason). 적립은 +, 사용·소멸은 - */
export type PointReason = 'ATTENDANCE' | 'COUPON' | 'CHARGE_BONUS' | 'EPISODE_PURCHASE' | 'EXPIRED'

export const POINT_REASON_LABEL: Record<PointReason, string> = {
  ATTENDANCE: '출석',
  COUPON: '쿠폰',
  CHARGE_BONUS: '충전 보너스',
  EPISODE_PURCHASE: '회차 구매',
  EXPIRED: '기간 만료',
}

export type PointSummary = {
  balance: number
  /** 소멸 예정 (가까운 순) */
  expiring: { expiresAt: string; amount: number }[]
  /** 최근 내역 50줄 (최신순) */
  history: {
    id: number
    reason: PointReason
    amount: number
    balanceAfter: number
    expiresAt?: string | null
    createdAt: string
  }[]
}

/** 3.22 포인트로 유료 회차 열기. 가격은 서버가 정함 */
export const purchaseEpisode = (episodeId: number) =>
  api<{ episodeId: number; price: number; balance: number }>(`/episodes/${episodeId}/purchase`, {
    method: 'POST',
    visitor: true,
  })

/** 3.19 내 포인트. 회원만 (아니면 401 MEMBER_LOGIN_REQUIRED) */
export const fetchPoints = () => api<PointSummary>('/me/points', { visitor: true })
