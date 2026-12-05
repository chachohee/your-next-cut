import { api } from './client'
import type { ChooseResponse, CurrentSession, PlayResponse } from './types'

/** 엔딩 전인 내 최근 세션. 없으면(204) null */
export async function fetchCurrentSession(episodeId: number): Promise<CurrentSession | null> {
  const session = await api<CurrentSession | undefined>(`/episodes/${episodeId}/sessions/current`, { visitor: true })
  return session ?? null
}

export const startSession = (episodeId: number) =>
  api<PlayResponse>(`/episodes/${episodeId}/sessions`, { method: 'POST', visitor: true })

export const fetchSession = (sessionId: string) =>
  api<PlayResponse>(`/sessions/${encodeURIComponent(sessionId)}`, { visitor: true })

export const choose = (sessionId: number, choiceId: number) =>
  api<ChooseResponse>(`/sessions/${sessionId}/choices`, { method: 'POST', visitor: true, body: { choiceId } })

/** 선택지 없는 장면(합류 등)에서 다음 장면으로 */
export const advance = (sessionId: number) =>
  api<PlayResponse>(`/sessions/${sessionId}/advance`, { method: 'POST', visitor: true })
