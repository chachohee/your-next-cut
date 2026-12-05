import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { advance, choose, fetchSession } from '../../api/play'
import type { Choice, ChooseResponse, PlayEpisode, PlayResponse, Progress, Scene } from '../../api/types'
import { SceneFrame } from '../../components/SceneFrame'
import { useApi } from '../../hooks/useApi'
import { themeOf } from '../../theme'
import { NotFoundPage } from '../NotFoundPage'
import { ChoicePanel } from './ChoicePanel'
import { CutBar } from './CutBar'
import { DialogueCard } from './DialogueCard'
import { ResultPanel } from './ResultPanel'
import './PlayPage.css'

/** 화면 단계: 03 대사 → 04 선택 → 05 결과 → (다음 장면의 03) … → 06 엔딩 */
type Phase =
  | { kind: 'dialogue'; index: number }
  | { kind: 'choice' }
  | { kind: 'result'; response: ChooseResponse }
  | { kind: 'ending' }

type Current = { scene: Scene; progress: Progress }

/** 장면의 대사를 다 본 뒤에 올 것. 선택지도 엔딩도 없으면 자동 진행(합류 장면 등) */
const afterDialogue = (scene: Scene) => (scene.ending ? 'ending' : scene.choices.length > 0 ? 'choice' : 'advance')

/** 서버 상태와 화면이 어긋난 경우: 다른 탭에서 진행됨, 이미 끝난 세션 등 → 세션을 다시 받아 맞춤 */
const OUT_OF_SYNC = new Set(['CONCURRENT_CHOICE', 'SESSION_FINISHED', 'CHOICE_NOT_IN_CURRENT_SCENE', 'SCENE_NOT_AUTO_ADVANCE'])

function PlayView({ initial }: { initial: PlayResponse }) {
  const { sessionId, episode } = initial
  const [current, setCurrent] = useState<Current>({ scene: initial.scene, progress: initial.progress })
  const [phase, setPhase] = useState<Phase>({ kind: 'dialogue', index: 0 })
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')

  const { scene, progress } = current
  const dialogue = scene.dialogue

  const show = (next: Current) => {
    setCurrent(next)
    setPhase({ kind: 'dialogue', index: 0 })
  }

  const handleError = async (error: unknown) => {
    if (error instanceof ApiError && OUT_OF_SYNC.has(error.code)) {
      const latest = await fetchSession(String(sessionId))
      show({ scene: latest.scene, progress: latest.progress })
      setNotice('다른 곳에서 진행된 기록에 맞췄어요.')
      return
    }
    setNotice('기록하지 못했어요. 잠시 뒤 다시 눌러 주세요.')
  }

  const run = async (task: () => Promise<void>) => {
    if (busy) return
    setBusy(true)
    setNotice('')
    try {
      await task()
    } catch (error) {
      await handleError(error).catch(() => setNotice('연결이 불안정해요. 새로고침해 주세요.'))
    } finally {
      setBusy(false)
    }
  }

  const next = () => {
    if (phase.kind !== 'dialogue') return
    if (phase.index < dialogue.length - 1) {
      setPhase({ kind: 'dialogue', index: phase.index + 1 })
      return
    }
    const after = afterDialogue(scene)
    if (after === 'choice') setPhase({ kind: 'choice' })
    else if (after === 'ending') setPhase({ kind: 'ending' })
    else
      run(async () => {
        const moved = await advance(sessionId)
        show({ scene: moved.scene, progress: moved.progress })
      })
  }

  const pick = (choice: Choice) =>
    run(async () => {
      const response = await choose(sessionId, choice.id)
      setPhase({ kind: 'result', response })
    })

  if (phase.kind === 'result') {
    const { response } = phase
    return (
      <div className="screen play-result" data-theme={themeOf(episode.primaryGenre)}>
        <div className="play-result__strip">
          <SceneFrame
            imageUrl={response.nextScene.mediaUrl}
            mediaType={response.nextScene.mediaType}
            alt={response.nextScene.summary ?? ''}
            placeholder={`SCENE ${response.nextScene.code}`}
            corners="top"
          />
          <span className="play-result__fade" aria-hidden="true" />
          <CutBar storyId={episode.storyId} progress={response.progress} />
        </div>
        <ResultPanel
          response={response}
          choiceNo={response.progress.choicesMade}
          onNext={() => show({ scene: response.nextScene, progress: response.progress })}
        />
      </div>
    )
  }

  if (phase.kind === 'ending') {
    return <EndingPreview episode={episode} scene={scene} />
  }

  const line = phase.kind === 'dialogue' ? dialogue[phase.index] : undefined

  return (
    <div className={`screen play-screen is-${phase.kind}`} data-theme={themeOf(episode.primaryGenre)}>
      <h1 className="visually-hidden">
        {episode.storyTitle} {episode.episodeNo}화
      </h1>
      <div className="play-screen__scene">
        <SceneFrame
          imageUrl={scene.mediaUrl}
          mediaType={scene.mediaType}
          alt={scene.summary ?? ''}
          placeholder={`SCENE ${scene.code}`}
          corners="top"
        />
      </div>
      <span className="play-screen__fade" aria-hidden="true" />
      <CutBar storyId={episode.storyId} progress={progress} />

      {phase.kind === 'dialogue' && (
        <>
          {/* 화면 어디를 눌러도 다음으로. 키보드는 이 버튼에서 Enter·Space */}
          <button
            type="button"
            className="play-screen__tap"
            onClick={next}
            disabled={busy}
            autoFocus
            aria-label={busy ? '불러오는 중' : '다음으로'}
          />
          {line && (
            <DialogueCard
              sceneCode={scene.code}
              line={line}
              index={phase.index}
              total={dialogue.length}
              next={phase.index < dialogue.length - 1 ? 'line' : afterDialogue(scene)}
            />
          )}
        </>
      )}

      {phase.kind === 'choice' && (
        <ChoicePanel
          choices={scene.choices}
          progress={progress}
          lastLine={dialogue.at(-1)?.text}
          busy={busy}
          onChoose={pick}
        />
      )}

      {notice && (
        <p className="play-notice t-caption" role="alert">
          {notice}
        </p>
      )}
    </div>
  )
}

/** 엔딩 화면(06)은 다음 PR. 지금은 결말 제목과 돌아가기만 */
function EndingPreview({ episode, scene }: { episode: PlayEpisode; scene: Scene }) {
  return (
    <div className="screen" data-theme={themeOf(episode.primaryGenre)}>
      <main className="page-message page-message--full">
        <p className="t-label-sm muted">THE END · {scene.code}</p>
        <h1 className="t-display-lg">{scene.ending?.title}</h1>
        <Link to={`/stories/${episode.storyId}`} className="t-caption page-message__link">
          작품으로 돌아가기
        </Link>
      </main>
    </div>
  )
}

export function PlayPage() {
  const { sessionId = '' } = useParams()
  const location = useLocation()
  const navigate = useNavigate()

  // 시작 버튼이 넘겨준 첫 장면이 있으면 바로 씀. 새로고침·이어보기는 서버에서 다시 받음
  const passed = location.state as PlayResponse | null
  const fromStart = passed?.sessionId === Number(sessionId) ? passed : null
  const { state, reload } = useApi(() => (fromStart ? Promise.resolve(fromStart) : fetchSession(sessionId)), sessionId)

  // 넘겨받은 첫 장면은 한 번만 쓰고 지움. 남겨 두면 새로고침했을 때 지난 장면이 다시 보임
  useEffect(() => {
    if (location.state) navigate(location.pathname, { replace: true, state: null })
  }, [location.state, location.pathname, navigate])

  if (state.status === 'loading') {
    return (
      <div className="screen">
        <p className="t-caption muted page-message">불러오는 중…</p>
      </div>
    )
  }

  if (state.status === 'error') {
    const code = state.error instanceof ApiError ? state.error.code : ''
    if (code === 'SESSION_NOT_FOUND' || code === 'SESSION_NOT_OWNED') {
      return <NotFoundPage message="이 플레이 기록을 찾을 수 없어요." />
    }
    return (
      <div className="screen">
        <main className="page-message" role="alert">
          <p className="t-caption muted">장면을 불러오지 못했어요.</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </main>
      </div>
    )
  }

  return <PlayView key={state.data.sessionId} initial={state.data} />
}
