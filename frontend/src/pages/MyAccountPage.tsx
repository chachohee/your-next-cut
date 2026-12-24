import { useState } from 'react'
import { Link } from 'react-router'
import { fetchAccount, logout, PROVIDER_NAME, type Account } from '../api/auth'
import { attend, fetchAttendance, type Attendance } from '../api/attendance'
import { ApiError } from '../api/client'
import { forgetPushOnThisDevice } from '../api/push'
import { fetchPoints } from '../api/points'
import { PopNumber } from '../components/PopNumber'
import { SiteFooter } from '../components/SiteFooter'
import { useApi } from '../hooks/useApi'
import { usePageTitle } from '../hooks/usePageTitle'
import { AccountHeader } from './account/AccountHeader'
import { NextRewardToast, RewardDialog } from './account/AttendanceCelebration'
import { points } from './account/format'
import './MyAccountPage.css'

/** 로그아웃은 한 번 더 확인: 로그아웃하면 이 기기에서는 기록이 안 보이므로 */
function LogoutControl() {
  const [confirming, setConfirming] = useState(false)

  if (!confirming) {
    return (
      <button type="button" className="btn btn--ghost btn--plain" onClick={() => setConfirming(true)}>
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
          className="btn btn--primary btn--plain"
          onClick={async () => {
            await forgetPushOnThisDevice() // 다음에 이 기기를 쓰는 사람이 회원의 알림을 받지 않게
            logout()
            window.location.replace('/')
          }}
        >
          로그아웃
        </button>
        {/* 확인 문구가 나타나면 누른 버튼이 사라지므로 포커스를 취소로 옮김 (Enter 한 번에 로그아웃되지 않게) */}
        <button type="button" className="btn btn--ghost btn--plain" onClick={() => setConfirming(false)} autoFocus>
          취소
        </button>
      </div>
    </div>
  )
}

/** 메뉴 한 줄: 누르면 하위 화면으로 */
function MenuLink({ to, label, detail }: { to: string; label: string; detail?: string }) {
  return (
    <li>
      <Link to={to} className="account-menu__item">
        <span className="t-body">{label}</span>
        <span className="t-caption muted">
          {detail}
          <span aria-hidden="true"> ›</span>
        </span>
      </Link>
    </li>
  )
}

function MyRecordsMenu() {
  return (
    <nav className="account-section" aria-labelledby="account-records">
      <h2 id="account-records" className="t-label">
        내 기록
      </h2>
      <ul className="account-menu">
        <MenuLink to="/me/library" label="보관함" />
        <MenuLink to="/endings" label="엔딩 도감" />
      </ul>
    </nav>
  )
}

/** 설정: 화면(글씨 크기)·플레이(자동 넘김·음성). 회원·비회원 모두 */
function SettingsMenu() {
  return (
    <nav className="account-section" aria-labelledby="account-settings">
      <h2 id="account-settings" className="t-label">
        설정
      </h2>
      <ul className="account-menu">
        <MenuLink to="/me/settings" label="화면·플레이 설정" detail="글씨 크기·자동 넘김·음성" />
      </ul>
    </nav>
  )
}

/**
 * 출석 체크 (F-17): 연속 7·14·21·28일째에 100·120·140·160P, 28일 주기. 하루라도 빠지면 1일부터.
 * 이번 주(7칸) 중 며칠 했는지 보여 주고, 출석하면 포인트 영역을 다시 불러옴.
 * 출석 직후: 보상 날이면 축하 창(RewardDialog), 아니면 다음 보상까지 남은 날 알림(NextRewardToast)
 */
/** 출석한 칸: 동그라미가 떨어지듯 들어오고 체크가 그려짐 */
function CheckMark() {
  return (
    <svg className="attendance-check" viewBox="0 0 16 16" width="16" height="16" aria-hidden="true">
      <path
        d="M3.5 8.5l3 3 6-7"
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
        pathLength={20}
      />
    </svg>
  )
}

function AttendanceSection({ onAttended }: { onAttended: () => void }) {
  const [celebrating, setCelebrating] = useState(false)
  const { state, reload } = useApi(fetchAttendance, 'attendance')
  const [result, setResult] = useState<Attendance | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const check = async () => {
    setBusy(true)
    setError('')
    try {
      const attended = await attend()
      setResult(attended)
      setCelebrating(attended.rewardToday > 0)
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
          <ol
            className="attendance-week"
            aria-label={`${week}주째 7일 중 ${weekDone}일 출석, 7일째에 ${weekDone < 7 ? data.nextReward : data.rewardToday}P`}
          >
            {Array.from({ length: 7 }, (_, i) => (
              <li
                key={i}
                // 방금 출석한 칸(result가 있을 때 마지막으로 찬 칸)만 움직임
                className={i < weekDone ? (result && i === weekDone - 1 ? 'is-done is-new' : 'is-done') : undefined}
                aria-hidden="true"
              >
                {i < weekDone ? <CheckMark /> : i === 6 ? <span className="attendance-week__reward">{data.nextReward}P</span> : i + 1}
              </li>
            ))}
          </ol>
          {data.rewardToday > 0 ? (
            <p
              className={result ? 't-body-strong attendance-reward motion-rise' : 't-body-strong attendance-reward'}
              role="status"
            >
              {data.streak}일 연속! {data.rewardToday}P를 받았어요.
            </p>
          ) : (
            <p className="t-caption muted">
              {data.daysToNextReward}일 더 출석하면 {data.nextReward}P
            </p>
          )}
          {result && celebrating && (
            <RewardDialog
              streak={result.streak}
              reward={result.rewardToday}
              nextReward={result.nextReward}
              onClose={() => setCelebrating(false)}
            />
          )}
          {result && result.rewardToday === 0 && (
            <NextRewardToast days={result.daysToNextReward} reward={result.nextReward} />
          )}
          <button
            type="button"
            className="btn btn--primary"
            onClick={check}
            disabled={busy || data.attendedToday}
          >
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

/** 위쪽 요약: 로그인 방식·포인트 잔액. 잔액을 누르면 포인트 내역 */
function SummaryCard({ account, pointsVersion }: { account: Account; pointsVersion: number }) {
  const { state } = useApi(fetchPoints, `points-${pointsVersion}`)
  // 출석으로 다시 불러오는 동안에도 직전 잔액을 보여 줘야, 새 잔액이 왔을 때 바뀐 자릿수만 튀어 오름
  const [balance, setBalance] = useState<number | null>(null)
  if (state.status === 'done' && state.data.balance !== balance) setBalance(state.data.balance)
  const provider = account.provider ? PROVIDER_NAME[account.provider] : ''
  return (
    <section className="account-summary" aria-label="요약">
      <p className="t-caption muted">{provider} 계정으로 로그인됨</p>
      <Link to="/me/points" className="account-summary__points">
        <span className="t-label">포인트 내역</span>
        <span className="t-display-lg">
          {balance !== null ? <PopNumber value={balance} format={points} /> : state.status === 'error' ? '-' : '…'}
          <span className="t-caption muted" aria-hidden="true">
            {' '}
            ›
          </span>
        </span>
      </Link>
    </section>
  )
}

/**
 * 회원: 요약(로그인 방식·잔액) + 출석 체크, 그 아래 분류별 메뉴.
 * 포인트 내역·로그인·동의 내역은 하위 화면 (/me/points, /me/info)
 */
function MemberView({ account }: { account: Account }) {
  // 출석으로 포인트가 생기면 요약의 잔액을 다시 불러옴
  const [pointsVersion, setPointsVersion] = useState(0)
  return (
    <>
      <SummaryCard account={account} pointsVersion={pointsVersion} />
      <AttendanceSection onAttended={() => setPointsVersion((v) => v + 1)} />

      <MyRecordsMenu />

      <section className="account-section" aria-labelledby="account-manage">
        <h2 id="account-manage" className="t-label">
          계정
        </h2>
        <ul className="account-menu">
          <MenuLink to="/me/info" label="로그인·동의 내역" />
        </ul>
      </section>

      <SettingsMenu />

      {/* 로그아웃·탈퇴는 맨 아래 (설정보다 아래: 자주 누르지 않고, 잘못 누르면 곤란해서) */}
      <section className="account-section" aria-label="로그아웃·탈퇴">
        <div className="account-actions">
          <LogoutControl />
          <Link to="/me/erase" className="t-caption muted account-withdraw">
            탈퇴하기
          </Link>
        </div>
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

      <MyRecordsMenu />
      <SettingsMenu />

      <section className="account-section account-actions" aria-label="기록 관리">
        <Link to="/me/erase" className="t-caption muted account-withdraw">
          이 기기 기록 지우기
        </Link>
      </section>
    </>
  )
}

/** 14 내 계정 (api.md 3.15): 회원이면 요약·출석 + 분류별 메뉴(내 기록·계정·설정) + 로그아웃·탈퇴, 비회원이면 로그인 안내 + 내 기록·설정 */
export function MyAccountPage() {
  usePageTitle('내 계정')
  const { state, reload } = useApi(fetchAccount, 'account')

  return (
    <div className="screen">
      <AccountHeader title="내 계정" back={{ to: '/', label: '홈' }} />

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
