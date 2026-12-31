import type { LineEffect } from './types'
/**
 * 플레이 설정: 대사 자동 넘김 켬/끔. 개인정보가 아닌 화면 설정이라 서버에 보내지 않고 이 브라우저에만 둠.
 * 기본은 끔(직접 넘김): 읽는 속도는 사람마다 달라서, 저절로 넘어가는 것은 사용자가 고를 때만 (WCAG 2.2.2)
 */
const KEY = 'ync.pref.autoAdvance'

export function readAutoAdvance(): boolean {
  try {
    return localStorage.getItem(KEY) === '1'
  } catch {
    return false
  }
}

export function writeAutoAdvance(on: boolean) {
  try {
    if (on) localStorage.setItem(KEY, '1')
    else localStorage.removeItem(KEY)
  } catch {
    // 저장소를 못 쓰는 브라우저(사생활 보호 모드 등): 이번 화면에서만 적용
  }
}

const SOUND_KEY = 'ync.pref.sound'

/** 대사 음성 켬/끔. 기본은 끔: 지하철 같은 곳에서 갑자기 소리가 나지 않게 (사용자가 켤 때만) */
export function readSound(): boolean {
  try {
    return localStorage.getItem(SOUND_KEY) === '1'
  } catch {
    return false
  }
}

export function writeSound(on: boolean) {
  try {
    if (on) localStorage.setItem(SOUND_KEY, '1')
    else localStorage.removeItem(SOUND_KEY)
  } catch {
    // 저장소를 못 쓰면 이번 화면에서만
  }
}

/** 그림만 보이는 줄·큰 글자가 머무는 시간 (ms). 읽을 글이 없거나 짧아서 글 길이로 재지 않음 */
const GLANCE_MS = 1800

/**
 * 자동 넘김 대기 시간(ms): 한국어를 천천히 읽는 속도(초당 약 9자)에 여유를 더함. 짧은 줄도 2.2초, 긴 줄은 7초까지
 */
export function autoAdvanceDelay(text: string, effect?: LineEffect | null): number {
  if (effect === 'CUT' || effect === 'STAMP') return GLANCE_MS
  const length = [...text.replace(/\s/g, '')].length
  return Math.min(Math.max(1200 + length * 110, 2200), 7000)
}
