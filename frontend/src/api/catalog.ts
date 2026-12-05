import { api } from './client'
import type { Genre, StoryDetail, StorySummary } from './types'

// 장르는 거의 바뀌지 않아서 화면을 옮겨 다녀도 한 번만 받음 (실패하면 다음에 다시)
let genresCache: Promise<Genre[]> | null = null

export function fetchGenres(): Promise<Genre[]> {
  genresCache ??= api<Genre[]>('/genres').catch((error: unknown) => {
    genresCache = null
    throw error
  })
  return genresCache
}

export const fetchStories = (genre?: string) =>
  api<StorySummary[]>(genre ? `/stories?genre=${encodeURIComponent(genre)}` : '/stories')

/** 방문자 헤더를 보내면 회차별 내가 본 엔딩 수(myEndingCount)가 같이 옴 */
export const fetchStory = (storyId: string) =>
  api<StoryDetail>(`/stories/${encodeURIComponent(storyId)}`, { visitor: true })
