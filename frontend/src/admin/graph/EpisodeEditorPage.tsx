import { useCallback, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { useApi } from '../../hooks/useApi'
import { useAdminContext, useCan } from '../adminContext'
import { changeStartScene, createScene, errorMessage, fetchGraph, fetchValidation, publishEpisode } from '../api'
import type { EpisodeGraph } from '../types'
import { GraphCanvas } from './GraphCanvas'
import { layoutGraph } from './layout'
import { SceneInspector } from './SceneInspector'
import { ValidationPanel } from './ValidationPanel'
import { EntriesPanel } from './EntriesPanel'
import { useAdminTitle } from '../useAdminTitle'

/** 비어 있는 다음 장면 번호 (S1, S2 …). 나중에 S2-A처럼 바꿀 수 있음 */
function nextSceneCode(graph: EpisodeGraph) {
  const used = new Set(graph.scenes.map((s) => s.code))
  let n = graph.scenes.length + 1
  while (used.has(`S${n}`)) n++
  return `S${n}`
}

function Editor({ initial }: { initial: EpisodeGraph }) {
  useAdminTitle(`${initial.storyTitle} EP.${String(initial.episodeNo).padStart(2, '0')} 그래프`)
  const { reloadSidebar } = useAdminContext()
  const canEdit = useCan('STORY_EDIT')
  const canPublish = useCan('EPISODE_PUBLISH')
  const [graph, setGraph] = useState(initial)
  const [selectedId, setSelectedId] = useState<number | null>(initial.startSceneId ?? initial.scenes[0]?.id ?? null)
  const [validationVersion, setValidationVersion] = useState(0)
  const validation = useApi(() => fetchValidation(graph.episodeId), `validation-${graph.episodeId}#${validationVersion}`)
  const [message, setMessage] = useState<{ error: boolean; text: string } | null>(null)
  const [busy, setBusy] = useState(false)
  const dirty = useRef(false)
  const layout = useMemo(() => layoutGraph(graph), [graph])
  const selected = graph.scenes.find((s) => s.id === selectedId) ?? null
  const published = graph.status === 'PUBLISHED'

  const onDirtyChange = useCallback((value: boolean) => {
    dirty.current = value
  }, [])

  /** 저장할 때마다: 그래프 다시 읽기 + 검증 다시 (api.md 4.2) */
  const refresh = useCallback(
    async (selectId?: number | null) => {
      const next = await fetchGraph(String(graph.episodeId))
      setGraph(next)
      setValidationVersion((v) => v + 1)
      if (selectId !== undefined) setSelectedId(selectId)
    },
    [graph.episodeId],
  )

  const select = (id: number) => {
    if (id === selectedId) return
    if (dirty.current && !window.confirm('저장하지 않은 변경이 있어요. 버리고 다른 장면으로 갈까요?')) return
    dirty.current = false
    setMessage(null)
    setSelectedId(id)
  }

  const addScene = async () => {
    setBusy(true)
    setMessage(null)
    try {
      const scene = await createScene(graph.episodeId, {
        code: nextSceneCode(graph),
        summary: null,
        dialogue: [],
        mediaKey: null,
        nextSceneId: null,
        ending: null,
      })
      // 첫 장면이면 시작 장면으로 (시작 장면이 없으면 검증이 모두 실패)
      if (graph.startSceneId === null) await changeStartScene(graph.episodeId, scene.id)
      dirty.current = false
      await refresh(scene.id)
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  const publish = async () => {
    if (!window.confirm(`${graph.title}을(를) 공개할까요? 공개하면 장면·선택지 구조는 바꿀 수 없고 대사·문구·미디어만 고칠 수 있어요.`)) {
      return
    }
    setBusy(true)
    setMessage(null)
    try {
      await publishEpisode(graph.episodeId)
      await refresh()
      reloadSidebar() // 첫 회차면 작품도 공개됨
      setMessage({ error: false, text: '공개했어요. 이제 사용자 화면에서 볼 수 있어요.' })
    } catch (e) {
      // 409 GRAPH_INVALID: 아래 검증 패널에 실패 항목이 보임
      setMessage({ error: true, text: errorMessage(e, '공개하지 못했어요.') })
      setValidationVersion((v) => v + 1)
    } finally {
      setBusy(false)
    }
  }

  const valid = validation.state.status === 'done' && validation.state.data.valid

  return (
    <div className="graph-editor">
      <header className="graph-editor__bar">
        <nav aria-label="경로" className="graph-editor__crumbs t-caption">
          <Link to={`/admin/stories/${graph.storyId}`} className="admin-link">
            {graph.storyTitle}
          </Link>
          <span aria-hidden="true">/</span>
          <span aria-current="page">
            EP.{String(graph.episodeNo).padStart(2, '0')} {graph.title}
          </span>
        </nav>
        <div className="graph-editor__actions">
          <span className={`t-label-sm graph-editor__status ${published ? 'is-published' : ''}`}>
            {published ? 'PUBLISHED' : 'DRAFT'}
          </span>
          <Link to={`/admin/episodes/${graph.episodeId}/preview`} className="admin-button" title="저장된 내용으로 재생 (기록·통계에 남지 않음)">
            미리보기
          </Link>
          {!published && canPublish && (
            <button
              type="button"
              className="admin-button admin-button--primary"
              onClick={publish}
              disabled={busy || !valid}
              title={valid ? undefined : '검증을 모두 통과해야 공개할 수 있어요'}
            >
              검증 후 공개 →
            </button>
          )}
        </div>
      </header>
      {message && (
        <p className={`t-caption graph-editor__message ${message.error ? 'admin-error' : ''}`} role={message.error ? 'alert' : 'status'}>
          {message.text}
        </p>
      )}

      <div className="graph-editor__body">
        <section className="graph-canvas" aria-labelledby="graph-title">
          <header className="graph-canvas__header">
            <h1 id="graph-title" className="graph-heading">
              EP.{String(graph.episodeNo).padStart(2, '0')} 스토리 그래프
            </h1>
            <ul className="graph-legend t-caption" aria-label="범례">
              <li className="is-scene">장면</li>
              <li className="is-merge">합류</li>
              <li className="is-ending">엔딩</li>
            </ul>
            {canEdit && !published && (
              <button type="button" className="admin-button graph-canvas__add" onClick={addScene} disabled={busy}>
                + 장면
              </button>
            )}
          </header>
          <div className="graph-canvas__scroll">
            {graph.scenes.length === 0 ? (
              <p className="t-caption muted graph-canvas__empty">
                {canEdit ? '장면이 없어요. + 장면으로 시작해요. 첫 장면이 시작 장면이 돼요.' : '장면이 없어요.'}
              </p>
            ) : (
              <GraphCanvas graph={graph} layout={layout} selectedId={selectedId} onSelect={select} />
            )}
          </div>
          <ValidationPanel state={validation.state} onRetry={validation.reload} />
          {graph.episodeNo > 1 && (
            <EntriesPanel graph={graph} canEdit={canEdit} onSaved={() => setValidationVersion((v) => v + 1)} />
          )}
        </section>

        <aside className="graph-inspector" aria-label="장면 편집">
          {selected ? (
            <SceneInspector
              key={`${selected.id}-${JSON.stringify(selected)}`}
              graph={graph}
              scene={selected}
              canEdit={canEdit}
              onChanged={refresh}
              onDirtyChange={onDirtyChange}
              notify={(text) => setMessage({ error: false, text })}
            />
          ) : (
            <p className="t-caption muted">그래프에서 장면을 고르면 여기서 고쳐요.</p>
          )}
          {!canEdit && <p className="t-caption admin-error">작품 편집 권한이 없어 읽기만 할 수 있어요.</p>}
        </aside>
      </div>
    </div>
  )
}

/** /admin/episodes/:episodeId — 그래프 에디터 (Figma 08) */
export function EpisodeEditorPage() {
  const { episodeId = '' } = useParams()
  const { state, reload } = useApi(() => fetchGraph(episodeId), `graph-${episodeId}`)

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
  return <Editor key={episodeId} initial={state.data} />
}
