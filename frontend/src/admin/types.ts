export type PublishStatus = 'DRAFT' | 'PUBLISHED'

export type AdminGenre = {
  id: number
  code: string
  name: string
  sortOrder: number
  /** DRAFT 작품까지 셈. 0이어야 삭제 가능 */
  storyCount: number
}

export type AdminStorySummary = {
  id: number
  title: string
  status: PublishStatus
  primaryGenreCode: string
  genreCodes: string[]
  episodeCount: number
  publishedEpisodeCount: number
  updatedAt: string
}

export type AdminEpisodeItem = {
  id: number
  episodeNo: number
  title: string
  status: PublishStatus
  publishedAt: string | null
}

export type AdminStoryDetail = {
  id: number
  title: string
  logline: string
  coverKey: string | null
  coverUrl: string | null
  status: PublishStatus
  primaryGenreCode: string
  genreCodes: string[]
  episodes: AdminEpisodeItem[]
}

/** 작품 생성·수정 본문 (화면 값을 통째로 보냄) */
export type StoryRequest = {
  title: string
  logline: string
  primaryGenreCode: string
  genreCodes: string[]
  coverKey: string | null
}

/** 루트가 주고 회수하는 권한 (api.md 4.0-3) */
export type AdminPermission = 'STORY_EDIT' | 'EPISODE_PUBLISH' | 'GENRE_MANAGE' | 'METRICS_VIEW'

export const PERMISSIONS: { value: AdminPermission; label: string }[] = [
  { value: 'STORY_EDIT', label: '작품 편집' },
  { value: 'EPISODE_PUBLISH', label: '회차 공개' },
  { value: 'GENRE_MANAGE', label: '장르 관리' },
  { value: 'METRICS_VIEW', label: '운영 지표' },
]

export type AdminMe = {
  username: string
  root: boolean
  /** 루트는 전부 */
  permissions: AdminPermission[]
  /** 임시 비밀번호로 로그인함: 비밀번호를 바꾸기 전에는 다른 API가 403 */
  passwordChangeRequired: boolean
}

export type AdminAccount = {
  id: number
  username: string
  enabled: boolean
  permissions: AdminPermission[]
  passwordChangeRequired: boolean
  lastLoginAt: string | null
  createdAt: string
}

export type AuditLogEntry = {
  id: number
  actor: string
  root: boolean
  method: string
  path: string
  status: number
  requestBody: unknown
  ip: string | null
  createdAt: string
}

export type AuditLogPage = { items: AuditLogEntry[]; nextBeforeId: number | null }
