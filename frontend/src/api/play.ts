import { api } from './client'
import type { CurrentSession, PlayResponse } from './types'

/** 엔딩 전인 내 최근 세션. 없으면(204) null */
export async function fetchCurrentSession(episodeId: number): Promise<CurrentSession | null> {
  const session = await api<CurrentSession | undefined>(`/episodes/${episodeId}/sessions/current`, { visitor: true })
  return session ?? null
}

export const startSession = (episodeId: number) =>
  api<PlayResponse>(`/episodes/${episodeId}/sessions`, { method: 'POST', visitor: true })
