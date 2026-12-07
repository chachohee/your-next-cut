import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { PROVIDER_NAME, startLogin, type Provider } from '../../api/auth'
import { AuthPage } from './AuthPage'

const PROVIDERS: Provider[] = ['KAKAO', 'GOOGLE']

/**
 * 로그인 (api.md 3.12, service-plan.md 8장 "로그인은 필요할 때만").
 * 로그인하지 않아도 플레이할 수 있고, 로그인하면 기록이 계정에 저장돼 다른 기기에서도 이어 볼 수 있음
 */
export function LoginPage() {
  const [params] = useSearchParams()
  const [pending, setPending] = useState<Provider | null>(null)
  const [failed, setFailed] = useState(false)

  const login = async (provider: Provider) => {
    setPending(provider)
    setFailed(false)
    try {
      await startLogin(provider, params.get('return') ?? '/')
    } catch {
      setPending(null)
      setFailed(true)
    }
  }

  return (
    <AuthPage title="로그인">
      <p className="t-body">
        로그인하면 이 기기의 플레이 기록과 엔딩 도감이 계정에 저장돼서, 다른 기기에서도 이어 볼 수 있어요.
      </p>
      <p className="t-caption muted">
        로그인하지 않아도 플레이할 수 있어요. 계정에는 로그인 식별값만 저장하고 이름·이메일은 받지 않아요.
      </p>
      {failed && (
        <p className="t-caption auth-page__error" role="alert">
          로그인을 시작하지 못했어요. 잠시 뒤 다시 시도해 주세요.
        </p>
      )}
      <div className="auth-page__actions">
        {PROVIDERS.map((provider) => (
          <button
            key={provider}
            type="button"
            className="btn btn--ghost"
            onClick={() => login(provider)}
            disabled={pending !== null}
          >
            {pending === provider ? '이동하는 중…' : `${PROVIDER_NAME[provider]}로 계속하기`}
          </button>
        ))}
      </div>
    </AuthPage>
  )
}
