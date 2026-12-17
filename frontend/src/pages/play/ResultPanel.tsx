import { useEffect, useRef } from 'react'
import type { ChooseResponse } from '../../api/types'
import { PopNumber } from '../../components/PopNumber'

type Props = {
  response: ChooseResponse
  /** 이번이 몇 번째 선택인지 */
  choiceNo: number
  onNext: () => void
}

/** 05 선택 결과: 선택 비율 + 내 경로 */
export function ResultPanel({ response, choiceNo, onNext }: Props) {
  const { result, path, progress, nextScene } = response
  const mine = result.options.find((o) => o.mine)
  const remaining = progress.totalChoices - progress.choicesMade
  const headingRef = useRef<HTMLHeadingElement>(null)

  useEffect(() => {
    headingRef.current?.focus()
  }, [])

  return (
    <section className="result-panel" aria-labelledby="result-heading">
      <div className="result-panel__heading">
        <p className="t-label result-panel__step">CHOICE {choiceNo} · RESULT</p>
        <h2 id="result-heading" ref={headingRef} tabIndex={-1} className="t-display-lg">
          {result.totalPicks.toLocaleString()}번 중 <PopNumber value={mine?.percent ?? 0} animateOnMount />%가
          <br />
          같은 컷을 골랐어요
        </h2>
      </div>

      <ul className="result-rows">
        {result.options.map((option) => (
          <li key={option.choiceId} className={option.mine ? 'result-row is-mine' : 'result-row'}>
            <div className="result-row__top">
              <span className={option.mine ? 't-body-strong' : 't-body'}>
                {option.label}
                {option.mine && <span className="result-row__tag t-label-sm">MY CUT</span>}
              </span>
              <span className="result-row__percent">{option.percent}%</span>
            </div>
            <span className="result-row__track" aria-hidden="true">
              <span style={{ width: `${option.percent}%` }} />
            </span>
          </li>
        ))}
      </ul>

      <div className="my-path">
        <h3 className="t-label">MY PATH</h3>
        <ol className="my-path__cuts">
          {path.map((code, i) => (
            <li key={`${code}-${i}`} className={i === path.length - 1 ? 'is-current' : 'is-past'}>
              {code}
            </li>
          ))}
          {Array.from({ length: remaining }, (_, i) => (
            <li key={`next-${i}`} className="is-future" aria-label="아직 모름">
              ?
            </li>
          ))}
          {!nextScene.ending && <li className="is-future">END</li>}
        </ol>
      </div>

      <p className="t-caption muted">비율은 1분마다 모아서 계산해요. 방금 고른 내 선택은 바로 더했어요.</p>

      <button type="button" className="btn btn--primary result-panel__next" onClick={onNext}>
        {nextScene.ending ? '결말 보기' : '다음 컷 보기'}
      </button>
    </section>
  )
}
