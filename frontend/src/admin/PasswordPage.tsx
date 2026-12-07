import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { useAdminContext } from './adminContext'
import { changeMyPassword, errorMessage } from './api'
import { useAdminTitle } from './useAdminTitle'

const MIN_LENGTH = 12
const MAX_BYTES = 72 // BCrypt 한도 (서버도 확인)

/** 화면에서 먼저 알려주는 규칙. 최종 확인은 서버 (api.md 4.0-3) */
function check(current: string, next: string, confirm: string): string | null {
  if (next.length < MIN_LENGTH) return `새 비밀번호는 ${MIN_LENGTH}자 이상이어야 해요.`
  if (new TextEncoder().encode(next).length > MAX_BYTES) return '새 비밀번호가 너무 길어요. (72바이트까지)'
  if (next === current) return '새 비밀번호가 지금 비밀번호와 같아요.'
  if (next !== confirm) return '새 비밀번호 확인이 맞지 않아요.'
  return null
}

/** /admin/password: 내 비밀번호 바꾸기. 임시 비밀번호로 들어오면 여기로 먼저 옴 */
export function PasswordPage() {
  useAdminTitle('비밀번호 변경')
  const navigate = useNavigate()
  const { me, reloadMe } = useAdminContext()
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  if (me.root) {
    return (
      <div className="admin-stack">
        <header className="admin-page-header">
          <h1 className="t-display-md">비밀번호 변경</h1>
          <p className="t-caption muted">루트 비밀번호는 서버 환경 변수(ADMIN_PASSWORD_HASH)를 바꿔 다시 배포해요.</p>
        </header>
      </div>
    )
  }

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const current = String(form.get('current'))
    const next = String(form.get('next'))
    const problem = check(current, next, String(form.get('confirm')))
    if (problem) {
      setError(problem)
      return
    }
    setSaving(true)
    setError(null)
    try {
      await changeMyPassword(current, next)
      reloadMe()
      navigate('/admin', { replace: true, state: { passwordChanged: true } })
    } catch (e) {
      setError(errorMessage(e))
      setSaving(false)
    }
  }

  return (
    <div className="admin-stack">
      <header className="admin-page-header">
        <p className="t-label-sm muted">{me.username}</p>
        <h1 className="t-display-md">비밀번호 변경</h1>
        {me.passwordChangeRequired ? (
          <p className="t-caption admin-error" role="status">
            임시 비밀번호로 로그인했어요. 비밀번호를 바꾸면 다른 메뉴를 쓸 수 있어요.
          </p>
        ) : (
          <p className="t-caption muted">바꾸면 다른 기기에서 로그인한 곳은 로그아웃돼요.</p>
        )}
      </header>
      <form className="admin-card admin-form admin-form--narrow" onSubmit={submit}>
        {/* 비밀번호 관리자가 이 계정의 비밀번호로 저장하게 아이디를 같이 둠 */}
        <input type="text" name="username" autoComplete="username" value={me.username} readOnly hidden />
        <label className="admin-field">
          <span className="t-label-sm muted">{me.passwordChangeRequired ? '임시 비밀번호' : '지금 비밀번호'}</span>
          <input name="current" type="password" autoComplete="current-password" required />
        </label>
        <label className="admin-field">
          <span className="t-label-sm muted">새 비밀번호 (12자 이상)</span>
          <input name="next" type="password" autoComplete="new-password" required minLength={MIN_LENGTH} />
        </label>
        <label className="admin-field">
          <span className="t-label-sm muted">새 비밀번호 확인</span>
          <input name="confirm" type="password" autoComplete="new-password" required />
        </label>
        {error && (
          <p className="t-caption admin-error" role="alert">
            {error}
          </p>
        )}
        <div className="admin-form__actions">
          <button type="submit" className="admin-button admin-button--primary" disabled={saving}>
            {saving ? '바꾸는 중…' : '비밀번호 바꾸기'}
          </button>
        </div>
      </form>
    </div>
  )
}
