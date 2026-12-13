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
  /** 자동 넘김 켬/끔 (사용자가 고름). 관리자 미리보기는 넘기지 않아 버튼 없음 */
  auto?: boolean
  /** 자동 넘김 남은 시간 막대 길이(ms). 멈춘 동안(다른 탭, 불러오는 중)은 null */
  autoMs?: number | null
  onToggleAuto?: () => void
  /** 소리 켬/끔. 음성이 있는 장면에서만 버튼을 보여 줌 (없으면 undefined) */
  sound?: boolean
  onToggleSound?: () => void
}

const NEXT_HINT = {
  line: '탭해서 계속',
  choice: '탭해서 선택하기',
  advance: '탭해서 계속',
  ending: '탭해서 결말 보기',
  investigate: '탭해서 둘러보기',
} as const

/** 하단 대사 카드. 말하는 사람이 없으면 내레이션 */
export function DialogueCard({
  sceneCode,
  line,
  index,
  total,
  next,
  onPrev,
  auto = false,
  autoMs = null,
  onToggleAuto,
  sound = false,
  onToggleSound,
}: Props) {
  return (
    <div className="dialogue-card">
      <div className="dialogue-card__head">
        {line.speaker && <span className="dialogue-card__speaker">{line.speaker}</span>}
        <span className="t-label-sm muted">{sceneCode}</span>
        {onToggleSound && (
          <button
            type="button"
            className={`dialogue-card__auto dialogue-card__sound t-label-sm ${sound ? 'is-on' : ''}`}
            onClick={onToggleSound}
            aria-pressed={sound}
            aria-label={sound ? '소리 끄기' : '소리 켜기'}
            title={sound ? '대사 음성이 나와요. 누르면 끄기' : '누르면 대사 음성이 나와요'}
          >
            {sound ? '🔊 소리' : '🔇 소리'}
          </button>
        )}
        {onToggleAuto && (
          <button
            type="button"
            className={`dialogue-card__auto t-label-sm ${auto ? 'is-on' : ''}`}
            onClick={onToggleAuto}
            aria-pressed={auto}
            title={auto ? '대사가 저절로 넘어가요. 누르면 직접 넘기기' : '누르면 대사가 저절로 넘어가요'}
          >
            {auto ? 'AUTO ▶' : '직접 넘김'}
          </button>
        )}
      </div>
      <p className={line.speaker ? 'dialogue-card__text' : 'dialogue-card__text is-narration'} aria-live="polite">
        {line.text}
      </p>
      {/* 자동 넘김까지 남은 시간: 줄이 바뀌면(key) 처음부터 */}
      {auto && autoMs !== null && (
        <span
          key={`${sceneCode}-${index}`}
          className="dialogue-card__timer"
          style={{ animationDuration: `${autoMs}ms` }}
          aria-hidden="true"
        />
      )}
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
          {auto && next === 'line' ? '자동으로 넘어가요' : NEXT_HINT[next]} <span aria-hidden="true">▾</span>
        </span>
      </div>
    </div>
  )
}
