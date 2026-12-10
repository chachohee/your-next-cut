import { api } from './client'
import { readUtm } from './visitor'

/**
 * 앱을 열 때마다 VISIT 한 번 (api.md 3.2).
 * 시작·선택·엔딩 이벤트는 서버가 해당 API 안에서 기록하므로 프론트가 보내지 않음.
 * 실패해도 화면에는 영향 없음
 */
export function recordVisit(path: string) {
  api<void>('/events', {
    method: 'POST',
    visitor: true,
    body: { type: 'VISIT', utmSource: readUtm().utmSource, path },
  }).catch(() => {})
}
