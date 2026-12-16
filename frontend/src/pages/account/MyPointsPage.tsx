import { Link } from 'react-router'
import { ApiError } from '../../api/client'
import { fetchPoints, POINT_REASON_LABEL } from '../../api/points'
import { SiteFooter } from '../../components/SiteFooter'
import { useApi } from '../../hooks/useApi'
import { usePageTitle } from '../../hooks/usePageTitle'
import { AccountHeader } from './AccountHeader'
import { dateOnly, points, signedPoints } from './format'
import '../MyAccountPage.css'

/** 내 계정 › 포인트 내역 (F-13, api.md 3.19): 잔액·소멸 예정·최근 내역 50줄 */
export function MyPointsPage() {
  usePageTitle('포인트 내역')
  const { state, reload } = useApi(fetchPoints, 'points')
  const needsLogin = state.status === 'error' && state.error instanceof ApiError && state.error.status === 401

  return (
    <div className="screen">
      <AccountHeader title="포인트 내역" back={{ to: '/me', label: '내 계정' }} />
      <main className="account-content">
        {state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
        {needsLogin && (
          <section className="account-section">
            <p className="t-body">포인트는 로그인한 회원만 쓸 수 있어요.</p>
            <Link to={`/login?return=${encodeURIComponent('/me/points')}`} className="btn btn--primary account-login">
              로그인
            </Link>
          </section>
        )}
        {state.status === 'error' && !needsLogin && (
          <div role="alert" className="account-error">
            <p className="t-caption muted">포인트를 불러오지 못했어요.</p>
            <button type="button" className="chip" onClick={reload}>
              다시 시도
            </button>
          </div>
        )}
        {state.status === 'done' && (
          <>
            <section className="account-section" aria-labelledby="points-balance">
              <h2 id="points-balance" className="t-label">
                지금 포인트
              </h2>
              <p className="t-display-xl account-points__balance">{points(state.data.balance)}</p>
              {state.data.expiring.length > 0 && (
                <ul className="account-points__expiring t-caption">
                  {state.data.expiring.map((e) => (
                    <li key={e.expiresAt}>
                      {dateOnly(e.expiresAt)}에 {points(e.amount)} 소멸 예정
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="account-section" aria-labelledby="points-history">
              <h2 id="points-history" className="t-label">
                최근 내역
              </h2>
              {state.data.history.length === 0 ? (
                <p className="t-caption muted">아직 포인트 내역이 없어요. 7일 연속 출석하면 100P를 받아요.</p>
              ) : (
                <dl className="account-list">
                  {state.data.history.map((h) => (
                    <div key={h.id}>
                      <dt className="t-caption muted">
                        {POINT_REASON_LABEL[h.reason]} · {dateOnly(h.createdAt)}
                      </dt>
                      <dd className="t-body">
                        {signedPoints(h.amount)} <span className="muted">(잔액 {points(h.balanceAfter)})</span>
                      </dd>
                    </div>
                  ))}
                </dl>
              )}
              <p className="t-caption muted">포인트는 무상으로 지급돼 환불되지 않고, 탈퇴하면 함께 사라져요.</p>
            </section>
          </>
        )}
      </main>
      <SiteFooter />
    </div>
  )
}
