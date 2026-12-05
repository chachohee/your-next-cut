import { fetchStories } from './catalog'
import { api } from './client'
import type { EndingCollection, StorySummary } from './types'

export const fetchMyEndings = (storyId: number) =>
  api<EndingCollection>(`/me/endings?storyId=${storyId}`, { visitor: true })

export type StoryEndings = { story: StorySummary; collection: EndingCollection }

/**
 * 공개된 작품마다 내 엔딩 도감. 1차 출시는 작품 2편이라 작품마다 한 번씩 부름.
 * 작품이 늘면 전체를 한 번에 주는 API로 바꿈
 */
export async function fetchAllMyEndings(): Promise<StoryEndings[]> {
  const stories = await fetchStories()
  const collections = await Promise.all(stories.map((s) => fetchMyEndings(s.id)))
  return stories.map((story, i) => ({ story, collection: collections[i] }))
}
