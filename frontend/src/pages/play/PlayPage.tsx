import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { advance, choose, fetchSession, unlock } from '../../api/play'
import { autoAdvanceDelay, readAutoAdvance, readSound, writeAutoAdvance, writeSound } from '../../api/playPrefs'
import type { Choice, ChooseResponse, PlayResponse, Progress, Scene } from '../../api/types'
import { SceneFrame } from '../../components/SceneFrame'
import { useApi } from '../../hooks/useApi'
import { usePageTitle } from '../../hooks/usePageTitle'
import { frameAt, preloadImage } from '../../media'
import { themeOf } from '../../theme'
import { NotFoundPage } from '../NotFoundPage'
import { ChoicePanel } from './ChoicePanel'
import { CutBar } from './CutBar'
import { DialogueCard } from './DialogueCard'
import { EndingView } from './EndingView'
import { InvestigationView } from './investigation/InvestigationView'
import { LineEffectView } from './LineEffectView'
import { preloadAudio, useLineAudio } from './useLineAudio'
import { ResultPanel } from './ResultPanel'
import './PlayPage.css'

/** 화면 단계: 03 대사 → (조사 장면이면 조사) → 04 선택 → 05 결과 → (다음 장면의 03) … → 엔딩 장면이면 바로 06 엔딩 */
type Phase =
  | { kind: 'dialogue'; index: number }
  | { kind: 'investigate' }
  | { kind: 'choice' }
  | { kind: 'result'; response: ChooseResponse }
  | { kind: 'ending' }

type Current = { scene: Scene; progress: Progress }

/** 이 시간 안의 두 번째 탭은 무시 (ms). 읽고 넘기는 속도보다 충분히 짧게 */
const TAP_GUARD_MS = 250

/** 장면의 대사를 다 본 뒤에 올 것. 단서·자물쇠가 있으면 조사, 선택지가 없으면 자동 진행(합류 장면 등). 엔딩 장면은 엔딩 화면 */
const afterDialogue = (scene: Scene) =>
  scene.ending ? 'ending' : scene.investigation ? 'investigate' : scene.choices.length > 0 ? 'choice' : 'advance'

/** 조사 장면을 다 본 뒤: 선택지가 있으면 선택, 없으면 자동 진행 (자물쇠 장면은 정답으로만 넘어감) */
const afterInvestigation = (scene: Scene) => (scene.choices.length > 0 ? 'choice' : 'advance')

/** 장면을 열 때 첫 단계. 대사가 없는 엔딩·조사 장면은 바로 그 화면 */
const openingPhase = (scene: Scene): Phase =>
  scene.dialogue.length > 0
    ? { kind: 'dialogue', index: 0 }
    : scene.ending
      ? { kind: 'ending' }
      : scene.investigation
        ? { kind: 'investigate' }
        : { kind: 'dialogue', index: 0 }

/** 자동 넘김 + 음성: 음성이 끝나고 다음 줄로 가기 전 쉬는 시간 (ms) */
const AFTER_AUDIO_MS = 600

/** 자물쇠가 열렸다는 글을 보여 줄 시간 (ms) */
const OPENED_PAUSE_MS = 700

/** 서버 상태와 화면이 어긋난 경우: 다른 탭에서 진행됨, 이미 끝난 세션 등 → 세션을 다시 받아 맞춤 */
const OUT_OF_SYNC = new Set([
  'CONCURRENT_CHOICE',
  'SESSION_FINISHED',
  'CHOICE_NOT_IN_CURRENT_SCENE',
  'SCENE_NOT_AUTO_ADVANCE',
  'SCENE_LOCKED',
  'SCENE_NOT_LOCKED',
])

/** startAtChoice: 릴스에서 온 사람은 첫 장면 대사를 이미 봤으므로 선택지부터 (선택이 있는 장면일 때만) */
function PlayView({ initial, startAtChoice }: { initial: PlayResponse; startAtChoice: boolean }) {
  const { sessionId, episode } = initial
  const [current, setCurrent] = useState<Current>({
    scene: initial.scene,
    progress: initial.progress,
  })
  // 끝난 세션을 새로고침·이어보기로 열면 엔딩 화면부터 (대사는 엔딩 화면 본문에도 있음)
  const [phase, setPhase] = useState<Phase>(() =>
    initial.scene.ending
      ? { kind: 'ending' }
      : startAtChoice && initial.scene.choices.length > 0 && !initial.scene.investigation
        ? { kind: 'choice' }
        : openingPhase(initial.scene),
  )
  const [busy, setBusy] = useState(false)
  // 실수로 빠르게 두 번 탭하면 대사 하나를 못 보고 넘어감 → 바로 직전 탭과 너무 가까우면 무시
  const lastTap = useRef(0)
  const [notice, setNotice] = useState('')
  // 대사 넘기기: 직접(탭) / 자동. 사용자가 대사 카드에서 고르고, 이 브라우저에 기억함
  const [auto, setAuto] = useState(readAutoAdvance)
  // 다른 탭·앱으로 가 있는 동안은 자동으로 넘기지 않음 (돌아오면 그 줄부터 다시 셈)
  const [hidden, setHidden] = useState(() => document.hidden)
  // 대사 음성: 기본 끔, 사용자가 대사 카드에서 켬 (이 브라우저에 기억)
  const [sound, setSound] = useState(readSound)
  // 컷 전환: 바로 앞 그림을 아래에 깔아 두고 새 그림이 그 위로 나타나게 (배경색이 비치며 번쩍이지 않게)
  const [cut, setCut] = useState<{ url: string | null; under: string | null }>({
    url: null,
    under: null,
  })

  const { scene, progress } = current
  const dialogue = scene.dialogue

  // 지금 장면의 대사 줄 그림을 미리 받아 둠 (지금 장면 것만이라 스포일러 아님). 넘길 때 기다림 없이 바뀜
  useEffect(() => {
    scene.dialogue.forEach((line) => {
      if (line.mediaUrl) void preloadImage(line.mediaUrl, 'IMAGE')
    })
  }, [scene])
  usePageTitle(
    scene.ending ? `${scene.ending.title} · ${episode.storyTitle}` : `${episode.storyTitle} ${episode.episodeNo}화`,
  )

  const show = (next: Current) => {
    setCurrent(next)
    // 엔딩 장면도 대사 카드로 한 줄씩 넘긴 뒤 엔딩 화면 (줄마다 그림이 바뀜). 대사가 없으면 바로
    setPhase(openingPhase(next.scene))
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

  // 자동 진행: 이미지가 준비된 뒤 장면을 바꿈 (기다리는 동안 busy라 버튼은 '불러오는 중')
  const moveOn = () =>
    run(async () => {
      const moved = await advance(sessionId)
      const opening = frameAt(moved.scene, 0)
      await preloadImage(opening.url, opening.type)
      show({ scene: moved.scene, progress: moved.progress })
    })

  const next = () => {
    if (phase.kind !== 'dialogue' || busy) return
    const now = Date.now()
    if (now - lastTap.current < TAP_GUARD_MS) return
    lastTap.current = now
    if (phase.index < dialogue.length - 1) {
      const to = phase.index + 1
      const nextFrame = frameAt(scene, to)
      if (nextFrame.url === frameAt(scene, phase.index).url) setPhase({ kind: 'dialogue', index: to })
      // 그림이 바뀌는 줄: 그림이 준비된 뒤 넘김 (보통 위에서 미리 받아 둬서 바로)
      else
        run(async () => {
          await preloadImage(nextFrame.url, nextFrame.type)
          setPhase({ kind: 'dialogue', index: to })
        })
      return
    }
    const after = afterDialogue(scene)
    if (after === 'ending') setPhase({ kind: 'ending' })
    else if (after === 'investigate') setPhase({ kind: 'investigate' })
    else if (after === 'choice') setPhase({ kind: 'choice' })
    else moveOn()
  }

  /**
   * 자물쇠 (api.md 3.9-2). 틀리면 false → 시트가 "덜컥". 맞으면 바로 true를 돌려줘 시트가 "철컥"을 보이고,
   * 그동안 다음 장면 그림을 받은 뒤 넘어감 (넘어갈 때까지 busy라 다시 누를 수 없음)
   */
  const tryUnlock = async (answer: string): Promise<boolean> => {
    if (busy) return false
    setBusy(true)
    setNotice('')
    let result
    try {
      result = await unlock(sessionId, answer)
    } catch (error) {
      await handleError(error).catch(() => setNotice('연결이 불안정해요. 새로고침해 주세요.'))
      setBusy(false)
      return false
    }
    if (!result.correct) {
      setBusy(false)
      return false
    }
    const { scene: nextScene, progress: nextProgress } = result
    const opening = frameAt(nextScene, 0)
    void Promise.all([
      preloadImage(opening.url, opening.type),
      new Promise((resolve) => setTimeout(resolve, OPENED_PAUSE_MS)),
    ]).then(() => {
      show({ scene: nextScene, progress: nextProgress })
      setBusy(false)
    })
    return true
  }

  const toggleSound = () => {
    setSound((on) => {
      writeSound(!on)
      return !on
    })
  }

  const toggleAuto = () => {
    setAuto((on) => {
      writeAutoAdvance(!on)
      return !on
    })
  }

  useEffect(() => {
    const onVisibility = () => setHidden(document.hidden)
    document.addEventListener('visibilitychange', onVisibility)
    return () => document.removeEventListener('visibilitychange', onVisibility)
  }, [])

  // 자동 넘김: 대사 한 줄마다 글 길이에 맞춰 기다린 뒤 다음으로. 선택지·조사·자물쇠는 사용자가 직접(멈춤).
  // 탭하면 기다리지 않고 바로 넘어가고(next), 줄이 바뀌면 타이머를 새로 시작
  const autoLine = phase.kind === 'dialogue' ? dialogue[phase.index] : undefined
  const hasAudio = dialogue.some((l) => l.audioUrl)
  const lineKey = `${scene.id}-${phase.kind === 'dialogue' ? phase.index : phase.kind}`
  // 소리가 켜져 있고 이 줄에 음성이 있으면: 음성이 끝난 뒤 잠깐 쉬고 넘김. 없으면 글 길이로
  const { ended: audioEnded } = useLineAudio(autoLine?.audioUrl, sound && !hidden && Boolean(autoLine), lineKey)
  const waitsForAudio = sound && Boolean(autoLine?.audioUrl)
  const autoMs = !autoLine ? 0 : waitsForAudio ? AFTER_AUDIO_MS : autoAdvanceDelay(autoLine.text, autoLine.effect)

  useEffect(() => {
    if (sound) preloadAudio(scene.dialogue.map((l) => l.audioUrl))
  }, [scene, sound])

  useEffect(() => {
    if (!auto || hidden || busy || !autoLine || (waitsForAudio && !audioEnded)) return
    const timer = window.setTimeout(next, autoMs)
    return () => window.clearTimeout(timer)
    // next는 렌더마다 새로 만들어지지만 phase·scene이 같으면 하는 일이 같음 → 줄이 바뀔 때만 다시 시작
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [auto, hidden, busy, autoLine, autoMs, phase, scene, waitsForAudio, audioEnded])

  // 같은 장면 안에서만 앞 대사로. 지난 장면은 이미 고른 선택이 기록돼 있어 돌아가지 않음
  const prev = () => {
    if (phase.kind === 'dialogue' && phase.index > 0) setPhase({ kind: 'dialogue', index: phase.index - 1 })
  }

  const pick = (choice: Choice) =>
    run(async () => {
      const response = await choose(sessionId, choice.id)
      // 결과 화면 위쪽에 다음 장면이 바로 보이게. 여기서 받아 두면 '다음' 뒤 장면 화면도 기다림 없음
      // 고르지 않은 쪽 장면 이미지는 미리 받지 않음: 네트워크 탭에서 보이면 스포일러
      const opening = frameAt(response.nextScene, 0)
      await preloadImage(opening.url, opening.type)
      setPhase({ kind: 'result', response })
    })

  if (phase.kind === 'result') {
    const { response } = phase
    const opening = frameAt(response.nextScene, 0)
    return (
      <div className="screen play-result" data-theme={themeOf(episode.primaryGenre)}>
        <div className="play-result__strip">
          <SceneFrame
            imageUrl={opening.url}
            mediaType={opening.type}
            alt={response.nextScene.summary ?? ''}
            placeholder={`SCENE ${response.nextScene.code}`}
            corners="top"
            priority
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

  // 엔딩 화면: 엔딩 장면의 대사를 다 넘겼거나, 끝난 세션을 새로고침·이어보기로 열었을 때
  if (scene.ending && phase.kind === 'ending') {
    return <EndingView episode={episode} scene={scene} ending={scene.ending} />
  }

  const line = phase.kind === 'dialogue' ? dialogue[phase.index] : undefined
  const effect = line?.effect
  // 선택·조사 단계는 마지막 대사의 그림을 그대로
  const frame = frameAt(scene, phase.kind === 'dialogue' ? phase.index : dialogue.length - 1)
  if (cut.url !== frame.url) setCut({ url: frame.url, under: cut.url })

  return (
    <div className={`screen play-screen is-${phase.kind} ${effect ? 'is-effect' : ''}`} data-theme={themeOf(episode.primaryGenre)}>
      <h1 className="visually-hidden">
        {episode.storyTitle} {episode.episodeNo}화
      </h1>
      <div className="play-screen__scene">
        {cut.under && cut.under !== frame.url && (
          <img className="play-screen__under" src={cut.under} alt="" aria-hidden="true" />
        )}
        {/* 그림이 바뀌면 새로 그려 짧게 나타나게(컷 전환). 같은 그림이면 그대로 */}
        <SceneFrame
          key={frame.url ?? 'none'}
          imageUrl={frame.url}
          mediaType={frame.type}
          alt={scene.summary ?? ''}
          placeholder={`SCENE ${scene.code}`}
          corners="top"
          priority
        />
      </div>
      <span className="play-screen__fade" aria-hidden="true" />
      {/* 연출 줄은 그림·알림이 상단 바 자리까지 씀 → 겹쳐 안 보이는 나가기가 눌리지 않게 뺌 */}
      {!effect && <CutBar storyId={episode.storyId} progress={progress} />}

      {phase.kind === 'dialogue' && (
        <>
          {/* 화면 어디를 눌러도 다음으로. 키보드는 이 버튼에서 Enter·Space.
              불러오는 동안 disabled로 끄면 초점을 잃어 키보드로 더 못 넘김 → aria-disabled로 알리고 next가 무시 */}
          <button
            type="button"
            className="play-screen__tap"
            onClick={next}
            aria-disabled={busy}
            autoFocus
            aria-label={busy ? '불러오는 중' : '다음으로'}
          />
          {line && effect && (
            <LineEffectView key={phase.index} line={line} effect={effect} storyTitle={episode.storyTitle} />
          )}
          {line && !effect && (
            <DialogueCard
              sceneCode={scene.code}
              line={line}
              index={phase.index}
              total={dialogue.length}
              next={phase.index < dialogue.length - 1 ? 'line' : afterDialogue(scene)}
              onPrev={phase.index > 0 ? prev : undefined}
              auto={auto}
              autoMs={hidden || busy || (waitsForAudio && !audioEnded) ? null : autoMs}
              onToggleAuto={toggleAuto}
              sound={sound}
              onToggleSound={hasAudio ? toggleSound : undefined}
            />
          )}
        </>
      )}

      {phase.kind === 'investigate' && scene.investigation && (
        <InvestigationView
          key={scene.id}
          sessionId={sessionId}
          sceneId={scene.id}
          investigation={scene.investigation}
          imageUrl={frame.type === 'IMAGE' ? frame.url : null}
          busy={busy}
          continueLabel={afterInvestigation(scene) === 'choice' ? '선택하기' : '계속'}
          onContinue={() => (afterInvestigation(scene) === 'choice' ? setPhase({ kind: 'choice' }) : moveOn())}
          onUnlock={tryUnlock}
          onReread={dialogue.length > 0 ? () => setPhase({ kind: 'dialogue', index: dialogue.length - 1 }) : undefined}
        />
      )}

      {phase.kind === 'choice' && (
        <ChoicePanel
          choices={scene.choices}
          progress={progress}
          lastLine={dialogue.filter((l) => !l.effect).at(-1)?.text}
          busy={busy}
          onChoose={pick}
          onReread={dialogue.length > 0 ? () => setPhase({ kind: 'dialogue', index: dialogue.length - 1 }) : undefined}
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

export function PlayPage() {
  const { sessionId = '' } = useParams()
  const location = useLocation()
  const navigate = useNavigate()

  // 시작 버튼이 넘겨준 첫 장면이 있으면 바로 씀. 새로고침·이어보기는 서버에서 다시 받음
  const passed = location.state as (PlayResponse & { startAtChoice?: boolean }) | null
  const fromStart = passed?.sessionId === Number(sessionId) ? passed : null
  // state는 아래에서 바로 지우므로 처음 값만 기억 (새로고침하면 대사부터)
  const [startAtChoice] = useState(() => fromStart?.startAtChoice === true)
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

  return <PlayView key={state.data.sessionId} initial={state.data} startAtChoice={startAtChoice} />
}
