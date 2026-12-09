import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { PROVIDER_NAME, startLogin, type Provider } from '../../api/auth'
import { AuthPage } from './AuthPage'

const PROVIDERS: Provider[] = ['KAKAO', 'GOOGLE']

/**
 * 각 회사 로그인 버튼 가이드를 따름 (2026-12-07 확인, security.md 8번):
 * - 카카오: 배경 #FEE500, 검은 말풍선 심볼, 문구 "카카오 로그인"(검정 85%), 모서리 12px. 심볼은 모양·색을 바꾸면 안 되고
 *   카카오 개발자 리소스 다운로드(도구 > 리소스 다운로드 > 카카오 로그인)에서만 받을 수 있음. 심볼만 있는 파일이 없어
 *   kakao_login_light.svg(원형 아이콘)의 말풍선 path를 그대로 두고 노란 원 배경만 뺌 → public/brand/kakao-symbol.svg (2026-12-10)
 * - Google: 밝은 테마(흰 배경, 테두리 #747775, 글자 #1F1F1F), 공식 컬러 G 로고(signin-assets.zip에서 버튼 테두리만 뺌).
 *   문구는 현지화 허용 → "Google 계정으로 로그인". 가이드 글꼴은 Google Sans인데 서비스 글꼴(IBM Plex Sans KR)을 씀 [ ]
 */
const BUTTON: Record<Provider, { label: string; icon: string }> = {
  KAKAO: { label: '카카오 로그인', icon: '/brand/kakao-symbol.svg' },
  GOOGLE: { label: 'Google 계정으로 로그인', icon: '/brand/google-g.svg' },
}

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
            className={`social-btn social-btn--${provider.toLowerCase()}`}
            onClick={() => login(provider)}
            disabled={pending !== null}
            aria-label={pending === provider ? `${PROVIDER_NAME[provider]} 로그인 화면으로 이동하는 중` : undefined}
          >
            <img
              src={BUTTON[provider].icon}
              alt=""
              width={18}
              height={18}
              // 그림을 못 불러와도 깨진 그림 표시 대신 글자만 보이게
              onError={(event) => {
                event.currentTarget.style.visibility = 'hidden'
              }}
            />
            <span>{pending === provider ? '이동하는 중…' : BUTTON[provider].label}</span>
          </button>
        ))}
      </div>
    </AuthPage>
  )
}
