import { useEffect, useState } from 'react'
import type { DialogueLine, LineEffect } from '../../api/types'
import './LineEffectView.css'

/** 검색어 한 글자를 입력하는 간격 (ms) */
const TYPE_MS = 110

type Props = {
  line: DialogueLine
  effect: LineEffect
  /** 제목 화면의 큰 글자 */
  storyTitle: string
}

/**
 * 대사 카드 대신 보여주는 연출 (2026-12-31). 탭은 아래 '다음으로' 버튼이 받음(pointer-events: none).
 * 줄마다 key를 달리해 처음부터 다시 움직이게 씀
 */
export function LineEffectView({ line, effect, storyTitle }: Props) {
  return (
    <div className={`line-effect is-${effect.toLowerCase()}`}>
      <div aria-live="polite">
        {/* 그림만: 화면에는 글이 없고 스크린 리더에만 그림 설명 */}
        {effect === 'CUT' && <p className="visually-hidden">{line.text}</p>}
        {effect === 'ALERT' && (
          <p className="line-alert">
            <span className="line-alert__icon" aria-hidden="true">
              톡
            </span>
            <span className="line-alert__body">
              {line.speaker && <strong>{line.speaker}</strong>}
              <span>{line.text}</span>
            </span>
            <span className="line-alert__time">지금</span>
          </p>
        )}
        {effect === 'STAMP' && <p className="line-stamp">{line.text}</p>}
        {effect === 'TITLE' && (
          <div className="line-title">
            <p className="line-title__name">{storyTitle}</p>
            <p className="line-title__sub">{line.text}</p>
          </div>
        )}
        {effect === 'SEARCH' && <SearchLine text={line.text} />}
      </div>
      <span className="line-effect__hint t-label-sm">
        탭해서 계속 <span aria-hidden="true">▾</span>
      </span>
    </div>
  )
}

/** 한 글자씩 입력되는 검색창. 스크린 리더에는 글자마다가 아니라 다 쓴 검색어를 한 번만 */
function SearchLine({ text }: { text: string }) {
  const letters = [...text]
  const [typed, setTyped] = useState(() =>
    window.matchMedia('(prefers-reduced-motion: reduce)').matches ? letters.length : 0,
  )
  const done = typed >= letters.length

  useEffect(() => {
    if (done) return
    const timer = window.setTimeout(() => setTyped((n) => n + 1), TYPE_MS)
    return () => window.clearTimeout(timer)
  }, [typed, done])

  return (
    <p className="line-search">
      <span className="visually-hidden">검색: {text}</span>
      <span aria-hidden="true">{letters.slice(0, typed).join('')}</span>
      <span className="line-search__caret" aria-hidden="true" />
    </p>
  )
}
