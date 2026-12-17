/**
 * 화면 설정: 글씨 크기. 개인정보가 아닌 화면 설정이라 서버에 보내지 않고 이 브라우저에만 둠 (playPrefs와 같은 방식).
 * 글씨는 모두 rem이라 <html>의 글씨 크기 비율만 바꾸면 전체가 같이 커지고 작아짐.
 * 비율이라서 휴대폰·브라우저의 글씨 크기 설정 위에 곱해짐 (기본 16px × 120% 등)
 */
export type TextSize = 'small' | 'normal' | 'large'

export const TEXT_SIZES: { value: TextSize; label: string; scale: string }[] = [
  { value: 'small', label: '작게', scale: '90%' },
  { value: 'normal', label: '보통', scale: '100%' },
  { value: 'large', label: '크게', scale: '120%' },
]

const KEY = 'ync.pref.textSize'

export function readTextSize(): TextSize {
  try {
    const value = localStorage.getItem(KEY)
    return value === 'small' || value === 'large' ? value : 'normal'
  } catch {
    return 'normal'
  }
}

/** <html>에 적용. '보통'이면 브라우저 기본값을 그대로 씀 */
export function applyTextSize(size: TextSize) {
  const scale = TEXT_SIZES.find((s) => s.value === size)?.scale ?? '100%'
  document.documentElement.style.fontSize = size === 'normal' ? '' : scale
}

export function writeTextSize(size: TextSize) {
  applyTextSize(size)
  try {
    if (size === 'normal') localStorage.removeItem(KEY)
    else localStorage.setItem(KEY, size)
  } catch {
    // 저장소를 못 쓰는 브라우저(사생활 보호 모드 등): 이번 방문에서만 적용
  }
}
