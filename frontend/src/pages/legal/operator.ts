/**
 * 처리방침·약관에 들어가는 운영자 정보 (compliance.md 1·2번). 한 곳에서 바꾸면 세 화면에 같이 반영됨.
 * undefined는 아직 정하지 않은 값 → 화면에 [ 미정 ]으로 보임. 공개 전에 모두 채움 (deploy.md 체크리스트)
 */
export const OPERATOR = {
  /** 개인정보 보호책임자·운영자. 개인 운영이라 부서가 없어 성명을 씀 (개인정보 보호법 시행령 31조: 성명 또는 담당 부서) */
  name: '차초희' as string | undefined,
  /** Cloudflare 이메일 라우팅(무료)으로 개인 메일에 전달. 개인 메일 주소를 화면에 드러내지 않음 */
  email: 'contact@yournextcut.com',
  /** 시행일 = 첫 공개일 (YYYY-MM-DD) */
  effectiveDate: '2026-12-10' as string | undefined,
  /** 처리방침을 마지막으로 바꾼 날 (YYYY-MM-DD). 바꾼 내용은 처리방침 10번 변경 이력 */
  privacyRevisedDate: '2027-01-01',
  /**
   * 알림 기능 시행일 (처리방침 10번: 바뀌면 7일 전부터 알림). 배포일 + 7일 이후로 잡고,
   * 운영 서버에 VAPID 키는 이 날 이후에 넣음 (키가 없으면 알림 기능이 꺼져 있음, web-push.md)
   */
  pushEffectiveDate: '2027-01-01',
  /**
   * 포인트로 회차 열기 시행일 (처리방침 10번·약관 8번). 배포일 + 7일 이후로 잡고, 배포가 늦어지면 privacyRevisedDate와 같이 미룸.
   * 유료 회차(3화)는 이 날 이후에 공개함 (그 전에는 열 회차가 없어 기록도 생기지 않음)
   */
  unlockEffectiveDate: '2027-01-08',
}
