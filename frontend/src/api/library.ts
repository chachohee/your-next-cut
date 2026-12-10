/**
 * 내 보관함 (api.md 3.16·3.17): 나중에 볼 작품, 내 플레이 목록.
 * 방문자에 묶여 있어서 로그인하지 않아도 쓰고, 로그인하면 계정(대표 방문자)으로 합쳐짐
 */
import { api } from './client'

export type Bookmark = {
  storyId: number
  title: string
  logline: string
  thumbnailUrl: string | null
  primaryGenre: string
  bookmarkedAt: string
}

export type PlayHistory = {
  sessionId: number
  storyId: number
  storyTitle: string
  thumbnailUrl: string | null
  primaryGenre: string
  episodeId: number
  episodeNo: number
  episodeTitle: string
  finished: boolean
  endingTitle: string | null
  foundEndings: number
  endingCount: number
  lastPlayedAt: string
}

export const fetchBookmarks = () => api<Bookmark[]>('/me/bookmarks', { visitor: true })

export const fetchBookmarked = async (storyId: number) =>
  (await api<{ bookmarked: boolean }>(`/me/bookmarks/${storyId}`, { visitor: true })).bookmarked

/** PUT·DELETE 모두 여러 번 보내도 결과가 같아서, 빠르게 두 번 눌러도 상태가 꼬이지 않음 */
export const setBookmarked = (storyId: number, on: boolean) =>
  api<void>(`/me/bookmarks/${storyId}`, { method: on ? 'PUT' : 'DELETE', visitor: true })

export const fetchPlays = () => api<PlayHistory[]>('/me/plays', { visitor: true })
