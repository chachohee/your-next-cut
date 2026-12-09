import { Link, useLocation } from 'react-router'
import { fetchAccount, PROVIDER_NAME } from '../api/auth'
import { useApi } from '../hooks/useApi'
import './AccountBox.css'

/**
 * 로그인 안내·상태 (홈 아래, 엔딩 도감 아래, 보관함 아래). 플레이 화면에는 두지 않음 (service-plan.md 8장 "로그인은 필요할 때만").
 * 로그인했으면 내 계정 화면(/me)으로 가는 한 줄만: 로그아웃·탈퇴는 내 계정 화면에 모음
 */
export function AccountBox() {
  const { pathname, search } = useLocation()
  const { state } = useApi(fetchAccount, 'account')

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
      <div className="account-box__row">
        <p className="t-caption muted">{provider} 계정으로 로그인됨</p>
        <Link to="/me" className="t-caption account-box__link">
          내 계정<span aria-hidden="true"> ›</span>
        </Link>
      </div>
    </section>
  )
}
