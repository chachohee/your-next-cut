/**
 * 익명 방문자 UUID (api.md 3.1)
 * - 처음 접속하면 POST /api/visitors로 발급받아 localStorage에 저장
 * - 쿠키가 아니라 헤더(X-Visitor-Id)로 보냄: 다른 사이트가 보낸 요청에 자동으로 붙지 않음
 */
// client.ts도 이 파일을 import함(순환). ApiError는 함수 안에서만 쓰므로 모듈을 읽는 순서와 상관없음
import { ApiError } from './client'
import { clearCaseNotes } from './caseNotes'

const STORAGE_KEY = 'ync.visitorId'
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

let pending: Promise<string> | null = null

function readStored(): string | null {
  const value = localStorage.getItem(STORAGE_KEY)
  return value && UUID.test(value) ? value : null
}

/** 첫 유입 경로. 인스타 프로필 링크의 UTM (F-08) */
export function readUtm(search: string = window.location.search) {
  const params = new URLSearchParams(search)
  const pick = (key: string) => params.get(key)?.slice(0, 100) || undefined
  return {
    utmSource: pick('utm_source'),
    utmMedium: pick('utm_medium'),
    utmCampaign: pick('utm_campaign'),
  }
}

async function issue(): Promise<string> {
  const response = await fetch('/api/visitors', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify(readUtm()),
  })
  if (!response.ok) throw new Error(`방문자 발급 실패 (${response.status})`)
  const { visitorId } = (await response.json()) as { visitorId: string }
  localStorage.setItem(STORAGE_KEY, visitorId)
  return visitorId
}

/** 저장된 ID가 있으면 그대로, 없으면 발급. 동시에 여러 번 불려도 발급은 한 번만 */
export function ensureVisitor(): Promise<string> {
  const stored = readStored()
  if (stored) return Promise.resolve(stored)
  pending ??= issue().finally(() => {
    pending = null
  })
  return pending
}

export function clearVisitorId() {
  localStorage.removeItem(STORAGE_KEY)
}

/**
 * 저장된 ID가 아직 sent일 때만 지움. 요청을 보낸 사이에 ID가 바뀌었으면(다른 탭에서 로그인해 대표 방문자로 바뀜) 그대로 둠:
 * 로그인할 때 서버가 옛 기기 방문자를 지우므로, 그 ID로 이미 보낸 요청은 401을 받음. 그때 무조건 지우면 방금 저장한
 * 회원 ID까지 지워 새 익명 방문자가 생김 (MergeConcurrencyTest에서 옛 ID의 선택 요청이 401로 끝나는 것을 보고 찾음)
 */
export function clearVisitorIdIf(sent: string) {
  if (localStorage.getItem(STORAGE_KEY) === sent) clearVisitorId()
}

/** 로그인·가입하면 회원의 대표 방문자 UUID로 바꿈 (api.md 3.13·3.14). 이후 요청은 이 ID로 기록을 읽고 씀 */
export function setVisitorId(visitorId: string) {
  if (!UUID.test(visitorId)) throw new Error('방문자 ID 형식이 아님')
  localStorage.setItem(STORAGE_KEY, visitorId)
}

/**
 * 내 기록 지우기 (api.md 3.11): 서버 기록을 지우고 이 브라우저의 방문자 ID도 지움.
 * api()를 쓰지 않음: api()는 401이면 새 방문자를 발급받아 다시 보내므로, 방금 만든 빈 방문자를 지우게 됨.
 * 401(서버에 이미 없음)도 지울 게 없다는 뜻이라 성공으로 봄
 */
export async function eraseMyRecords(): Promise<void> {
  const visitorId = readStored()
  if (visitorId) {
    const response = await fetch('/api/me', {
      method: 'DELETE',
      headers: { Accept: 'application/json', 'X-Visitor-Id': visitorId },
    })
    if (!response.ok && response.status !== 401) {
      // 503 SOCIAL_UNLINK_FAILED(카카오 연결을 못 끊음)는 화면에서 따로 안내하므로 code를 살려 던짐
      const problem = (await response.json().catch(() => ({}))) as { code?: string; detail?: string }
      throw new ApiError(response.status, problem.code ?? 'UNKNOWN', problem.detail ?? `기록 지우기 실패 (${response.status})`)
    }
  }
  clearVisitorId()
  clearCaseNotes()
}
