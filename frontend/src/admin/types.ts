import type { LineEffect } from '../api/types'
import type { PointSummary } from '../api/points'
/** HIDDEN은 작품만 (공개했다가 사용자 화면에서 내린 상태) */
export type PublishStatus = 'DRAFT' | 'PUBLISHED' | 'HIDDEN'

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
  /** 홈 대표 (맨 위 큰 카드) */
  featured: boolean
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
export type AdminPermission = 'STORY_EDIT' | 'EPISODE_PUBLISH' | 'GENRE_MANAGE' | 'METRICS_VIEW' | 'MEMBER_VIEW' | 'PUSH_SEND'

export const PERMISSIONS: { value: AdminPermission; label: string }[] = [
  { value: 'STORY_EDIT', label: '작품 편집' },
  { value: 'EPISODE_PUBLISH', label: '회차 공개' },
  { value: 'GENRE_MANAGE', label: '장르 관리' },
  { value: 'METRICS_VIEW', label: '운영 지표' },
  { value: 'MEMBER_VIEW', label: '회원 조회' },
  { value: 'PUSH_SEND', label: '알림 보내기' },
]

/** 관리자 회원 조회 (api.md 4.0-5). 로그인 식별자는 내보내지 않음 */
export type AdminMember = {
  id: number
  provider: 'KAKAO' | 'GOOGLE'
  joinedAt: string
  lastLoginAt: string
  agreements: { terms: string; privacy: string; age: string }
  points: PointSummary
  /** 최근 30일치 (최신순). reward는 그날 받은 포인트 */
  attendance: { date: string; streak: number; reward: number }[]
}

/** 관리자가 보내는 알림 종류 (출석 리마인더는 자동이라 없음, api.md 4.0-6) */
export type PushBroadcastKind = 'NEW_STORY' | 'NOTICE'

export type PushPreview = { title: string; body: string; targets: number; quietHours: boolean }

export type PushResult = { targets: number; sent: number; gone: number; failed: number }

export type PushBroadcast = PushResult & {
  id: number
  kind: PushBroadcastKind | 'ATTENDANCE'
  title: string
  body: string
  url: string
  sentBy: string
  createdAt: string
}

export type AdminMe = {
  username: string
  root: boolean
  /** 루트는 전부 */
  permissions: AdminPermission[]
  /** 임시 비밀번호로 로그인함: 비밀번호를 바꾸기 전에는 다른 API가 403 */
  passwordChangeRequired: boolean
  twoFactorEnabled: boolean
}

/** 2단계 인증을 켜는 중에 한 번 받음. secret은 QR을 못 찍을 때 직접 넣는 글자 */
export type TwoFactorSetup = { secret: string; otpauthUri: string }

export type AdminAccount = {
  id: number
  username: string
  enabled: boolean
  permissions: AdminPermission[]
  passwordChangeRequired: boolean
  twoFactorEnabled: boolean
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

// ---------- 그래프 에디터 (api.md 4.1, 4.2) ----------
export type EndingResult = 'CORRECT' | 'PARTIAL' | 'WRONG'

/** mediaKey: 이 줄부터 바꿔 보여줄 그림 (mediaUrl은 응답에만, 미리보기용) */
export type DialogueLine = {
  speaker: string | null
  text: string
  mediaKey?: string | null
  mediaUrl?: string | null
  /** 이 줄의 음성 (scenes/….m4a|mp3) */
  audioKey?: string | null
  audioUrl?: string | null
  effect?: LineEffect | null
}

export type GraphScene = {
  id: number
  code: string
  summary: string | null
  dialogue: DialogueLine[]
  mediaKey: string | null
  mediaUrl: string | null
  mediaType: 'IMAGE' | 'VIDEO' | null
  nextSceneId: number | null
  isEnding: boolean
  endingTitle: string | null
  endingHint: string | null
  endingResult: EndingResult | null
  isHiddenEnding: boolean
  /** 회차 결말(다음 화에 계속). false면 최종 엔딩 (P-22) */
  isEpisodeEnd: boolean
  /** 조사 장면 단서 (investigation.md). 좌표는 그림 기준 % */
  hotspots: GraphHotspot[]
  /** 자물쇠. 관리자에게만 정답까지 옴 */
  lock: GraphLock | null
}

export type GraphHotspot = {
  label: string
  x: number
  y: number
  width: number
  height: number
  mediaKey: string | null
  mediaUrl: string | null
  text: string | null
}

export type GraphLock = {
  answerType: 'DIGITS' | 'TEXT'
  answer: string
  prompt: string
  x: number
  y: number
  width: number
  height: number
  hints: string[]
}

/** 조사 장면 저장 (api.md 4.1-1): 단서 목록과 자물쇠를 통째로 */
export type InvestigationRequest = {
  hotspots: Omit<GraphHotspot, 'mediaUrl'>[]
  lock: GraphLock | null
}

export type GraphChoice = {
  id: number
  fromSceneId: number
  toSceneId: number
  choiceKey: string
  label: string
  sortOrder: number
}

export type EpisodeGraph = {
  episodeId: number
  storyId: number
  storyTitle: string
  episodeNo: number
  title: string
  status: PublishStatus
  startSceneId: number | null
  scenes: GraphScene[]
  choices: GraphChoice[]
}

/** 장면 추가·수정: 화면 값을 통째로 */
export type SceneRequest = {
  code: string
  summary: string | null
  dialogue: DialogueLine[]
  mediaKey: string | null
  nextSceneId: number | null
  ending: { title: string; hint: string | null; result: EndingResult | null; hidden: boolean; episodeEnd: boolean } | null
}

export type ValidationRule =
  | 'ALL_REACHABLE'
  | 'ALL_PATHS_END'
  | 'CHOICE_COUNT_EQUAL'
  | 'MEDIA_PRESENT'
  // 조사 장면이 있는 회차에만 (investigation.md 8장)
  | 'LOCK_HAS_NEXT'
  | 'HOTSPOT_IN_SAFE_AREA'
  | 'LOCK_HAS_HINT'
  // 2화부터 (P-22)
  | 'ENTRIES_CONNECTED'

export type GraphValidation = {
  valid: boolean
  checks: { rule: ValidationRule; passed: boolean; detail: string }[]
}

/** 다음 화 시작 장면 연결 (api.md 4.1-2). 1화는 prevEpisode가 null */
export type EpisodeEntries = {
  prevEpisode: { id: number; episodeNo: number; title: string; status: 'DRAFT' | 'PUBLISHED' } | null
  endings: { sceneId: number; code: string; title: string | null; startSceneId: number | null }[]
}
