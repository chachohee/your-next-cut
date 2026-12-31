import { useMemo, useState } from 'react'
import { Link, useParams } from 'react-router'
import { SceneFrame } from '../../components/SceneFrame'
import { useApi } from '../../hooks/useApi'
import { frameAt } from '../../media'
import type { Investigation } from '../../api/types'
import { DialogueCard } from '../../pages/play/DialogueCard'
import { answerLength, answerMatches } from '../../pages/play/investigation/answer'
import { InvestigationView } from '../../pages/play/investigation/InvestigationView'
import { LineEffectView } from '../../pages/play/LineEffectView'
import { useLineAudio } from '../../pages/play/useLineAudio'
import '../../pages/play/PlayPage.css'
import { themeOf } from '../../theme'
import { errorMessage, fetchAdminStory, fetchGraph } from '../api'
import type { EndingResult, EpisodeGraph, GraphScene } from '../types'
import './PreviewPage.css'
import { useAdminTitle } from '../useAdminTitle'

const RESULT_LABEL: Record<EndingResult, string> = { CORRECT: '정답 ✓', PARTIAL: '부분 정답 △', WRONG: '오답 ✗' }

type Position = { sceneId: number; line: number }

/** 그래프의 단서·자물쇠를 플레이 화면 모양으로 (정답 빼고). 없으면 null */
function toInvestigation(scene: GraphScene): Investigation | null {
  if (scene.hotspots.length === 0 && !scene.lock) return null
  const { lock } = scene
  return {
    hotspots: scene.hotspots.map((h, i) => ({ ...h, no: i + 1 })),
    lock: lock && {
      prompt: lock.prompt,
      answerType: lock.answerType,
      answerLength: answerLength(lock.answer),
      x: lock.x,
      y: lock.y,
      width: lock.width,
      height: lock.height,
      hints: lock.hints,
    },
  }
}

/**
 * 공개 전(DRAFT) 회차를 관리자가 직접 플레이해 보는 화면 (wireframe.md 관리자 미리보기).
 * 사용자 플레이 API는 공개된 회차만 열리므로, 에디터가 이미 쓰는 그래프 API의 장면·선택지를 화면에서 따라감.
 * 세션·선택 기록·통계를 만들지 않음 → 운영 데이터에 섞이지 않음
 */
function Preview({ graph, genreCode }: { graph: EpisodeGraph; genreCode: string }) {
  useAdminTitle(`${graph.storyTitle} 미리보기`)
  const scenes = useMemo(() => new Map(graph.scenes.map((s) => [s.id, s])), [graph])
  const start = graph.startSceneId
  const [pos, setPos] = useState<Position | null>(start ? { sceneId: start, line: 0 } : null)
  const [path, setPath] = useState<string[]>(() => (start && scenes.get(start) ? [scenes.get(start)!.code] : []))
  // 조사 장면에서 '계속'을 눌렀는지 (자물쇠 없는 조사 장면 → 선택지·다음 장면 버튼)
  const [investigated, setInvestigated] = useState(false)

  const restart = () => {
    if (!start) return
    setPos({ sceneId: start, line: 0 })
    setPath([scenes.get(start)?.code ?? '?'])
    setInvestigated(false)
  }
  const goTo = (sceneId: number) => {
    setPos({ sceneId, line: 0 })
    setPath((p) => [...p, scenes.get(sceneId)?.code ?? '?'])
    setInvestigated(false)
  }

  const scene: GraphScene | undefined = pos ? scenes.get(pos.sceneId) : undefined
  const choices = scene
    ? graph.choices.filter((c) => c.fromSceneId === scene.id).sort((a, b) => a.sortOrder - b.sortOrder)
    : []
  const inDialogue = scene !== undefined && pos !== null && pos.line < scene.dialogue.length
  // 대사 음성 확인: 플레이 화면과 같은 재생 (미리보기는 소리를 기억하지 않음)
  const [sound, setSound] = useState(false)
  const previewLine = inDialogue && scene && pos ? scene.dialogue[pos.line] : undefined
  useLineAudio(previewLine?.audioUrl, sound, `${pos?.sceneId}-${pos?.line}`)

  const frame = scene && pos ? frameAt(scene, pos.line) : undefined
  const investigation = scene && !scene.isEnding ? toInvestigation(scene) : null
  const investigating = scene !== undefined && !inDialogue && investigation !== null && !investigated

  /** 미리보기는 서버를 거치지 않으므로 그래프의 정답과 화면에서 비교 (사용자 플레이는 서버가 비교) */
  const tryUnlock = async (input: string) => {
    const lock = scene?.lock
    if (!lock || !answerMatches(lock.answerType, lock.answer, input)) return false
    if (scene?.nextSceneId) {
      const nextId = scene.nextSceneId
      setTimeout(() => goTo(nextId), 700)
    }
    return true
  }

  let after: 'line' | 'choice' | 'advance' | 'investigate' = 'advance'
  if (scene && pos && pos.line < scene.dialogue.length - 1) after = 'line'
  else if (investigation) after = 'investigate'
  else if (choices.length > 0) after = 'choice'

  return (
    <div className="preview">
      <header className="graph-editor__bar">
        <nav aria-label="경로" className="graph-editor__crumbs t-caption">
          <Link to={`/admin/episodes/${graph.episodeId}`} className="admin-link">
            ← 에디터
          </Link>
          <span aria-hidden="true">/</span>
          <span aria-current="page">
            {graph.storyTitle} EP.{String(graph.episodeNo).padStart(2, '0')} 미리보기
          </span>
        </nav>
        <div className="graph-editor__actions">
          <button type="button" className="admin-button" onClick={restart} disabled={!start}>
            처음부터
          </button>
        </div>
      </header>
      <p className="t-caption muted">저장된 내용으로 재생해요. 플레이 기록·선택 비율에는 남지 않아요.</p>

      <div className="preview__body">
        <div className={`play-screen preview__phone is-${inDialogue ? 'dialogue' : investigating ? 'investigate' : 'choice'} ${previewLine?.effect ? 'is-effect' : ''}`} data-theme={themeOf(genreCode)}>
          {!scene ? (
            <p className="preview__notice t-caption" role="alert">
              {start ? '시작 장면을 찾지 못했어요.' : '시작 장면이 없어요. 에디터에서 정해 주세요.'}
            </p>
          ) : (
            <>
              <h1 className="visually-hidden">
                {graph.storyTitle} 미리보기 {scene.code}
              </h1>
              <div className="play-screen__scene">
                <SceneFrame
                  key={frame?.url ?? 'none'}
                  imageUrl={frame?.url}
                  mediaType={frame?.type}
                  alt={scene.summary ?? ''}
                  placeholder={`SCENE ${scene.code}`}
                  corners="top"
                  priority
                />
              </div>
              <span className="play-screen__fade" aria-hidden="true" />

              {inDialogue && pos && (
                <>
                  <button
                    type="button"
                    className="play-screen__tap"
                    onClick={() => setPos({ ...pos, line: pos.line + 1 })}
                    autoFocus
                    aria-label="다음으로"
                  />
                  {previewLine?.effect ? (
                    <LineEffectView
                      key={`${scene.id}-${pos.line}`}
                      line={previewLine}
                      effect={previewLine.effect}
                      storyTitle={graph.storyTitle}
                    />
                  ) : (
                    <DialogueCard
                      sceneCode={scene.code}
                      line={scene.dialogue[pos.line]}
                      index={pos.line}
                      total={scene.dialogue.length}
                      next={after}
                      sound={sound}
                      onToggleSound={scene.dialogue.some((l) => l.audioUrl) ? () => setSound((on) => !on) : undefined}
                    />
                  )}
                </>
              )}

              {investigating && investigation && (
                <InvestigationView
                  key={scene.id}
                  sessionId={null}
                  sceneId={scene.id}
                  investigation={investigation}
                  imageUrl={frame?.type === 'IMAGE' ? (frame.url ?? null) : null}
                  busy={false}
                  continueLabel={choices.length > 0 ? '선택하기' : '계속'}
                  onContinue={() => setInvestigated(true)}
                  onUnlock={tryUnlock}
                />
              )}

              {!inDialogue && !investigating && (
                <AfterDialogue scene={scene} choices={choices} onGo={goTo} onRestart={restart} />
              )}
            </>
          )}
        </div>

        <aside className="preview__side t-caption" aria-label="지나온 장면">
          <h2 className="t-label-sm muted">지나온 장면</h2>
          <p className="preview__path">{path.join(' → ')}</p>
          {scene && (
            <dl className="preview__meta">
              <dt>장면 요약 (대체 텍스트)</dt>
              <dd>{scene.summary ?? <span className="admin-error">없음</span>}</dd>
              <dt>미디어</dt>
              <dd>{scene.mediaKey ?? <span className="admin-error">없음</span>}</dd>
            </dl>
          )}
        </aside>
      </div>
    </div>
  )
}

/** 대사가 끝난 뒤: 엔딩 / 선택지 / 다음 장면(합류) / 막힌 장면 */
function AfterDialogue({
  scene,
  choices,
  onGo,
  onRestart,
}: {
  scene: GraphScene
  choices: EpisodeGraph['choices']
  onGo: (sceneId: number) => void
  onRestart: () => void
}) {
  if (scene.isEnding) {
    return (
      <div className="preview__panel">
        <p className="t-label-sm muted">
          ENDING {scene.isHiddenEnding && '· 숨겨진 엔딩'} {scene.endingResult && `· ${RESULT_LABEL[scene.endingResult]}`}
        </p>
        <h2 className="t-display-lg" tabIndex={-1} ref={(el) => el?.focus()}>
          {scene.endingTitle ?? <span className="admin-error">엔딩 제목 없음</span>}
        </h2>
        <p className="t-caption muted">도감 힌트: {scene.endingHint ?? '없음'}</p>
        <button type="button" className="btn btn--primary" onClick={onRestart}>
          처음부터 다시
        </button>
      </div>
    )
  }
  if (choices.length > 0) {
    return (
      <div className="preview__panel">
        <h2 className="t-label" tabIndex={-1} ref={(el) => el?.focus()}>
          어떻게 할까?
        </h2>
        {choices.map((c) => (
          <button key={c.id} type="button" className="choice-button" onClick={() => onGo(c.toSceneId)}>
            <span className="choice-button__key" aria-hidden="true">
              {c.choiceKey}
            </span>
            <span className="t-body-strong">{c.label}</span>
          </button>
        ))}
      </div>
    )
  }
  if (scene.nextSceneId) {
    return (
      <div className="preview__panel">
        <button type="button" className="btn btn--primary" onClick={() => onGo(scene.nextSceneId!)} autoFocus>
          다음 장면 →
        </button>
      </div>
    )
  }
  return (
    <div className="preview__panel">
      <p className="admin-error t-caption" role="alert">
        여기서 막혀요: 엔딩도 아니고 선택지·다음 장면도 없어요. (공개 검증에서 걸림)
      </p>
      <button type="button" className="btn btn--ghost" onClick={onRestart}>
        처음부터
      </button>
    </div>
  )
}

/** /admin/episodes/:episodeId/preview */
export function PreviewPage() {
  const { episodeId = '' } = useParams()
  const { state, reload } = useApi(
    async () => {
      const graph = await fetchGraph(episodeId)
      const story = await fetchAdminStory(String(graph.storyId))
      return { graph, genreCode: story.primaryGenreCode }
    },
    `preview-${episodeId}`,
  )

  if (state.status === 'loading') return <p className="t-caption muted">불러오는 중…</p>
  if (state.status === 'error') {
    return (
      <div role="alert" className="admin-stack">
        <p className="t-caption muted">{errorMessage(state.error, '회차를 불러오지 못했어요.')}</p>
        <button type="button" className="chip" onClick={reload}>
          다시 시도
        </button>
      </div>
    )
  }
  return <Preview graph={state.data.graph} genreCode={state.data.genreCode} />
}
