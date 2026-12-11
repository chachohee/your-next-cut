/**
 * 조사 장면 수첩: 이 플레이에서 찾은 단서 번호와 열어 본 힌트 수 (investigation.md 3장).
 * 엔딩 판정에 쓰지 않아 서버에 보내지 않고 이 브라우저에만 둠. 내 기록 지우기 때 같이 지움
 */
const PREFIX = 'ync.case.'

export type CaseNotes = { found: number[]; hints: number }

const EMPTY: CaseNotes = { found: [], hints: 0 }

const keyOf = (sessionId: number, sceneId: number) => `${PREFIX}${sessionId}.${sceneId}`

export function readCaseNotes(sessionId: number, sceneId: number): CaseNotes {
  try {
    const raw = localStorage.getItem(keyOf(sessionId, sceneId))
    if (!raw) return EMPTY
    const parsed = JSON.parse(raw) as Partial<CaseNotes>
    return {
      found: Array.isArray(parsed.found) ? parsed.found.filter((n) => Number.isInteger(n)) : [],
      hints: Number.isInteger(parsed.hints) ? Number(parsed.hints) : 0,
    }
  } catch {
    // 저장소를 못 쓰는 브라우저(사생활 보호 모드 등)·깨진 값: 빈 수첩으로 시작
    return EMPTY
  }
}

export function writeCaseNotes(sessionId: number, sceneId: number, notes: CaseNotes) {
  try {
    localStorage.setItem(keyOf(sessionId, sceneId), JSON.stringify(notes))
  } catch {
    // 저장 못 해도 이번 화면에서는 기억함 (새로고침하면 비어 있음)
  }
}

export function clearCaseNotes() {
  try {
    Object.keys(localStorage)
      .filter((key) => key.startsWith(PREFIX))
      .forEach((key) => localStorage.removeItem(key))
  } catch {
    // 저장소를 못 쓰면 지울 것도 없음
  }
}
