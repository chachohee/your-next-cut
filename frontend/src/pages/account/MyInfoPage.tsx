import { Link } from 'react-router'
import { fetchAccount, PROVIDER_NAME } from '../../api/auth'
import { SiteFooter } from '../../components/SiteFooter'
import { useApi } from '../../hooks/useApi'
import { usePageTitle } from '../../hooks/usePageTitle'
import { AccountHeader } from './AccountHeader'
import { dateTime } from './format'
import '../MyAccountPage.css'

/** 내 계정 › 로그인·동의 내역 (api.md 3.15): 로그인 방식·가입·마지막 로그인, 약관·처리방침·만 14세 동의 시각 */
export function MyInfoPage() {
  usePageTitle('로그인·동의 내역')
  const { state, reload } = useApi(fetchAccount, 'account')

  return (
    <div className="screen">
      <AccountHeader title="로그인·동의 내역" back={{ to: '/me', label: '내 계정' }} />
      <main className="account-content">
        {state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
        {state.status === 'error' && (
          <div role="alert" className="account-error">
            <p className="t-caption muted">불러오지 못했어요.</p>
            <button type="button" className="chip" onClick={reload}>
              다시 시도
            </button>
          </div>
        )}
        {state.status === 'done' && !state.data.linked && (
          <section className="account-section">
            <p className="t-body">로그인하지 않았어요. 기록은 이 기기에만 저장돼요.</p>
            <Link to={`/login?return=${encodeURIComponent('/me/info')}`} className="btn btn--primary account-login">
              로그인
            </Link>
          </section>
        )}
        {state.status === 'done' && state.data.linked && (
          <>
            <section className="account-section" aria-labelledby="account-login">
              <h2 id="account-login" className="t-label">
                로그인 정보
              </h2>
              <dl className="account-list">
                {state.data.memberId !== null && (
                  <div>
                    <dt className="t-caption muted">회원번호</dt>
                    <dd className="t-body-strong">{state.data.memberId}</dd>
                  </div>
                )}
                <div>
                  <dt className="t-caption muted">로그인 방식</dt>
                  <dd className="t-body-strong">{state.data.provider ? PROVIDER_NAME[state.data.provider] : ''}</dd>
                </div>
                {state.data.joinedAt && (
                  <div>
                    <dt className="t-caption muted">가입</dt>
                    <dd className="t-body">{dateTime(state.data.joinedAt)}</dd>
                  </div>
                )}
                {state.data.lastLoginAt && (
                  <div>
                    <dt className="t-caption muted">마지막 로그인</dt>
                    <dd className="t-body">{dateTime(state.data.lastLoginAt)}</dd>
                  </div>
                )}
              </dl>
              <p className="t-caption muted">
                {state.data.provider ? PROVIDER_NAME[state.data.provider] : ''} 회원번호(로그인 확인용)와 이 화면의
                시각만 보관해요. 닉네임·이메일은 받지 않아요. 문의할 때 회원번호를 알려 주시면 찾아볼 수 있어요.{' '}
                <Link to="/privacy">개인정보 처리방침</Link>
              </p>
            </section>

            {state.data.agreements && (
              <section className="account-section" aria-labelledby="account-agreements">
                <h2 id="account-agreements" className="t-label">
                  동의 내역
                </h2>
                <dl className="account-list">
                  <div>
                    <dt className="t-caption muted">
                      <Link to="/terms">이용약관</Link>
                    </dt>
                    <dd className="t-body">{dateTime(state.data.agreements.terms)} 동의</dd>
                  </div>
                  <div>
                    <dt className="t-caption muted">
                      <Link to="/privacy">개인정보 수집·이용</Link>
                    </dt>
                    <dd className="t-body">{dateTime(state.data.agreements.privacy)} 동의</dd>
                  </div>
                  <div>
                    <dt className="t-caption muted">만 14세 이상</dt>
                    <dd className="t-body">{dateTime(state.data.agreements.age)} 확인</dd>
                  </div>
                </dl>
              </section>
            )}
          </>
        )}
      </main>
      <SiteFooter />
    </div>
  )
}
