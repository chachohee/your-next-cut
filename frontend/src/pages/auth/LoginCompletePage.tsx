import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'
import { completeLogin, takeReturnPath, type LoginResult } from '../../api/auth'
import { AuthPage } from './AuthPage'

// 결과는 서버가 한 번만 줌(api.md 3.13). 개발 모드(StrictMode)는 effect를 두 번 실행하므로 요청을 하나로 묶음
let pending: Promise<LoginResult> | null = null

type View = { status: 'loading' } | { status: 'failed' } | { status: 'done'; result: LoginResult }

/**
 * 로그인 완료 (api.md 3.13). 카카오·구글에서 돌아오면 서버가 이 화면으로 보냄(?error면 취소·실패).
 * 가입 동의 화면에서 가입했으면 결과를 state로 받아 옴
 */
export function LoginCompletePage() {
  const location = useLocation()
  const [params] = useSearchParams()
  const fromSignup = (location.state as { result?: LoginResult } | null)?.result
  const [view, setView] = useState<View>(() =>
    fromSignup ? { status: 'done', result: fromSignup } : params.has('error') ? { status: 'failed' } : { status: 'loading' },
  )
  const continueRef = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    if (view.status !== 'loading') return
    pending ??= completeLogin()
    pending
      .then((result) => setView({ status: 'done', result }))
      .catch(() => setView({ status: 'failed' }))
      .finally(() => {
        pending = null
      })
  }, [view.status])

  useEffect(() => {
    if (view.status === 'done') continueRef.current?.focus()
  }, [view.status])

  // 새로고침으로 이동: 메모리에 남은 값(홈의 엔딩 도감 수 등)이 로그인 전 방문자 기준이라 화면을 새로 그림
  const proceed = () => window.location.replace(takeReturnPath())

  if (view.status === 'loading') {
    return (
      <AuthPage title="로그인 중">
        <p className="t-caption muted" role="status">
          로그인을 마무리하는 중…
        </p>
      </AuthPage>
    )
  }
  if (view.status === 'failed') {
    return (
      <AuthPage title="로그인하지 못했어요">
        <p className="t-body" role="alert">
          로그인을 취소했거나 시간이 지났어요. 이 기기의 기록은 그대로 있어요.
        </p>
        <div className="auth-page__actions">
          <Link to="/login" className="btn btn--primary">
            다시 로그인
          </Link>
          <Link to="/" className="btn btn--ghost">
            홈으로
          </Link>
        </div>
      </AuthPage>
    )
  }

  const { newMember, mergedSessions } = view.result
  return (
    <AuthPage title={newMember ? '가입했어요' : '로그인했어요'}>
      <p className="t-body" role="status">
        {newMember
          ? '이 기기의 플레이 기록과 엔딩 도감이 계정에 저장돼요. 다른 기기에서 로그인하면 이어 볼 수 있어요.'
          : mergedSessions > 0
            ? `이 기기에서 플레이한 기록 ${mergedSessions}개를 계정으로 합쳤어요.`
            : '계정의 플레이 기록과 엔딩 도감을 불러왔어요.'}
      </p>
      <div className="auth-page__actions">
        <button ref={continueRef} type="button" className="btn btn--primary" onClick={proceed}>
          계속하기
        </button>
      </div>
    </AuthPage>
  )
}
