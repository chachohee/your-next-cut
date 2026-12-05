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
