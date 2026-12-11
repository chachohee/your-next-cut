import type { DialogueLine } from '../../api/types'

type Props = {
  sceneCode: string
  line: DialogueLine
  index: number
  total: number
  /** 이 대사 다음에 오는 것: 다음 대사 / 선택지 / 다음 장면 */
  next: 'line' | 'choice' | 'advance' | 'ending' | 'investigate'
  /** 앞 대사로. 장면 첫 대사면 없음 */
  onPrev?: () => void
}

const NEXT_HINT = {
  line: '탭해서 계속',
  choice: '탭해서 선택하기',
  advance: '탭해서 계속',
  ending: '탭해서 결말 보기',
  investigate: '탭해서 둘러보기',
} as const

/** 하단 대사 카드. 말하는 사람이 없으면 내레이션 */
export function DialogueCard({ sceneCode, line, index, total, next, onPrev }: Props) {
  return (
    <div className="dialogue-card">
      <div className="dialogue-card__head">
        {line.speaker && <span className="dialogue-card__speaker">{line.speaker}</span>}
        <span className="t-label-sm muted">{sceneCode}</span>
      </div>
      <p className={line.speaker ? 'dialogue-card__text' : 'dialogue-card__text is-narration'} aria-live="polite">
        {line.text}
      </p>
      <div className="dialogue-card__foot t-label-sm">
        <span className="dialogue-card__count">
          {onPrev && (
            <button type="button" className="dialogue-card__prev" onClick={onPrev}>
              <span aria-hidden="true">◀ </span>이전
            </button>
          )}
          <span className="muted">
            {index + 1} / {total}
          </span>
        </span>
        <span>
          {NEXT_HINT[next]} <span aria-hidden="true">▾</span>
        </span>
      </div>
    </div>
  )
}
