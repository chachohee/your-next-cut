import { Link } from 'react-router'
import type { Progress } from '../../api/types'
import { pad } from '../../format'

type Props = {
  storyId: number
  progress: Progress
}

/** 상단 바: 나가기, 선택 진행도, 컷 번호(지금까지 한 선택 수 + 1) */
export function CutBar({ storyId, progress }: Props) {
  const { choicesMade, totalChoices } = progress
  return (
    <div className="cut-bar">
      <Link to={`/stories/${storyId}`} className="cut-bar__exit">
        <span aria-hidden="true">← </span>나가기
      </Link>
      <span className="cut-bar__steps" aria-hidden="true">
        {Array.from({ length: totalChoices }, (_, i) => (
          <span key={i} className={i < choicesMade ? 'is-done' : undefined} />
        ))}
      </span>
      <span className="visually-hidden">
        선택 {totalChoices}번 중 {choicesMade}번 진행
      </span>
      <span className="t-label" aria-hidden="true">
        CUT {pad(Math.min(choicesMade + 1, totalChoices))}
      </span>
    </div>
  )
}
