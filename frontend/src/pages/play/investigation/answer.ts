/**
 * 정답 비교 정규화. 서버 SceneLock.normalize와 같게: 공백 제거, 유니코드 NFC, 영문 소문자.
 * 사용자 플레이는 서버가 비교하고, 이 함수는 관리자 미리보기(서버를 거치지 않음)에서만 씀
 */
export const normalizeAnswer = (value: string) => value.normalize('NFC').replace(/\s+/g, '').toLowerCase()

export function answerMatches(answerType: 'DIGITS' | 'TEXT', answer: string, input: string) {
  const given = normalizeAnswer(input)
  if (answerType === 'DIGITS' && !/^\d*$/.test(given)) return false
  return given.length > 0 && given === normalizeAnswer(answer)
}

/** 입력 칸 수 (서버 answerLength와 같게 코드 포인트 수) */
export const answerLength = (answer: string) => [...normalizeAnswer(answer)].length
