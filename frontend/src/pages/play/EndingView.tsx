import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { AttendanceHint } from '../../components/AttendanceHint'
import { PushPrompt } from '../../components/PushPrompt'
import { ApiError } from '../../api/client'
import { startSession } from '../../api/play'
import type { Ending, PlayEpisode, Scene } from '../../api/types'
import { UnlockEpisodeDialog } from '../../components/UnlockEpisodeDialog'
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

/** 다음 화 시작이 막힌 이유 (서버 code) → 안내 문구 */
const START_ERROR: Record<string, string> = {
  EPISODE_NOT_PURCHASED: '포인트로 열어야 볼 수 있어요.',
  PREVIOUS_EPISODE_NOT_FINISHED: '앞 화를 끝내야 이어서 볼 수 있어요.',
}

/** 06 엔딩. 회차 결말(다음 화에 계속)이면 "다음 화 이어서"가 주 버튼 (P-22) */
export function EndingView({ episode, scene, ending }: Props) {
  const navigate = useNavigate()
  const exit = useExitToStory(episode.storyId)
  // 누른 버튼만 "시작하는 중…"으로 (다시 하기·다음 화). 하나를 누르면 둘 다 막음
  const [starting, setStarting] = useState<number | null>(null)
  const [error, setError] = useState('')
  const [unlocking, setUnlocking] = useState(false)
  const [unlocked, setUnlocked] = useState(false)
  const headingRef = useRef<HTMLHeadingElement>(null)
  const verdict = ending.result ? VERDICT[ending.result] : null

  useEffect(() => {
    headingRef.current?.focus()
  }, [])

  const next = ending.episodeEnd ? ending.nextEpisode : null
  const nextLocked = next && !next.free && !next.purchased && !unlocked

  // 다시 하기는 처음부터 새 세션 (wireframe v0.2). 모든 세션이 선택을 끝까지 기록해 완주율 계산이 단순.
  // 다음 화도 같은 방식: 시작 장면은 서버가 방금 끝낸 결말로 정함
  const start = async (episodeId: number) => {
    setStarting(episodeId)
    setError('')
    try {
      const play = await startSession(episodeId)
      // 지난 세션 엔딩 위에 쌓지 않음: 뒤로 가기가 지난 엔딩이 아니라 들어오기 전 화면으로 가게
      navigate(`/sessions/${play.sessionId}`, { replace: true, state: play })
    } catch (e) {
      setError((e instanceof ApiError && START_ERROR[e.code]) || '시작하지 못했어요. 잠시 뒤 다시 눌러 주세요.')
      setStarting(null)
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
        <span className="t-label ending-screen__the-end">{ending.episodeEnd ? 'TO BE CONTINUED' : 'THE END'}</span>
      </div>

      <main className="ending-panel">
        <p className="ending-panel__meta">
          {ending.isNew && <span className="ending-panel__new t-label-sm">NEW</span>}
          <span className="t-label muted">
            {ending.episodeEnd ? `${episode.episodeNo}화 결말` : 'ENDING'} {pad(ending.endingNo)} /{' '}
            {pad(ending.totalEndings)}
          </span>
        </p>
        <h1 ref={headingRef} tabIndex={-1} className="t-display-xl motion-rise">
          {ending.title}
        </h1>
        {verdict && (
          <p className="ending-panel__verdict t-caption motion-rise motion-rise--late">
            <span aria-hidden="true">{verdict.mark}</span> {verdict.label}
          </p>
        )}
        {/* 연출 줄(그림만·알림·큰 글자 등)은 본문으로 읽을 글이 아니라 뺌 */}
        {scene.dialogue.filter((line) => !line.effect).map((line, i) => (
          <p key={i} className="t-body muted">
            {line.speaker && <strong>{line.speaker} </strong>}
            {line.text}
          </p>
        ))}
        <p className="ending-panel__reached t-caption muted">
          이 엔딩을 본 사람 <span className="t-label">{ending.reachedPercent}%</span>
        </p>

        <div className="ending-panel__cta">
          {ending.episodeEnd ? (
            // 회차 결말은 도감에 들어가지 않아 도감 대신 다음 화로
            next ? (
              <button
                type="button"
                className="btn btn--primary"
                onClick={() => (nextLocked ? setUnlocking(true) : start(next.id))}
                disabled={starting !== null}
              >
                {starting === next.id
                  ? '시작하는 중…'
                  : nextLocked
                    ? `${next.episodeNo}화 열기 · ${next.pointPrice}P`
                    : `${next.episodeNo}화 이어서 보기`}
              </button>
            ) : (
              <p className="t-caption muted ending-panel__next">다음 화는 준비 중이에요.</p>
            )
          ) : (
            <Link to={`/endings?story=${episode.storyId}`} className="btn btn--primary">
              엔딩 도감 보기
            </Link>
          )}
          <button
            type="button"
            className="btn btn--ghost"
            onClick={() => start(episode.episodeId)}
            disabled={starting !== null}
          >
            {starting === episode.episodeId ? '시작하는 중…' : '처음부터 다시'}
          </button>
          {error && (
            <p className="t-caption ending-panel__error" role="alert">
              {error}
            </p>
          )}
        </div>
        {unlocking && next && (
          <UnlockEpisodeDialog
            storyId={episode.storyId}
            episode={next}
            price={next.pointPrice ?? 0}
            onClose={() => setUnlocking(false)}
            onUnlocked={() => {
              setUnlocked(true)
              setUnlocking(false)
              void start(next.id)
            }}
          />
        )}
        {/* 단편은 회차 결말이 아니라 나오지 않음 */}
        {ending.episodeEnd && episode.episodeNo === 1 && <AttendanceHint />}
        {/* 다 본 직후가 다음 작품 알림을 받고 싶은 때 (web-push.md 6장) */}
        <PushPrompt variant="card" />
      </main>
    </div>
  )
}
