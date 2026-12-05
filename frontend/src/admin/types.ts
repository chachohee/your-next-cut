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
