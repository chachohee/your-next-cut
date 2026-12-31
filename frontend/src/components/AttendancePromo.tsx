import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { fetchAccount } from '../api/auth'
import '../pages/account/AttendanceCelebration.css'
import './AttendancePromo.css'

const SEEN_KEY = 'ync.attendancePromo.seen'

function isSeen() {
  try {
    return localStorage.getItem(SEEN_KEY) === '1'
  } catch {
    return true // 저장소를 못 쓰면 올 때마다 뜨게 되므로 아예 띄우지 않음
  }
}

function markSeen() {
  try {
    localStorage.setItem(SEEN_KEY, '1')
  } catch {
    // 무시
  }
}

/**
 * 홈에 처음 들어온 비회원에게 한 번: 로그인하면 출석 포인트를 받을 수 있다는 안내 창 (F-17).
 * 회원은 이미 아는 내용이라 띄우지 않고, 나중에 로그아웃해도 뜨지 않게 본 것으로 적어 둠.
 * 보상은 로그인이 아니라 연속 7일째에 나오므로(AttendanceRule) 조건을 제목과 칸에 같이 보여 줌
 */
export function AttendancePromo() {
  const [open, setOpen] = useState(false)

  useEffect(() => {
    if (isSeen()) return
    let ignore = false
    fetchAccount()
      .then((account) => {
        if (ignore) return
        markSeen()
        setOpen(!account.linked)
      })
      .catch(() => undefined) // 회원인지 모르면 띄우지 않음. 다음에 홈에 올 때 다시 확인
    return () => {
      ignore = true
    }
  }, [])

  return open ? <PromoDialog onClose={() => setOpen(false)} /> : null
}

function PromoDialog({ onClose }: { onClose: () => void }) {
  const dialogRef = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog && !dialog.open) dialog.showModal()
  }, [])

  return (
    <dialog
      ref={dialogRef}
      className="reward-dialog"
      aria-labelledby="attendance-promo-title"
      onClose={onClose}
      // 카드 바깥(창 자체)을 누르면 닫힘
      onClick={(e) => e.target === e.currentTarget && dialogRef.current?.close()}
    >
      <div className="reward-dialog__card">
        <p className="reward-dialog__emoji" aria-hidden="true">
          🎁
        </p>
        <h2 id="attendance-promo-title" className="t-display-md">
          7일 연속 출석하면
          <br />
          <span className="attendance-promo__amount">100P</span>를 드려요
        </h2>
        <ol className="attendance-promo__week" aria-hidden="true">
          {[1, 2, 3, 4, 5, 6].map((day) => (
            <li key={day}>{day}</li>
          ))}
          <li className="is-reward">100P</li>
        </ol>
        <p className="t-caption muted">
          로그인하고 하루 한 번 출석하면 돼요. 28일까지 이어 가면 모두 520P! 모은 포인트로 3화부터 한 화에
          100P로 열 수 있어요.
        </p>
        <div className="attendance-promo__actions">
          {/* 로그인을 마치면 출석 버튼이 있는 내 계정으로 */}
          <Link to="/login?return=%2Fme" className="btn btn--primary btn--plain">
            로그인하고 출석하기
          </Link>
          <button type="button" className="btn btn--ghost btn--plain" onClick={() => dialogRef.current?.close()}>
            먼저 둘러볼게요
          </button>
        </div>
        <p className="t-caption muted">로그인하지 않아도 작품을 볼 수 있어요.</p>
      </div>
    </dialog>
  )
}
