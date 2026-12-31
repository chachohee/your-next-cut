import { api, ApiError } from '../api/client'
import type {
  EpisodeEntries,
  AdminAccount,
  AdminEpisodeItem,
  AdminGenre,
  AdminMe,
  AdminMember,
  AdminPermission,
  AdminStoryDetail,
  AdminStorySummary,
  AuditLogPage,
  PushBroadcast,
  PushBroadcastKind,
  PushPreview,
  PushResult,
  EpisodeGraph,
  GraphChoice,
  GraphScene,
  GraphValidation,
  InvestigationRequest,
  SceneRequest,
  StoryRequest,
  TwoFactorSetup,
} from './types'

/**
 * 관리자 API (api.md 4장): 세션 쿠키 + CSRF 토큰.
 * 토큰은 쿠키가 아니라 GET /admin/csrf 응답 본문으로 받아 메모리에만 둠 (새로고침하면 다시 받음)
 */
type CsrfToken = { headerName: string; token: string }

let csrfCache: Promise<CsrfToken> | null = null

function csrfToken(): Promise<CsrfToken> {
  csrfCache ??= api<CsrfToken>('/admin/csrf').catch((error: unknown) => {
    csrfCache = null
    throw error
  })
  return csrfCache
}

/** 로그인이 풀렸을 때(세션 만료) 할 일. 관리자 화면 틀이 로그인 화면으로 보내도록 등록 */
let onUnauthorized: (() => void) | null = null
export const setUnauthorizedHandler = (handler: (() => void) | null) => {
  onUnauthorized = handler
}

type Method = 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'

async function send<T>(method: Method, path: string, body?: unknown): Promise<T> {
  const headers = method === 'GET' ? undefined : await csrfToken().then((t) => ({ [t.headerName]: t.token }))
  return api<T>(`/admin${path}`, { method, body, headers })
}

const isApiError = (error: unknown, code: string) => error instanceof ApiError && error.code === code

/** CSRF 토큰이 틀리면 한 번만 다시 받아 재시도. 로그인이 풀렸으면(재시도 결과 포함) 로그인 화면으로 */
async function adminApi<T>(method: Method, path: string, body?: unknown): Promise<T> {
  try {
    try {
      return await send<T>(method, path, body)
    } catch (error) {
      if (!isApiError(error, 'CSRF_TOKEN_INVALID')) throw error
      csrfCache = null // 세션이 새로 만들어지면(만료 등) 토큰도 바뀜
      return await send<T>(method, path, body)
    }
  } catch (error) {
    if (isApiError(error, 'ADMIN_UNAUTHORIZED')) onUnauthorized?.()
    throw error
  }
}

// ---------- 로그인 ----------
export const fetchMe = () => adminApi<AdminMe>('GET', '/me')

/** 다른 곳의 로그인은 끊기고 지금 세션은 유지 */
export const changeMyPassword = (currentPassword: string, newPassword: string) =>
  adminApi<void>('PUT', '/me/password', { currentPassword, newPassword })

/** @returns true면 비밀번호는 맞았고 2단계 인증이 남음 → loginTwoFactor */
export async function login(username: string, password: string): Promise<boolean> {
  csrfCache = null // 로그인 전 세션의 토큰
  const result = await send<{ twoFactorRequired: boolean } | undefined>('POST', '/login', { username, password })
  if (result?.twoFactorRequired) return true
  csrfCache = null // 로그인하면 서버가 토큰을 새로 만듦
  return false
}

export async function loginTwoFactor(oneTimeCode: string) {
  await send<void>('POST', '/login/2fa', { oneTimeCode })
  csrfCache = null
}

// ---------- 2단계 인증 (4.0-7) ----------
export const setupTwoFactor = (password: string) => adminApi<TwoFactorSetup>('POST', '/me/2fa/setup', { password })
export const enableTwoFactor = (oneTimeCode: string) =>
  adminApi<{ recoveryCodes: string[] }>('POST', '/me/2fa/enable', { oneTimeCode })
export const disableTwoFactor = (password: string, oneTimeCode: string) =>
  adminApi<void>('POST', '/me/2fa/disable', { password, oneTimeCode })
export const resetAccountTwoFactor = (id: number) => adminApi<void>('POST', `/accounts/${id}/2fa-reset`)

export async function logout() {
  try {
    await send<void>('POST', '/logout')
  } finally {
    csrfCache = null
  }
}

// ---------- 장르 (4.0-1) ----------
export const fetchAdminGenres = () => adminApi<AdminGenre[]>('GET', '/genres')
export const createGenre = (body: { code: string; name: string; sortOrder: number }) =>
  adminApi<AdminGenre>('POST', '/genres', body)
export const updateGenre = (id: number, body: { name: string; sortOrder: number }) =>
  adminApi<void>('PATCH', `/genres/${id}`, body)
export const deleteGenre = (id: number) => adminApi<void>('DELETE', `/genres/${id}`)

// ---------- 작품·회차 (4.0-2) ----------
export const fetchAdminStories = () => adminApi<AdminStorySummary[]>('GET', '/stories')
export const fetchAdminStory = (id: string) => adminApi<AdminStoryDetail>('GET', `/stories/${encodeURIComponent(id)}`)
export const createStory = (body: StoryRequest) => adminApi<AdminStoryDetail>('POST', '/stories', body)
export const updateStory = (id: number, body: StoryRequest) => adminApi<void>('PATCH', `/stories/${id}`, body)
export const createEpisode = (storyId: number, title: string) =>
  adminApi<AdminEpisodeItem>('POST', `/stories/${storyId}/episodes`, { title })
export const updateEpisode = (id: number, title: string) => adminApi<void>('PATCH', `/episodes/${id}`, { title })
export const hideStory = (id: number) => adminApi<void>('POST', `/stories/${id}/hide`)
export const showStory = (id: number) => adminApi<void>('POST', `/stories/${id}/show`)
export const featureStory = (id: number) => adminApi<void>('POST', `/stories/${id}/feature`)
export const unfeatureStory = (id: number) => adminApi<void>('POST', `/stories/${id}/unfeature`)

// ---------- 그래프 에디터 (4.1, 4.2) ----------
export const fetchGraph = (episodeId: string) =>
  adminApi<EpisodeGraph>('GET', `/episodes/${encodeURIComponent(episodeId)}/graph`)
export const fetchValidation = (episodeId: number) => adminApi<GraphValidation>('GET', `/episodes/${episodeId}/validation`)
export const publishEpisode = (episodeId: number) => adminApi<void>('POST', `/episodes/${episodeId}/publish`)
export const fetchEpisodeEntries = (episodeId: number) =>
  adminApi<EpisodeEntries>('GET', `/episodes/${episodeId}/entries`)
export const replaceEpisodeEntries = (
  episodeId: number,
  body: { entries: { prevEndSceneId: number; startSceneId: number }[] },
) => adminApi<void>('PUT', `/episodes/${episodeId}/entries`, body)
export const changeStartScene = (episodeId: number, sceneId: number) =>
  adminApi<void>('PUT', `/episodes/${episodeId}/start-scene`, { sceneId })
export const createScene = (episodeId: number, body: SceneRequest) =>
  adminApi<GraphScene>('POST', `/episodes/${episodeId}/scenes`, body)
export const updateScene = (id: number, body: SceneRequest) => adminApi<void>('PATCH', `/scenes/${id}`, body)
export const deleteScene = (id: number) => adminApi<void>('DELETE', `/scenes/${id}`)
export const updateInvestigation = (id: number, body: InvestigationRequest) =>
  adminApi<void>('PUT', `/scenes/${id}/investigation`, body)
export const createChoice = (sceneId: number, toSceneId: number, label: string) =>
  adminApi<GraphChoice>('POST', `/scenes/${sceneId}/choices`, { toSceneId, label })
export const updateChoice = (id: number, toSceneId: number, label: string) =>
  adminApi<void>('PATCH', `/choices/${id}`, { toSceneId, label })
export const deleteChoice = (id: number) => adminApi<void>('DELETE', `/choices/${id}`)
export const reorderChoices = (sceneId: number, choiceIds: number[]) =>
  adminApi<void>('PUT', `/scenes/${sceneId}/choice-order`, { choiceIds })

// ---------- 미디어 업로드 (4.3) ----------
export type MediaPurpose = 'SCENE' | 'COVER'

/**
 * 서버에서 업로드 URL을 받아 브라우저가 저장소(R2·S3)에 직접 올림. 파일이 API 서버를 거치지 않음.
 * 서명에 형식·크기가 들어 있어서 Content-Type은 요청 때 보낸 값 그대로, 크기는 브라우저가 파일 크기로 보냄
 * @returns 장면·작품을 저장할 때 보낼 mediaKey
 */
export async function uploadMedia(purpose: MediaPurpose, file: File): Promise<string> {
  const { uploadUrl, mediaKey } = await adminApi<{ uploadUrl: string; mediaKey: string; expiresIn: number }>(
    'POST',
    '/media/presigned-url',
    { purpose, contentType: file.type, size: file.size },
  )
  // 저장소로 바로 보내는 요청이라 관리자 쿠키·CSRF 헤더를 붙이지 않음
  const response = await fetch(uploadUrl, { method: 'PUT', headers: { 'Content-Type': file.type }, body: file })
  if (!response.ok) throw new Error(`upload failed: ${response.status}`)
  return mediaKey
}

// ---------- 관리자 계정·수정 이력 (4.0-3, 4.0-4, 루트 전용) ----------
export const fetchAccounts = () => adminApi<AdminAccount[]>('GET', '/accounts')
/** 임시 비밀번호는 이 응답에만 (다시 볼 수 없음) */
export const createAccount = (username: string, permissions: AdminPermission[]) =>
  adminApi<{ account: AdminAccount; temporaryPassword: string }>('POST', '/accounts', { username, permissions })
export const changeAccountEnabled = (id: number, enabled: boolean) =>
  adminApi<void>('PATCH', `/accounts/${id}`, { enabled })
export const changeAccountPermissions = (id: number, permissions: AdminPermission[]) =>
  adminApi<void>('PUT', `/accounts/${id}/permissions`, { permissions })
export const resetAccountPassword = (id: number) =>
  adminApi<{ temporaryPassword: string }>('POST', `/accounts/${id}/password-reset`)

/** 회원 조회 (api.md 4.0-5). 조회도 수정 이력에 남음 */
export const fetchMember = (id: number) => adminApi<AdminMember>('GET', `/members/${id}`)

/** 알림 보내기 (api.md 4.0-6) */
export const previewPush = (kind: PushBroadcastKind, text: string, url: string) =>
  adminApi<PushPreview>('POST', '/push/preview', { kind, text, url })
export const sendPush = (kind: PushBroadcastKind, text: string, url: string) =>
  adminApi<PushResult>('POST', '/push/broadcasts', { kind, text, url })
export const fetchPushBroadcasts = () => adminApi<PushBroadcast[]>('GET', '/push/broadcasts')

export function fetchAuditLogs(actor: string, beforeId: number | null) {
  const params = new URLSearchParams({ size: '50' })
  if (actor) params.set('actor', actor)
  if (beforeId !== null) params.set('beforeId', String(beforeId))
  return adminApi<AuditLogPage>('GET', `/audit-logs?${params}`)
}

/** 화면에 보여줄 에러 문구. 서버 detail은 필드별 이유가 들어 있어 그대로 씀 (api.md 1장) */
export function errorMessage(error: unknown, fallback = '저장하지 못했어요. 잠시 뒤 다시 시도해 주세요.') {
  if (error instanceof ApiError && error.status < 500 && error.message) return error.message
  return fallback
}
