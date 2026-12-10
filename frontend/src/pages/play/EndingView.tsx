import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { startSession } from '../../api/play'
import type { Ending, PlayEpisode, Scene } from '../../api/types'
import { SceneFrame } from '../../components/SceneFrame'
import { pad } from '../../format'
import { themeOf } from '../../theme'
import { useExitToStory } from './useExitToStory'

/** 추리물 판정. 정답이 없는 장르(result null)는 표시하지 않음 */
const VERDICT = {
  CORRECT: { mark: '✓', label: '정답' },
  PARTIAL: { mark: '△', label: '부분 정답' },
  WRONG: { mark: '✗', label: '오답' },
} as const

type Props = {
  episode: PlayEpisode
  scene: Scene
  ending: Ending
}

/** 06 엔딩 */
export function EndingView({ episode, scene, ending }: Props) {
  const navigate = useNavigate()
  const exit = useExitToStory(episode.storyId)
  const [restarting, setRestarting] = useState(false)
  const [error, setError] = useState(false)
  const headingRef = useRef<HTMLHeadingElement>(null)
  const verdict = ending.result ? VERDICT[ending.result] : null

  useEffect(() => {
    headingRef.current?.focus()
  }, [])

  // 다시 하기는 처음부터 새 세션 (wireframe v0.2). 모든 세션이 선택을 끝까지 기록해 완주율 계산이 단순
  const restart = async () => {
    setRestarting(true)
    setError(false)
    try {
      const play = await startSession(episode.episodeId)
      // 지난 세션 엔딩 위에 쌓지 않음: 뒤로 가기가 지난 엔딩이 아니라 들어오기 전 화면으로 가게
      navigate(`/sessions/${play.sessionId}`, { replace: true, state: play })
    } catch {
      setError(true)
      setRestarting(false)
    }
  }

  return (
    <div className="screen ending-screen" data-theme={themeOf(episode.primaryGenre)}>
      <div className="ending-screen__scene">
        <SceneFrame
          imageUrl={scene.mediaUrl}
          mediaType={scene.mediaType}
          alt={scene.summary ?? ''}
          placeholder={`SCENE ${scene.code}`}
          corners="top"
        />
        <span className="ending-screen__fade" aria-hidden="true" />
      </div>

      <div className="ending-screen__top">
        <button type="button" className="t-label-sm ending-screen__exit" onClick={exit}>
          {episode.storyTitle} · EP.{pad(episode.episodeNo)}
        </button>
        <span className="t-label ending-screen__the-end">THE END</span>
      </div>

      <main className="ending-panel">
        <p className="ending-panel__meta">
          {ending.isNew && <span className="ending-panel__new t-label-sm">NEW</span>}
          <span className="t-label muted">
            ENDING {pad(ending.endingNo)} / {pad(ending.totalEndings)}
          </span>
        </p>
        <h1 ref={headingRef} tabIndex={-1} className="t-display-xl">
          {ending.title}
        </h1>
        {verdict && (
          <p className="ending-panel__verdict t-caption">
            <span aria-hidden="true">{verdict.mark}</span> {verdict.label}
          </p>
        )}
        {scene.dialogue.map((line, i) => (
          <p key={i} className="t-body muted">
            {line.speaker && <strong>{line.speaker} </strong>}
            {line.text}
          </p>
        ))}
        <p className="ending-panel__reached t-caption muted">
          이 엔딩을 본 사람 <span className="t-label">{ending.reachedPercent}%</span>
        </p>

        <div className="ending-panel__cta">
          <Link to={`/endings?story=${episode.storyId}`} className="btn btn--primary">
            엔딩 도감 보기
          </Link>
          <button type="button" className="btn btn--ghost" onClick={restart} disabled={restarting}>
            {restarting ? '시작하는 중…' : '처음부터 다시'}
          </button>
          {error && (
            <p className="t-caption ending-panel__error" role="alert">
              시작하지 못했어요. 잠시 뒤 다시 눌러 주세요.
            </p>
          )}
        </div>
      </main>
    </div>
  )
}
