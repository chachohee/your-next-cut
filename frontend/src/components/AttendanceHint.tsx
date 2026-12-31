import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { ApiError } from '../api/client'
import { fetchPoints } from '../api/points'
import './PushPrompt.css'

/** 유료 회차 하나를 여는 포인트 (서버 Episode.POINT_PRICE). 안내 문구에만 쓰고, 실제로 빠지는 양은 서버가 정함 */
const EPISODE_PRICE = 100

/**
 * 이어지는 작품의 1화 결말에 보이는 안내: 3화부터 포인트가 들고, 포인트는 출석으로 받음 (F-13·F-17).
 * 연속 7일이 걸리는 보상이라 3화 앞에서 처음 알면 일주일을 기다려야 해서 1화가 끝났을 때 미리 알림.
 * 이미 한 화를 열 만큼 있는 회원에게는 보이지 않음
 */
export function AttendanceHint() {
  const [to, setTo] = useState<string | null>(null)

  useEffect(() => {
    let ignore = false
    fetchPoints()
      .then(({ balance }) => !ignore && balance < EPISODE_PRICE && setTo('/me'))
      // 비회원은 401: 로그인을 마치면 출석 버튼이 있는 내 계정으로. 다른 실패면 회원인지 몰라 보이지 않음
      .catch((e) => !ignore && e instanceof ApiError && e.status === 401 && setTo('/login?return=%2Fme'))
    return () => {
      ignore = true
    }
  }, [])

  if (!to) return null

  return (
    <aside className="push-prompt push-prompt--card" aria-labelledby="attendance-hint-title">
      <p id="attendance-hint-title" className="t-body-strong">
        3화부터는 {EPISODE_PRICE}P로 열어요
      </p>
      <p className="t-caption muted">
        7일 연속 출석하면 100P를 받아요.{to !== '/me' && ' 출석은 로그인하고 할 수 있어요.'}
      </p>
      <div className="push-prompt__actions">
        <Link to={to} className="btn btn--ghost btn--plain">
          {to === '/me' ? '출석하러 가기' : '로그인하고 출석하기'}
        </Link>
      </div>
    </aside>
  )
}
