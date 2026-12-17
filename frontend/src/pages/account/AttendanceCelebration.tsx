import { useEffect, useRef, useState } from 'react'
import { ConfettiBurst } from '../../components/ConfettiBurst'
import { PopNumber } from '../../components/PopNumber'
import './AttendanceCelebration.css'

/** 컨페티 색: 캔버스라 CSS 변수를 못 써서 고정. 서비스 강조색 계열 */
const CONFETTI_COLORS = ['#bd3722', '#e3b23c', '#17161a', '#b03f55', '#56626e']

/**
 * 보상 날(연속 7·14·21·28일째) 축하 창. 컨페티와 함께 받은 포인트가 튀어 오름.
 * 네이티브 <dialog>: 포커스가 '좋아요'로 가고, Esc·바깥 누르기·버튼으로 닫힘
 */
export function RewardDialog({
  streak,
  reward,
  nextReward,
  onClose,
}: {
  streak: number
  reward: number
  /** 28일째면 다음 주기 첫 보상(100P) */
  nextReward: number
  onClose: () => void
}) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const [card, setCard] = useState<HTMLDivElement | null>(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog && !dialog.open) dialog.showModal()
  }, [])

  return (
    <dialog
      ref={dialogRef}
      className="reward-dialog"
      aria-labelledby="reward-title"
      onClose={onClose}
      // 카드 바깥(창 자체)을 누르면 닫힘
      onClick={(e) => e.target === e.currentTarget && dialogRef.current?.close()}
    >
      <ConfettiBurst anchor={card} colors={CONFETTI_COLORS} />
      <div ref={setCard} className="reward-dialog__card">
        <p className="reward-dialog__emoji" aria-hidden="true">
          🎉
        </p>
        <h2 id="reward-title" className="t-display-md">
          {streak}일 연속 출석!
        </h2>
        <p className="reward-dialog__amount">
          +<PopNumber value={reward} animateOnMount />P
        </p>
        <p className="t-caption muted">포인트에 쌓였어요. 7일 더 출석하면 {nextReward}P를 또 받아요.</p>
        <form method="dialog">
          <button type="submit" className="btn btn--primary reward-dialog__ok" autoFocus>
            좋아요
          </button>
        </form>
      </div>
    </dialog>
  )
}

/** 보상 날이 아닌 날 출석하면 화면 아래에서 올라오는 알림. 4초 뒤 사라짐 */
export function NextRewardToast({ days, reward }: { days: number; reward: number }) {
  const [visible, setVisible] = useState(true)

  useEffect(() => {
    const timer = setTimeout(() => setVisible(false), 4000)
    return () => clearTimeout(timer)
  }, [])

  const text = days === 1 ? `내일 출석하면 ${reward}P가 쌓여요!` : `${days}일만 더 출석하면 ${reward}P가 쌓여요!`
  return (
    <p
      className={visible ? 'reward-toast t-body-strong' : 'reward-toast reward-toast--hide t-body-strong'}
      role="status"
    >
      {text} <span aria-hidden="true">😸</span>
    </p>
  )
}
