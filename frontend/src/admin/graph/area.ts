/** 조사 장면 영역 계산 (investigation.md 5장). 서버 GraphValidator의 안전 영역 값과 같게 */
export const SAFE_LEFT = 10
export const SAFE_RIGHT = 90
export const SAFE_BOTTOM = 86

export type Rect = { x: number; y: number; width: number; height: number }

/** 휴대폰에서 좌우가 잘리거나 아래 막대에 가릴 수 있으면 false (검증 HOTSPOT_IN_SAFE_AREA) */
export const inSafeArea = (r: Rect) => r.x >= SAFE_LEFT && r.x + r.width <= SAFE_RIGHT && r.y + r.height <= SAFE_BOTTOM

const round = (v: number) => Math.round(v * 10) / 10
const clamp = (v: number, min: number, max: number) => Math.min(max, Math.max(min, v))

/** 두 점(그림 기준 %)으로 사각형. 그림 밖으로 나가지 않게 자르고, 너비·높이는 1% 이상 */
export function rectFrom(ax: number, ay: number, bx: number, by: number): Rect {
  const x1 = clamp(Math.min(ax, bx), 0, 99)
  const y1 = clamp(Math.min(ay, by), 0, 99)
  const x2 = clamp(Math.max(ax, bx), x1 + 1, 100)
  const y2 = clamp(Math.max(ay, by), y1 + 1, 100)
  return { x: round(x1), y: round(y1), width: round(x2 - x1), height: round(y2 - y1) }
}

/** 키보드로 옮기기(화살표)·크기 바꾸기(Shift+화살표). 그림 밖으로 나가지 않게 */
export function nudge(r: Rect, key: string, resize: boolean, step = 1): Rect | null {
  const d = { ArrowLeft: [-step, 0], ArrowRight: [step, 0], ArrowUp: [0, -step], ArrowDown: [0, step] }[key]
  if (!d) return null
  if (resize) {
    const width = clamp(r.width + d[0], 1, 100 - r.x)
    const height = clamp(r.height + d[1], 1, 100 - r.y)
    return { ...r, width: round(width), height: round(height) }
  }
  return { ...r, x: round(clamp(r.x + d[0], 0, 100 - r.width)), y: round(clamp(r.y + d[1], 0, 100 - r.height)) }
}
