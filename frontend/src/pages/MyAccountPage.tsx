import { useState } from 'react'
import { Link } from 'react-router'
import { fetchAccount, logout, PROVIDER_NAME, type Account } from '../api/auth'
import { attend, fetchAttendance, type Attendance } from '../api/attendance'
import { ApiError } from '../api/client'
import { fetchPoints, POINT_REASON_LABEL } from '../api/points'
import { SiteFooter } from '../components/SiteFooter'
import { useApi } from '../hooks/useApi'
import { usePageTitle } from '../hooks/usePageTitle'
import './MyAccountPage.css'

const dateTime = (value: string) =>
  new Date(value).toLocaleString('ko-KR', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })

/** 로그아웃은 한 번 더 확인: 로그아웃하면 이 기기에서는 기록이 안 보이므로 */
function LogoutControl() {
  const [confirming, setConfirming] = useState(false)

  if (!confirming) {
    return (
      <button type="button" className="btn btn--ghost" onClick={() => setConfirming(true)}>
        로그아웃
      </button>
    )
  }
  return (
    <div className="account-confirm" role="group" aria-label="로그아웃 확인">
      <p className="t-caption">로그아웃하면 이 기기에서는 기록이 보이지 않아요. 다시 로그인하면 그대로 돌아와요.</p>
      <div className="account-confirm__row">
        <button
          type="button"
          className="btn btn--primary"
          onClick={() => {
            logout()
            window.location.replace('/')
          }}
        >
          로그아웃
        </button>
        {/* 확인 문구가 나타나면 누른 버튼이 사라지므로 포커스를 취소로 옮김 (Enter 한 번에 로그아웃되지 않게) */}
        <button type="button" className="btn btn--ghost" onClick={() => setConfirming(false)} autoFocus>
          취소
        </button>
      </div>
    </div>
  )
}

function MyRecordsLinks() {
  return (
    <section className="account-section" aria-labelledby="account-records">
      <h2 id="account-records" className="t-label">
        내 기록
      </h2>
      <ul className="account-links">
        <li>
          <Link to="/me/library" className="t-body">
            보관함<span aria-hidden="true"> ›</span>
          </Link>
        </li>
        <li>
          <Link to="/endings" className="t-body">
            엔딩 도감<span aria-hidden="true"> ›</span>
          </Link>
        </li>
      </ul>
    </section>
  )
}

const dateOnly = (value: string) =>
  new Date(value).toLocaleDateString('ko-KR', { year: 'numeric', month: 'long', day: 'numeric' })

const signed = (amount: number) => `${amount > 0 ? '+' : ''}${amount.toLocaleString('ko-KR')}P`

/** 포인트 잔액·소멸 예정·최근 내역 (F-13). 소멸 예정은 잔액 옆에 보여 줌 (compliance.md) */
/**
 * 출석 체크 (F-17): 연속 7·14·21·28일째에 100·120·140·160P, 28일 주기. 하루라도 빠지면 1일부터.
 * 이번 주(7칸) 중 며칠 했는지 보여 주고, 출석하면 포인트 영역을 다시 불러옴
 */
function AttendanceSection({ onAttended }: { onAttended: () => void }) {
  const { state, reload } = useApi(fetchAttendance, 'attendance')
  const [result, setResult] = useState<Attendance | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const check = async () => {
    setBusy(true)
    setError('')
    try {
      setResult(await attend())
      onAttended()
    } catch (e) {
      setError(e instanceof ApiError && e.code === 'ALREADY_ATTENDED' ? '오늘은 이미 출석했어요.' : '출석하지 못했어요. 잠시 뒤 다시 눌러 주세요.')
      if (e instanceof ApiError && e.code === 'ALREADY_ATTENDED') reload()
    } finally {
      setBusy(false)
    }
  }

  const data = result ?? (state.status === 'done' ? state.data : null)
  // 이번 주(주기 안의 7일 묶음)에서 며칠째까지 했는지. 보상 날 당일이면 7칸이 다 참
  const weekDone = data ? (data.cycleDay === 0 ? 0 : ((data.cycleDay - 1) % 7) + 1) : 0
  const week = data ? Math.floor((Math.max(data.cycleDay, 1) - 1) / 7) + 1 : 1

  return (
    <section className="account-section" aria-labelledby="account-attendance">
      <h2 id="account-attendance" className="t-label">
        출석 체크
      </h2>
      {state.status === 'error' && !result && (
        <p className="t-caption muted">
          출석 정보를 불러오지 못했어요.{' '}
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </p>
      )}
      {state.status === 'loading' && !result && <p className="t-caption muted">불러오는 중…</p>}
      {data && (
        <>
          <p className="t-body">
            {data.streak > 0 ? `${data.streak}일 연속 출석 중` : '오늘부터 연속 출석을 시작해요'}
          </p>
          <ol className="attendance-week" aria-label={`${week}주째 7일 중 ${weekDone}일 출석`}>
            {Array.from({ length: 7 }, (_, i) => (
              <li key={i} className={i < weekDone ? 'is-done' : undefined} aria-hidden="true">
                {i < weekDone ? '✓' : i + 1}
              </li>
            ))}
          </ol>
          {data.rewardToday > 0 ? (
            <p className="t-body-strong attendance-reward" role="status">
              {data.streak}일 연속! {data.rewardToday}P를 받았어요.
            </p>
          ) : (
            <p className="t-caption muted">
              {data.daysToNextReward}일 더 출석하면 {data.nextReward}P
            </p>
          )}
          <button type="button" className="btn btn--primary" onClick={check} disabled={busy || data.attendedToday}>
            {data.attendedToday ? '오늘 출석 완료' : busy ? '출석하는 중…' : '오늘 출석하기'}
          </button>
          {error && (
            <p className="t-caption attendance-error" role="alert">
              {error}
            </p>
          )}
          <p className="t-caption muted">
            연속 7·14·21·28일째에 100·120·140·160P. 28일을 채우면 다시 100P부터, 하루라도 빠지면 1일부터예요.
          </p>
        </>
      )}
    </section>
  )
}

function PointsSection({ version }: { version: number }) {
  const { state, reload } = useApi(fetchPoints, `points-${version}`)
  return (
    <section className="account-section" aria-labelledby="account-points">
      <h2 id="account-points" className="t-label">
        포인트
      </h2>
      {state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
      {state.status === 'error' && (
        <p className="t-caption muted">
          포인트를 불러오지 못했어요.{' '}
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </p>
      )}
      {state.status === 'done' && (
        <>
          <p className="t-display-xl account-points__balance">{state.data.balance.toLocaleString('ko-KR')}P</p>
          {state.data.expiring.length > 0 && (
            <ul className="account-points__expiring t-caption">
              {state.data.expiring.map((e) => (
                <li key={e.expiresAt}>
                  {dateOnly(e.expiresAt)}에 {e.amount.toLocaleString('ko-KR')}P 소멸 예정
                </li>
              ))}
            </ul>
          )}
          {state.data.history.length === 0 ? (
            <p className="t-caption muted">아직 포인트 내역이 없어요.</p>
          ) : (
            <dl className="account-list">
              {state.data.history.map((h) => (
                <div key={h.id}>
                  <dt className="t-caption muted">
                    {POINT_REASON_LABEL[h.reason]} · {dateOnly(h.createdAt)}
                  </dt>
                  <dd className="t-body">
                    {signed(h.amount)} <span className="muted">(잔액 {h.balanceAfter.toLocaleString('ko-KR')}P)</span>
                  </dd>
                </div>
              ))}
            </dl>
          )}
          <p className="t-caption muted">포인트는 무상으로 지급돼 환불되지 않고, 탈퇴하면 함께 사라져요.</p>
        </>
      )}
    </section>
  )
}

function MemberView({ account }: { account: Account }) {
  // 출석으로 포인트가 생기면 포인트 영역을 다시 불러옴
  const [pointsVersion, setPointsVersion] = useState(0)
  const provider = account.provider ? PROVIDER_NAME[account.provider] : ''
  return (
    <>
      <section className="account-section" aria-labelledby="account-login">
        <h2 id="account-login" className="t-label">
          로그인 정보
        </h2>
        <dl className="account-list">
          <div>
            <dt className="t-caption muted">로그인 방식</dt>
            <dd className="t-body-strong">{provider}</dd>
          </div>
          {account.joinedAt && (
            <div>
              <dt className="t-caption muted">가입</dt>
              <dd className="t-body">{dateTime(account.joinedAt)}</dd>
            </div>
          )}
          {account.lastLoginAt && (
            <div>
              <dt className="t-caption muted">마지막 로그인</dt>
              <dd className="t-body">{dateTime(account.lastLoginAt)}</dd>
            </div>
          )}
        </dl>
        <p className="t-caption muted">
          {provider} 회원번호(로그인 확인용)와 이 화면의 시각만 보관해요. 닉네임·이메일은 받지 않아요.{' '}
          <Link to="/privacy">개인정보 처리방침</Link>
        </p>
      </section>

      {account.agreements && (
        <section className="account-section" aria-labelledby="account-agreements">
          <h2 id="account-agreements" className="t-label">
            동의 내역
          </h2>
          <dl className="account-list">
            <div>
              <dt className="t-caption muted">
                <Link to="/terms">이용약관</Link>
              </dt>
              <dd className="t-body">{dateTime(account.agreements.terms)} 동의</dd>
            </div>
            <div>
              <dt className="t-caption muted">
                <Link to="/privacy">개인정보 수집·이용</Link>
              </dt>
              <dd className="t-body">{dateTime(account.agreements.privacy)} 동의</dd>
            </div>
            <div>
              <dt className="t-caption muted">만 14세 이상</dt>
              <dd className="t-body">{dateTime(account.agreements.age)} 확인</dd>
            </div>
          </dl>
        </section>
      )}

      <AttendanceSection onAttended={() => setPointsVersion((v) => v + 1)} />
      <PointsSection version={pointsVersion} />

      <MyRecordsLinks />

      <section className="account-section account-actions" aria-label="계정 관리">
        <LogoutControl />
        <Link to="/me/erase" className="t-caption muted account-withdraw">
          탈퇴하기
        </Link>
      </section>
    </>
  )
}

function AnonymousView() {
  return (
    <>
      <section className="account-section" aria-labelledby="account-login">
        <h2 id="account-login" className="t-label">
          로그인 정보
        </h2>
        <p className="t-body">로그인하지 않았어요. 기록은 이 기기에만 저장돼요.</p>
        <p className="t-caption muted">로그인하면 다른 기기에서도 이어 볼 수 있어요. 이 기기의 기록은 계정으로 옮겨져요.</p>
        <Link to={`/login?return=${encodeURIComponent('/me')}`} className="btn btn--primary account-login">
          로그인
        </Link>
      </section>

      <MyRecordsLinks />

      <section className="account-section account-actions" aria-label="기록 관리">
        <Link to="/me/erase" className="t-caption muted account-withdraw">
          이 기기 기록 지우기
        </Link>
      </section>
    </>
  )
}

/** 14 내 계정 (api.md 3.15): 로그인 정보·동의 내역·내 기록 바로가기·로그아웃·탈퇴 */
export function MyAccountPage() {
  usePageTitle('내 계정')
  const { state, reload } = useApi(fetchAccount, 'account')

  return (
    <div className="screen">
      <header className="account-header">
        <Link to="/" className="t-label-sm muted">
          <span aria-hidden="true">← </span>홈
        </Link>
        <p className="t-label-sm account-header__eyebrow">MY ACCOUNT</p>
        <h1 className="t-display-lg">내 계정</h1>
      </header>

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
        {state.status === 'done' && (state.data.linked ? <MemberView account={state.data} /> : <AnonymousView />)}
      </main>
      <SiteFooter />
    </div>
  )
}
