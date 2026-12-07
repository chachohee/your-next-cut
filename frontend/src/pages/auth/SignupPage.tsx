import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { fetchPendingSignup, PROVIDER_NAME, signUp } from '../../api/auth'
import { useApi } from '../../hooks/useApi'
import { AuthPage } from './AuthPage'

const CONSENTS = [
  { key: 'terms', label: <><Link to="/terms" target="_blank">이용약관</Link>에 동의해요</> },
  { key: 'privacy', label: <><Link to="/privacy" target="_blank">개인정보 수집·이용</Link>에 동의해요</> },
  { key: 'over14', label: <>만 14세 이상이에요</> },
] as const

type Key = (typeof CONSENTS)[number]['key']

/**
 * 가입 동의 (api.md 3.14, compliance.md 6번·만 14세 미만). 카카오·구글에서 처음 로그인한 사람만 옴.
 * 필수 3개를 모두 체크해야 가입 버튼이 눌림. 미리 체크해 두지 않음
 */
export function SignupPage() {
  const navigate = useNavigate()
  const { state, reload } = useApi(fetchPendingSignup, 'pending-signup')
  const [checked, setChecked] = useState<Record<Key, boolean>>({ terms: false, privacy: false, over14: false })
  const [status, setStatus] = useState<'idle' | 'sending' | 'failed'>('idle')
  const allChecked = CONSENTS.every(({ key }) => checked[key])

  const submit = async () => {
    setStatus('sending')
    try {
      const result = await signUp()
      navigate('/login/complete', { replace: true, state: { result } })
    } catch {
      setStatus('failed')
    }
  }

  if (state.status === 'loading') {
    return (
      <AuthPage title="가입">
        <p className="t-caption muted">불러오는 중…</p>
      </AuthPage>
    )
  }
  if (state.status === 'error') {
    return (
      <AuthPage title="가입">
        <p className="t-caption muted" role="alert">
          가입 정보를 불러오지 못했어요.
        </p>
        <button type="button" className="chip" onClick={reload}>
          다시 시도
        </button>
      </AuthPage>
    )
  }
  if (state.data === null) {
    return (
      <AuthPage title="가입">
        <p className="t-body">가입 정보가 만료됐어요. 다시 로그인해 주세요.</p>
        <Link to="/login" className="btn btn--primary">
          로그인
        </Link>
      </AuthPage>
    )
  }

  return (
    <AuthPage title="가입">
      <p className="t-body">{PROVIDER_NAME[state.data]} 계정으로 처음 오셨어요. 아래에 동의하면 가입돼요.</p>
      <p className="t-caption muted">
        저장하는 정보는 {PROVIDER_NAME[state.data]} 로그인 식별값과 동의한 시각뿐이에요. 지금 이 기기의 플레이
        기록은 그대로 계정으로 이어져요.
      </p>
      <fieldset className="consent-list">
        <legend className="visually-hidden">필수 동의</legend>
        {CONSENTS.map(({ key, label }) => (
          <label key={key}>
            <input
              type="checkbox"
              checked={checked[key]}
              onChange={(event) => setChecked((prev) => ({ ...prev, [key]: event.target.checked }))}
            />
            <span>
              <span className="t-label-sm">[필수]</span> {label}
            </span>
          </label>
        ))}
      </fieldset>
      {status === 'failed' && (
        <p className="t-caption auth-page__error" role="alert">
          가입하지 못했어요. 잠시 뒤 다시 시도해 주세요.
        </p>
      )}
      <div className="auth-page__actions">
        <button
          type="button"
          className="btn btn--primary"
          onClick={submit}
          disabled={!allChecked || status === 'sending'}
        >
          {status === 'sending' ? '가입하는 중…' : '동의하고 가입하기'}
        </button>
        <Link to="/" className="btn btn--ghost">
          가입하지 않기
        </Link>
      </div>
    </AuthPage>
  )
}
