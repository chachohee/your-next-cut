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
}

export type EpisodeSummary = {
  id: number
  episodeNo: number
  title: string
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

export type DialogueLine = {
  speaker?: string | null
  text: string
}

export type Choice = {
  id: number
  key: string
  label: string
}

export type Ending = {
  code: string
  title: string
  /** 추리물 판정. 정답이 없는 장르는 null */
  result?: 'CORRECT' | 'PARTIAL' | 'WRONG' | null
  /** 이 방문자가 처음 본 엔딩인지 */
  isNew: boolean
  /** 끝까지 플레이한 사람 중 이 엔딩에 도달한 비율 */
  reachedPercent: number
}

export type Scene = {
  id: number
  code: string
  mediaUrl?: string | null
  mediaType?: 'IMAGE' | 'VIDEO' | null
  dialogue: DialogueLine[]
  choices: Choice[]
  ending?: Ending | null
}

export type PlayResponse = {
  sessionId: number
  scene: Scene
  progress: { choicesMade: number; totalChoices: number }
}
