import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { ApiError } from '../api/client'
import { login, loginTwoFactor } from './api'
import { usePageTitle } from '../hooks/usePageTitle'
import './admin.css'

function loginError(error: unknown) {
  if (error instanceof ApiError) {
    if (error.code === 'ADMIN_LOGIN_FAILED') return '아이디 또는 비밀번호가 맞지 않아요.'
    if (error.code === 'ADMIN_TWO_FACTOR_CODE_INVALID') return '맞지 않거나 이미 쓴 숫자예요. 앱에 새로 나온 숫자를 넣어 주세요.'
    if (error.code === 'LOGIN_NOT_PENDING') return '시간이 지나서 처음부터 다시 로그인해야 해요.'
    if (error.code === 'ADMIN_LOGIN_LOCKED') return '로그인을 5번 연속 실패해서 15분 동안 잠겼어요.'
  }
  return '로그인하지 못했어요. 잠시 뒤 다시 시도해 주세요.'
}

/** 관리자 로그인 (api.md 4.0). Figma에 따로 없어 관리자 화면 스타일로 */
export function LoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const from = (location.state as { from?: string; expired?: boolean } | null) ?? {}
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  // 비밀번호가 맞아서 2단계 인증을 기다리는 중. 복구 코드는 글자라 키보드 종류가 다름
  const [step, setStep] = useState<'password' | 'code' | 'recovery'>('password')
  usePageTitle('관리자 로그인')

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setSubmitting(true)
    setError(null)
    try {
      if (step === 'password') {
        const needsCode = await login(String(form.get('username')), String(form.get('password')))
        if (needsCode) {
          setStep('code')
          setSubmitting(false)
          return
        }
      } else {
        await loginTwoFactor(String(form.get('code')))
      }
      navigate(from.from?.startsWith('/admin') ? from.from : '/admin', { replace: true })
    } catch (e) {
      if (e instanceof ApiError && e.code === 'LOGIN_NOT_PENDING') setStep('password')
      setError(loginError(e))
      setSubmitting(false)
    }
  }

  return (
    <main className="admin admin-login" data-theme="base">
      <form className="admin-login__form" onSubmit={submit} aria-labelledby="admin-login-title">
        <h1 id="admin-login-title" className="admin-topbar__brand">
          다음 컷은 네가 <span className="t-label-sm admin-badge">ADMIN</span>
          <span className="visually-hidden"> 로그인</span>
        </h1>
        {from.expired && !error && (
          <p className="t-caption muted" role="status">
            로그인이 만료됐어요. 다시 로그인하면 보던 화면으로 돌아가요.
          </p>
        )}
        {step === 'password' ? (
          <>
            <label className="admin-field">
              <span className="t-label-sm muted">아이디</span>
              <input name="username" autoComplete="username" required maxLength={50} autoFocus />
            </label>
            <label className="admin-field">
              <span className="t-label-sm muted">비밀번호</span>
              <input name="password" type="password" autoComplete="current-password" required maxLength={72} />
            </label>
          </>
        ) : (
          <label className="admin-field" key={step}>
            <span className="t-label-sm muted">{step === 'code' ? '인증 앱의 6자리 숫자' : '복구 코드'}</span>
            {step === 'code' ? (
              <input name="code" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9 ]{6,7}" required autoFocus />
            ) : (
              <input name="code" autoComplete="off" autoCapitalize="characters" required maxLength={40} autoFocus />
            )}
          </label>
        )}
        {error && (
          <p className="t-caption admin-error" role="alert">
            {error}
          </p>
        )}
        <button type="submit" className="admin-button admin-button--primary" disabled={submitting}>
          {submitting ? '로그인 중…' : '로그인'}
        </button>
        {step !== 'password' && (
          <button
            type="button"
            className="admin-login__switch t-caption"
            onClick={() => {
              setStep(step === 'code' ? 'recovery' : 'code')
              setError(null)
            }}
          >
            {step === 'code' ? '휴대폰이 없어요 (복구 코드로 로그인)' : '인증 앱의 숫자로 로그인'}
          </button>
        )}
      </form>
    </main>
  )
}
