// 서버 응답 타입 (api.md 3장). 서버 record와 필드 이름을 맞춤

export type Genre = {
  code: string
  name: string
  storyCount: number
}

export type StorySummary = {
  id: number
  title: string
  logline: string
  thumbnailUrl?: string | null
  primaryGenre: string
  genres: string[]
  episodeCount: number
  choiceCount: number
  endingCount: number
  /** 관리자가 고른 홈 대표 (목록 맨 앞, 큰 카드) */
  featured: boolean
  /** 첫 회차 공개 7일 안 */
  isNew: boolean
  /** 최근 7일 플레이한 사람 수 상위 2개 */
  hot: boolean
}

export type EpisodeSummary = {
  id: number
  episodeNo: number
  title: string
  /** 무료 회차인지 (1~2화). 유료 회차는 포인트로 연 회원만 시작할 수 있음 */
  free: boolean
  /** 여는 데 드는 포인트. 무료 회차는 null */
  pointPrice?: number | null
  /** 내가 이미 연 유료 회차인지 */
  purchased: boolean
  choiceCount: number
  endingCount: number
  /** 내가 본 엔딩 수 (같은 엔딩 여러 번은 1개). 방문자 헤더가 없으면 null */
  myEndingCount?: number | null
}

export type StoryDetail = {
  id: number
  title: string
  logline: string
  coverUrl?: string | null
  primaryGenre: string
  genres: string[]
  episodes: EpisodeSummary[]
}

export type CurrentSession = {
  sessionId: number
  currentSceneCode: string
  choicesMade: number
}

/**
 * 대사 카드 대신 보여줄 연출. CUT 그림만(text는 대체 텍스트) / ALERT 메시지 알림(speaker가 보낸 사람) /
 * STAMP 큰 글자 / TITLE 제목 화면(text는 부제) / SEARCH 검색창에 입력
 */
export type LineEffect = 'CUT' | 'ALERT' | 'STAMP' | 'TITLE' | 'SEARCH'

export type DialogueLine = {
  speaker?: string | null
  text: string
  /** 이 줄부터 바꿔 보여줄 그림. 없으면 앞 줄의 그림, 앞에도 없으면 장면 그림 */
  mediaUrl?: string | null
  /** 이 줄의 음성. 사용자가 소리를 켰을 때만 재생 */
  audioUrl?: string | null
  /** 없으면 보통 대사 카드 */
  effect?: LineEffect | null
}

export type Choice = {
  id: number
  key: string
  label: string
}

export type Ending = {
  code: string
  /** 회차의 엔딩 중 몇 번째인지 (엔딩 도감과 같은 순서) */
  endingNo: number
  /** 회차의 엔딩 수 */
  totalEndings: number
  title: string
  /** 추리물 판정. 정답이 없는 장르는 null */
  result?: 'CORRECT' | 'PARTIAL' | 'WRONG' | null
  /** 이 방문자가 처음 본 엔딩인지 */
  isNew: boolean
  /** 끝까지 플레이한 사람 중 이 엔딩에 도달한 비율 */
  reachedPercent: number
  /** 회차 결말(다음 화에 계속)인지. false면 최종 엔딩 (엔딩 도감에는 최종 엔딩만) */
  episodeEnd: boolean
  /** 회차 결말이고 다음 화가 공개돼 있으면 그 회차. null이면 다음 화 준비 중 */
  nextEpisode?: { id: number; episodeNo: number; free: boolean; pointPrice?: number | null; purchased: boolean } | null
}

export type Scene = {
  id: number
  code: string
  /** 장면 한 줄 요약. 장면 이미지의 대체 텍스트 */
  summary?: string | null
  mediaUrl?: string | null
  mediaType?: 'IMAGE' | 'VIDEO' | null
  dialogue: DialogueLine[]
  choices: Choice[]
  ending?: Ending | null
  /** 조사 장면이면 단서·자물쇠 (investigation.md). 정답은 오지 않음 → POST /sessions/{id}/unlock */
  investigation?: Investigation | null
}

/** 그림 기준 % (0~100, 왼쪽 위 기준) */
export type Area = { x: number; y: number; width: number; height: number }

export type Hotspot = Area & {
  /** 장면 안 순서(1부터). 단서 수첩이 찾은 단서를 이 번호로 기억함 */
  no: number
  label: string
  mediaUrl?: string | null
  text?: string | null
}

export type SceneLock = Area & {
  prompt: string
  answerType: 'DIGITS' | 'TEXT'
  answerLength: number
  hints: string[]
}

export type Investigation = { hotspots: Hotspot[]; lock?: SceneLock | null }

/** 맞으면 다음 장면(PlayResponse와 같은 필드), 틀리면 correct만 */
export type UnlockResponse = { correct: true; sessionId: number; scene: Scene; progress: Progress } | { correct: false }

export type Progress = { choicesMade: number; totalChoices: number }

/** 플레이 중인 작품 정보: 테마 색, 나가기 링크, 상단 표시 */
export type PlayEpisode = {
  episodeId: number
  storyId: number
  storyTitle: string
  primaryGenre: string
  episodeNo: number
}

export type PlayResponse = {
  sessionId: number
  episode: PlayEpisode
  scene: Scene
  progress: Progress
}

export type ChoiceResultOption = {
  choiceId: number
  label: string
  percent: number
  mine: boolean
}

export type ChooseResponse = {
  /** 선택 비율. 1분마다 집계 + 방금 고른 내 선택 1표 */
  result: { totalPicks: number; options: ChoiceResultOption[] }
  /** 지나온 장면 코드 */
  path: string[]
  nextScene: Scene
  progress: Progress
}

export type EndingEntry = {
  episodeNo: number
  code: string
  found: boolean
  /** 본 엔딩만 옴 (못 본 엔딩의 제목·썸네일·판정은 서버가 보내지 않음) */
  title?: string
  thumbnailUrl?: string
  result?: 'CORRECT' | 'PARTIAL' | 'WRONG'
  /** 못 본 엔딩만 옴 */
  hint?: string
  hidden: boolean
  reachedPercent: number
}

export type EndingCollection = {
  storyId: number
  found: number
  total: number
  /** 엔딩에 도달한 세션 수 */
  totalPlays: number
  endings: EndingEntry[]
}
