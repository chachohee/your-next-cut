import { api } from './client'
import type { ChooseResponse, CurrentSession, PlayResponse, UnlockResponse } from './types'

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

/** 조사 장면 자물쇠. 맞는지는 서버가 정함 (정답은 브라우저에 오지 않음). 틀리면 { correct: false } */
export const unlock = (sessionId: number, answer: string) =>
  api<UnlockResponse>(`/sessions/${sessionId}/unlock`, { method: 'POST', visitor: true, body: { answer } })
