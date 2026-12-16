import { useState } from 'react'
import { useApi } from '../../hooks/useApi'
import { errorMessage, fetchEpisodeEntries, replaceEpisodeEntries } from '../api'
import type { EpisodeEntries, EpisodeGraph } from '../types'

type Props = {
  graph: EpisodeGraph
  canEdit: boolean
  /** 저장 뒤 검증을 다시 불러옴 */
  onSaved: () => void
}

/**
 * 다음 화 시작 장면 연결 (P-22, api.md 4.1-2). 2화부터 보임.
 * 앞 화의 회차 결말마다 이 회차의 어느 장면에서 시작할지 고름. 여러 결말이 같은 장면을 골라도 됨
 */
export function EntriesPanel({ graph, canEdit, onSaved }: Props) {
  const [version, setVersion] = useState(0)
  const entries = useApi(() => fetchEpisodeEntries(graph.episodeId), `entries-${graph.episodeId}#${version}`)
  return (
    <section className="admin-card graph-validation" aria-labelledby="entries-title">
      <header className="graph-validation__header">
        <h2 id="entries-title" className="admin-card__title">
          앞 화에서 이어지기
        </h2>
        <span className="t-label-sm muted">앞 화 결말 → 이 회차의 시작 장면</span>
      </header>
      {entries.state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
      {entries.state.status === 'error' && (
        <p className="t-caption muted">
          연결을 불러오지 못했어요.{' '}
          <button type="button" className="admin-link" onClick={entries.reload}>
            다시 시도
          </button>
        </p>
      )}
      {entries.state.status === 'done' && (
        <EntriesForm
          // 저장하면 서버 값으로 다시 그림
          key={JSON.stringify(entries.state.data)}
          graph={graph}
          data={entries.state.data}
          canEdit={canEdit && graph.status !== 'PUBLISHED'}
          onSaved={() => {
            setVersion((v) => v + 1)
            onSaved()
          }}
        />
      )}
    </section>
  )
}

function EntriesForm({
  graph,
  data,
  canEdit,
  onSaved,
}: {
  graph: EpisodeGraph
  data: EpisodeEntries
  canEdit: boolean
  onSaved: () => void
}) {
  const [starts, setStarts] = useState<Record<number, string>>(() =>
    Object.fromEntries(data.endings.map((e) => [e.sceneId, e.startSceneId === null ? '' : String(e.startSceneId)])),
  )
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState<{ error: boolean; text: string } | null>(null)

  if (!data.prevEpisode) return <p className="t-caption muted">앞 화가 없어요.</p>
  const prevNo = data.prevEpisode.episodeNo
  if (data.endings.length === 0) {
    return (
      <p className="t-caption muted">
        {prevNo}화에 회차 결말이 없어요. {prevNo}화 엔딩에서 "회차 결말 (다음 화에 계속)"을 켜야 이어져요.
      </p>
    )
  }
  // 엔딩 장면에서 시작할 수는 없음
  const candidates = graph.scenes.filter((s) => !s.isEnding)

  const save = async () => {
    setSaving(true)
    setMessage(null)
    try {
      await replaceEpisodeEntries(graph.episodeId, {
        entries: data.endings
          .filter((e) => starts[e.sceneId])
          .map((e) => ({ prevEndSceneId: e.sceneId, startSceneId: Number(starts[e.sceneId]) })),
      })
      setMessage({ error: false, text: '연결을 저장했어요.' })
      onSaved()
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <ul className="graph-validation__list">
        {data.endings.map((ending) => (
          <li key={ending.sceneId}>
            <span className="t-label-sm graph-validation__mark">
              {prevNo}화 {ending.code}
            </span>
            <span>{ending.title}</span>
            <label className="graph-validation__detail">
              <span className="visually-hidden">{ending.code}에서 이어질 시작 장면</span>
              <select
                value={starts[ending.sceneId]}
                disabled={!canEdit}
                onChange={(e) => setStarts({ ...starts, [ending.sceneId]: e.target.value })}
              >
                <option value="">연결 안 함</option>
                {candidates.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.code}
                    {s.summary ? ` · ${s.summary}` : ''}
                  </option>
                ))}
              </select>
            </label>
          </li>
        ))}
      </ul>
      {canEdit && (
        <button type="button" className="admin-button" onClick={save} disabled={saving}>
          {saving ? '저장하는 중…' : '연결 저장'}
        </button>
      )}
      {message && (
        <p className={`t-caption ${message.error ? 'admin-error' : 'muted'}`} role={message.error ? 'alert' : 'status'}>
          {message.text}
        </p>
      )}
    </>
  )
}
