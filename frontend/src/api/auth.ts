/**
 * 회원 로그인 (api.md 3.12~3.15). 회원 1명 = 대표 방문자 UUID 1개:
 * 로그인하면 이 기기의 방문자 UUID를 대표 UUID로 바꾸고, 서버는 이 기기의 익명 기록을 대표 UUID로 옮김.
 * 로그인 뒤에도 플레이·도감은 지금처럼 X-Visitor-Id만으로 읽음. 로그아웃 = 이 기기에서 대표 UUID를 지움
 */
import { api, ApiError } from './client'
import { clearVisitorId, setVisitorId } from './visitor'

export type Provider = 'KAKAO' | 'GOOGLE'

// 구글은 브랜드 가이드에 맞춰 영문 Google로 씀 (security.md 8번, 로그인 버튼 가이드)
export const PROVIDER_NAME: Record<Provider, string> = { KAKAO: '카카오', GOOGLE: 'Google' }

export type LoginResult = { visitorId: string; newMember: boolean; mergedSessions: number }

/** 3.15 내 계정. 회원이 아니면 linked=false이고 나머지는 null */
export type Account = {
  linked: boolean
  /** 문의할 때 알려 주는 회원번호 (관리자가 회원을 찾는 값) */
  memberId: number | null
  provider: Provider | null
  joinedAt: string | null
  lastLoginAt: string | null
  agreements: { terms: string; privacy: string; age: string } | null
}

const RETURN_KEY = 'ync.loginReturn'

/** 3.12 로그인 시작: 끝나고 돌아갈 화면을 적어 두고 카카오·구글 로그인 화면으로 이동 */
export async function startLogin(provider: Provider, returnTo: string) {
  sessionStorage.setItem(RETURN_KEY, returnTo.startsWith('/') && !returnTo.startsWith('//') ? returnTo : '/')
  const { authorizationUrl } = await api<{ authorizationUrl: string }>(`/auth/login/${provider.toLowerCase()}`, {
    method: 'POST',
    visitor: true,
  })
  window.location.assign(authorizationUrl)
}

/** 로그인 전에 보던 화면 (한 번 읽으면 지움) */
export function takeReturnPath(): string {
  const path = sessionStorage.getItem(RETURN_KEY) ?? '/'
  sessionStorage.removeItem(RETURN_KEY)
  return path
}

/**
 * 3.13 로그인 결과를 받아 대표 방문자로 바꿈. 방문자 헤더 없이 보냄:
 * 이 기기 방문자는 기록을 옮긴 뒤 지워져서, 헤더를 붙이면 api()가 401을 보고 새 방문자를 발급해 버림
 */
export async function completeLogin(): Promise<LoginResult> {
  const result = await api<LoginResult>('/auth/result')
  setVisitorId(result.visitorId)
  return result
}

/** 3.14 가입 동의 화면: 어떤 수단으로 가입하는지. 가입 대기 정보가 없으면(만료) null */
export async function fetchPendingSignup(): Promise<Provider | null> {
  try {
    return (await api<{ provider: Provider }>('/auth/signup')).provider
  } catch (error) {
    if (error instanceof ApiError && error.code === 'LOGIN_NOT_PENDING') return null
    throw error
  }
}

/** 3.14 가입: 필수 동의 3개 */
export async function signUp(): Promise<LoginResult> {
  const result = await api<LoginResult>('/auth/signup', {
    method: 'POST',
    visitor: true,
    body: { agreeTerms: true, agreePrivacy: true, over14: true },
  })
  setVisitorId(result.visitorId)
  return result
}

/** 3.15 이 기기가 회원으로 로그인돼 있는지와 내 계정 화면 값 */
export function fetchAccount(): Promise<Account> {
  return api<Account>('/me/account', { visitor: true })
}

/** 로그아웃: 이 기기에서 대표 UUID를 지움. 다음 요청 때 새 익명 방문자를 받음 (서버 기록은 그대로) */
export function logout() {
  clearVisitorId()
}
