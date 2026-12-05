/**
 * 익명 방문자 UUID (api.md 3.1)
 * - 처음 접속하면 POST /api/visitors로 발급받아 localStorage에 저장
 * - 쿠키가 아니라 헤더(X-Visitor-Id)로 보냄: 다른 사이트가 보낸 요청에 자동으로 붙지 않음
 */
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
