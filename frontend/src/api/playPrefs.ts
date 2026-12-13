/**
 * 플레이 설정: 대사 자동 넘김 켬/끔. 개인정보가 아닌 화면 설정이라 서버에 보내지 않고 이 브라우저에만 둠.
 * 기본은 끔(직접 넘김): 읽는 속도는 사람마다 달라서, 저절로 넘어가는 것은 사용자가 고를 때만 (WCAG 2.2.2)
 */
const KEY = "ync.pref.autoAdvance";

export function readAutoAdvance(): boolean {
  try {
    return localStorage.getItem(KEY) === "1";
  } catch {
    return false;
  }
}

export function writeAutoAdvance(on: boolean) {
  try {
    if (on) localStorage.setItem(KEY, "1");
    else localStorage.removeItem(KEY);
  } catch {
    // 저장소를 못 쓰는 브라우저(사생활 보호 모드 등): 이번 화면에서만 적용
  }
}

/**
 * 자동 넘김 대기 시간(ms): 한국어를 천천히 읽는 속도(초당 약 9자)에 여유를 더함. 짧은 줄도 2.2초, 긴 줄은 7초까지
 */
export function autoAdvanceDelay(text: string): number {
  const length = [...text.replace(/\s/g, "")].length;
  return Math.min(Math.max(1200 + length * 110, 2200), 7000);
}
