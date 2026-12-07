import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { ApiError } from '../api/client'
import { login } from './api'
import { usePageTitle } from '../hooks/usePageTitle'
import './admin.css'

function loginError(error: unknown) {
  if (error instanceof ApiError) {
    if (error.code === 'ADMIN_LOGIN_FAILED') return '아이디 또는 비밀번호가 맞지 않아요.'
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
  usePageTitle('관리자 로그인')

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setSubmitting(true)
    setError(null)
    try {
      await login(String(form.get('username')), String(form.get('password')))
      navigate(from.from?.startsWith('/admin') ? from.from : '/admin', { replace: true })
    } catch (e) {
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
        <label className="admin-field">
          <span className="t-label-sm muted">아이디</span>
          <input name="username" autoComplete="username" required maxLength={50} autoFocus />
        </label>
        <label className="admin-field">
          <span className="t-label-sm muted">비밀번호</span>
          <input name="password" type="password" autoComplete="current-password" required maxLength={72} />
        </label>
        {error && (
          <p className="t-caption admin-error" role="alert">
            {error}
          </p>
        )}
        <button type="submit" className="admin-button admin-button--primary" disabled={submitting}>
          {submitting ? '로그인 중…' : '로그인'}
        </button>
      </form>
    </main>
  )
}
