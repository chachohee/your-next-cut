import { useState } from 'react'
import { Link, useLocation } from 'react-router'
import { fetchAccount, logout, PROVIDER_NAME } from '../api/auth'
import { useApi } from '../hooks/useApi'
import './AccountBox.css'

/**
 * 로그인 안내·상태 (홈 아래, 엔딩 도감 아래). 플레이 화면에는 두지 않음 (service-plan.md 8장 "로그인은 필요할 때만").
 * 로그아웃은 한 번 더 확인: 로그아웃하면 이 기기에서는 기록이 안 보이므로
 */
export function AccountBox() {
  const { pathname, search } = useLocation()
  const { state } = useApi(fetchAccount, 'account')
  const [confirming, setConfirming] = useState(false)

  if (state.status !== 'done') return null

  if (!state.data.linked) {
    return (
      <section className="account-box" aria-label="로그인">
        <p className="t-caption muted">다른 기기에서도 이어 보려면</p>
        <Link to={`/login?return=${encodeURIComponent(pathname + search)}`} className="t-body-strong account-box__link">
          로그인
        </Link>
      </section>
    )
  }

  const provider = state.data.provider ? PROVIDER_NAME[state.data.provider] : ''
  return (
    <section className="account-box" aria-label="계정">
      {confirming ? (
        <>
          <p className="t-caption">
            로그아웃하면 이 기기에서는 기록이 보이지 않아요. 다시 로그인하면 그대로 돌아와요.
          </p>
          <div className="account-box__row">
            <button
              type="button"
              className="chip"
              onClick={() => {
                logout()
                window.location.replace('/')
              }}
            >
              로그아웃
            </button>
            <button type="button" className="chip" onClick={() => setConfirming(false)}>
              취소
            </button>
          </div>
        </>
      ) : (
        <>
          <div className="account-box__row">
            <p className="t-caption muted">{provider} 계정으로 로그인됨</p>
            <button type="button" className="chip" onClick={() => setConfirming(true)}>
              로그아웃
            </button>
          </div>
          {/* 탈퇴 = 내 기록 지우기 시트 (회원이면 탈퇴 문구로 보임) */}
          <Link to="/me/records" className="t-caption muted account-box__link account-box__withdraw">
            탈퇴하기
          </Link>
        </>
      )}
    </section>
  )
}
