import { useEffect, useRef } from 'react'
import type { Choice, Progress } from '../../api/types'

type Props = {
  choices: Choice[]
  progress: Progress
  /** 장면의 마지막 대사. 무엇을 고르는지 맥락으로 다시 보여줌 */
  lastLine?: string
  busy: boolean
  onChoose: (choice: Choice) => void
  /** 마지막 대사로 돌아가 다시 읽기 */
  onReread?: () => void
}

/** 04 선택. 다른 사람들의 비율은 고른 뒤에만 보여서 다수결에 끌려가지 않게 */
export function ChoicePanel({ choices, progress, lastLine, busy, onChoose, onReread }: Props) {
  const headingRef = useRef<HTMLHeadingElement>(null)

  // 대사 → 선택으로 바뀌면 키보드·스크린리더 포커스를 질문으로
  useEffect(() => {
    headingRef.current?.focus()
  }, [])

  return (
    <section className="choice-panel" aria-labelledby="choice-heading">
      <p className="t-label choice-panel__step">
        CHOICE {progress.choicesMade + 1} / {progress.totalChoices}
        <span aria-hidden="true" className="choice-panel__rule" />
      </p>
      {lastLine && <p className="t-body muted choice-panel__context">{lastLine}</p>}
      <h2 id="choice-heading" ref={headingRef} tabIndex={-1} className="t-display-lg">
        어떻게 할까?
      </h2>
      <ul className="choice-panel__options">
        {choices.map((choice) => (
          <li key={choice.id}>
            <button type="button" className="choice-button" disabled={busy} onClick={() => onChoose(choice)}>
              <span className="choice-button__key" aria-hidden="true">
                {choice.key}
              </span>
              <span className="t-body-strong">{choice.label}</span>
            </button>
          </li>
        ))}
      </ul>
      <p className="t-caption muted">{busy ? '기록하는 중…' : '다른 사람들의 선택은 고른 뒤에 공개돼요'}</p>
      {onReread && (
        <button type="button" className="choice-panel__reread t-label-sm" onClick={onReread} disabled={busy}>
          <span aria-hidden="true">◀ </span>대사 다시 보기
        </button>
      )}
    </section>
  )
}
