import type { Load } from '../../hooks/useApi'
import type { GraphValidation, ValidationRule } from '../types'

const RULE_TEXT: Record<ValidationRule, string> = {
  ALL_REACHABLE: '시작 장면에서 모든 장면에 도달할 수 있음',
  ALL_PATHS_END: '모든 경로가 엔딩에서 끝남 · 순환 없음',
  CHOICE_COUNT_EQUAL: '어느 경로든 플레이어의 선택 횟수가 같음',
  MEDIA_PRESENT: '모든 장면에 이미지·영상이 있음',
  LOCK_HAS_NEXT: '자물쇠 장면에 다음 장면이 있음 (선택지·엔딩에는 못 붙임)',
  HOTSPOT_IN_SAFE_AREA: '단서·자물쇠 영역이 휴대폰에서 잘리지 않는 곳에 있음',
  LOCK_HAS_HINT: '모든 자물쇠에 힌트가 있음',
  ENTRIES_CONNECTED: '앞 화의 결말마다 시작 장면이 연결됨',
}

/** 그래프 검증 (Figma 08 아래, api.md 4.2). 저장할 때마다 다시 불러옴 */
export function ValidationPanel({ state, onRetry }: { state: Load<GraphValidation>; onRetry: () => void }) {
  const failed = state.status === 'done' ? state.data.checks.filter((c) => !c.passed).length : 0
  return (
    <section className="admin-card graph-validation" aria-labelledby="validation-title" aria-live="polite">
      <header className="graph-validation__header">
        <h2 id="validation-title" className="admin-card__title">
          그래프 검증
        </h2>
        <span className="t-label-sm muted">
          {state.status === 'loading' && '검사하는 중…'}
          {state.status === 'done' && `${state.data.checks.length - failed} 통과 · ${failed} 실패`}
        </span>
      </header>
      {state.status === 'error' && (
        <p className="t-caption muted">
          검증 결과를 불러오지 못했어요.{' '}
          <button type="button" className="admin-link" onClick={onRetry}>
            다시 시도
          </button>
        </p>
      )}
      {state.status === 'done' && (
        <ul className="graph-validation__list">
          {state.data.checks.map((check) => (
            <li key={check.rule} className={check.passed ? undefined : 'is-failed'}>
              <span className="t-label-sm graph-validation__mark">{check.passed ? 'OK' : '!!'}</span>
              <span>{RULE_TEXT[check.rule] ?? check.rule}</span>
              <span className="t-label-sm graph-validation__detail">
                {check.detail}
                {!check.passed && ' · 공개 차단'}
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
