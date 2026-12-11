import { useEffect, useRef, useState, type KeyboardEvent, type PointerEvent } from 'react'
import { frameAt } from '../../media'
import { errorMessage, updateInvestigation } from '../api'
import { MediaUploadButton } from '../MediaUploadButton'
import type { EpisodeGraph, GraphLock, GraphScene, InvestigationRequest } from '../types'
import { inSafeArea, nudge, rectFrom, SAFE_BOTTOM, SAFE_LEFT, SAFE_RIGHT, type Rect } from './area'

type Props = {
  graph: EpisodeGraph
  scene: GraphScene
  canEdit: boolean
  onChanged: () => Promise<void>
  onDirtyChange: (dirty: boolean) => void
  notify: (text: string) => void
}

type HotspotForm = Rect & { label: string; text: string; mediaKey: string }
type LockForm = Rect & { answerType: 'DIGITS' | 'TEXT'; answer: string; prompt: string; hints: string }
type Form = { hotspots: HotspotForm[]; lock: LockForm | null }
/** 고른 영역: 단서 번호(0부터) 또는 자물쇠 */
type Selected = number | 'lock' | null

const NEW_LOCK: LockForm = { x: 40, y: 30, width: 20, height: 12, answerType: 'DIGITS', answer: '', prompt: '', hints: '' }

const toForm = (s: GraphScene): Form => ({
  hotspots: s.hotspots.map((h) => ({ ...h, text: h.text ?? '', mediaKey: h.mediaKey ?? '' })),
  lock: s.lock ? { ...s.lock, hints: s.lock.hints.join('\n') } : null,
})

const rect = (r: Rect): Rect => ({ x: r.x, y: r.y, width: r.width, height: r.height })
const blankToNull = (v: string) => (v.trim() === '' ? null : v.trim())

const toRequest = (f: Form): InvestigationRequest => ({
  hotspots: f.hotspots.map((h) => ({ ...rect(h), label: h.label.trim(), text: blankToNull(h.text), mediaKey: blankToNull(h.mediaKey) })),
  lock: f.lock
    ? {
        ...rect(f.lock),
        answerType: f.lock.answerType,
        answer: f.lock.answer.trim(),
        prompt: f.lock.prompt.trim(),
        hints: f.lock.hints
          .split('\n')
          .map((h) => h.trim())
          .filter(Boolean),
      }
    : null,
})

/**
 * 조사 장면 편집 (investigation.md 7장, api.md 4.1-1). 장면 그림 위에서 끌어 사각형을 그리면 새 단서.
 * 고른 사각형은 화살표로 옮기고 Shift+화살표로 크기를 바꿈(키보드로도 편집). 장면 저장과 따로 저장
 */
export function InvestigationEditor({ graph, scene, canEdit, onChanged, onDirtyChange, notify }: Props) {
  const [form, setForm] = useState<Form>(() => toForm(scene))
  const [selected, setSelected] = useState<Selected>(null)
  const [drawing, setDrawing] = useState<{ ax: number; ay: number; rect: Rect } | null>(null)
  const [lockMode, setLockMode] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const imageRef = useRef<HTMLDivElement>(null)
  const published = graph.status === 'PUBLISHED'
  const dirty = JSON.stringify(toRequest(form)) !== JSON.stringify(toRequest(toForm(scene)))
  // 플레이에서 조사 모드는 마지막 대사의 그림 위에서 함
  const frame = frameAt(scene, scene.dialogue.length - 1)

  useEffect(() => {
    onDirtyChange(dirty)
  }, [dirty, onDirtyChange])

  const update = (next: Form) => {
    setForm(next)
    setError('')
  }

  const setHotspot = (i: number, patch: Partial<HotspotForm>) =>
    update({ ...form, hotspots: form.hotspots.map((h, j) => (j === i ? { ...h, ...patch } : h)) })
  const setLock = (patch: Partial<LockForm>) => form.lock && update({ ...form, lock: { ...form.lock, ...patch } })
  const moveRect = (target: Selected, r: Rect) =>
    target === 'lock' ? setLock(r) : target !== null && setHotspot(target, r)

  /** 화면 좌표 → 그림 기준 % */
  const percentAt = (event: PointerEvent) => {
    const box = imageRef.current!.getBoundingClientRect()
    return { px: ((event.clientX - box.left) / box.width) * 100, py: ((event.clientY - box.top) / box.height) * 100 }
  }

  const startDraw = (event: PointerEvent<HTMLDivElement>) => {
    if (!canEdit || event.target !== event.currentTarget) return
    const { px, py } = percentAt(event)
    event.currentTarget.setPointerCapture(event.pointerId)
    setDrawing({ ax: px, ay: py, rect: rectFrom(px, py, px, py) })
  }
  const moveDraw = (event: PointerEvent<HTMLDivElement>) => {
    if (!drawing) return
    const { px, py } = percentAt(event)
    setDrawing({ ...drawing, rect: rectFrom(drawing.ax, drawing.ay, px, py) })
  }
  const endDraw = () => {
    if (!drawing) return
    const r = drawing.rect
    setDrawing(null)
    if (r.width < 2 || r.height < 2) return // 클릭만 한 것: 새로 만들지 않음
    if (lockMode && form.lock) {
      setLock(r)
      setSelected('lock')
      setLockMode(false)
      return
    }
    update({ ...form, hotspots: [...form.hotspots, { ...r, label: `단서 ${form.hotspots.length + 1}`, text: '', mediaKey: '' }] })
    setSelected(form.hotspots.length)
  }

  const onBoxKey = (target: Selected, r: Rect) => (event: KeyboardEvent) => {
    const next = nudge(r, event.key, event.shiftKey)
    if (!next || !canEdit) return
    event.preventDefault()
    moveRect(target, next)
  }

  const save = async () => {
    setSaving(true)
    setError('')
    try {
      await updateInvestigation(scene.id, toRequest(form))
      onDirtyChange(false)
      notify(`${scene.code} 조사 장면을 저장했어요.`)
      await onChanged()
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  const lockProblem =
    form.lock && (scene.nextSceneId === null || graph.choices.some((c) => c.fromSceneId === scene.id))
      ? '자물쇠는 자동 진행(다음 장면)이 있고 선택지가 없는 장면에만 붙일 수 있어요. 맞히면 그 장면으로 넘어가요.'
      : ''
  const outside = [
    ...form.hotspots.filter((h) => !inSafeArea(h)).map((h) => h.label || '이름 없는 단서'),
    ...(form.lock && !inSafeArea(form.lock) ? ['자물쇠'] : []),
  ]
  const boxes: { target: Selected; r: Rect; name: string }[] = [
    ...form.hotspots.map((h, i) => ({ target: i as Selected, r: rect(h), name: h.label || `단서 ${i + 1}` })),
    ...(form.lock ? [{ target: 'lock' as Selected, r: rect(form.lock), name: '자물쇠' }] : []),
  ]

  return (
    <section className="inspector-section investigation-editor" aria-labelledby="investigation-title">
      <h3 id="investigation-title" className="t-label-sm muted">
        조사 · 단서 {form.hotspots.length}개{form.lock ? ' · 자물쇠' : ''}
      </h3>
      <p className="t-caption muted">
        그림 위에서 끌면 새 단서 영역이 생겨요. 영역을 고르고 화살표로 옮기고, Shift+화살표로 크기를 바꿔요. 점선 밖(좌우 10%, 아래
        14%)은 휴대폰에서 잘리거나 막대에 가려요.
      </p>

      {frame.url && frame.type === 'IMAGE' ? (
        <div
          ref={imageRef}
          className={`investigation-editor__image ${lockMode ? 'is-lock-mode' : ''}`}
          onPointerDown={startDraw}
          onPointerMove={moveDraw}
          onPointerUp={endDraw}
          onPointerCancel={() => setDrawing(null)}
        >
          <img src={frame.url} alt={`${scene.code} 조사 그림`} draggable={false} />
          <span
            className="investigation-editor__safe"
            aria-hidden="true"
            style={{ left: `${SAFE_LEFT}%`, width: `${SAFE_RIGHT - SAFE_LEFT}%`, height: `${SAFE_BOTTOM}%` }}
          />
          {boxes.map(({ target, r, name }) => (
            <button
              key={String(target)}
              type="button"
              className={`investigation-editor__box ${target === 'lock' ? 'is-lock' : ''} ${selected === target ? 'is-selected' : ''} ${inSafeArea(r) ? '' : 'is-outside'}`}
              style={{ left: `${r.x}%`, top: `${r.y}%`, width: `${r.width}%`, height: `${r.height}%` }}
              onClick={() => setSelected(target)}
              onFocus={() => setSelected(target)}
              onKeyDown={onBoxKey(target, r)}
              aria-label={`${name} 영역 (x ${r.x}, y ${r.y}, ${r.width}×${r.height})`}
            >
              <span aria-hidden="true">{target === 'lock' ? '🔒' : (target as number) + 1}</span>
            </button>
          ))}
          {drawing && (
            <span
              className="investigation-editor__box is-drawing"
              style={{
                left: `${drawing.rect.x}%`,
                top: `${drawing.rect.y}%`,
                width: `${drawing.rect.width}%`,
                height: `${drawing.rect.height}%`,
              }}
            />
          )}
        </div>
      ) : (
        <p className="t-caption muted">
          장면 그림(이미지)을 먼저 넣어 주세요. 조사 모드는 마지막 대사의 그림 위에서 해요. 그림이 없으면 영역을 그릴 수 없어요.
        </p>
      )}

      <fieldset className="admin-plain-fieldset investigation-editor__fields" disabled={!canEdit}>
        <ol className="investigation-editor__list">
          {form.hotspots.map((h, i) => (
            <li key={i} className={`investigation-editor__item ${selected === i ? 'is-selected' : ''}`}>
              <div className="inspector__row">
                <span className="t-label-sm investigation-editor__no">{i + 1}</span>
                <label className="admin-field inspector__grow">
                  <span className="t-label-sm muted">단서 이름 (영역의 대체 텍스트)</span>
                  <input value={h.label} required maxLength={50} onChange={(e) => setHotspot(i, { label: e.target.value })} />
                </label>
              </div>
              <label className="admin-field">
                <span className="t-label-sm muted">단서 글 (숫자·글자 정보는 여기에)</span>
                <textarea
                  className="inspector__dialogue"
                  rows={2}
                  maxLength={500}
                  value={h.text}
                  onChange={(e) => setHotspot(i, { text: e.target.value })}
                />
              </label>
              <label className="admin-field">
                <span className="t-label-sm muted">확대 그림 key (없어도 돼요)</span>
                <input
                  className="admin-mono"
                  value={h.mediaKey}
                  pattern="scenes/[a-z0-9\-]+\.(webp|png|jpg)"
                  onChange={(e) => setHotspot(i, { mediaKey: e.target.value })}
                />
              </label>
              <div className="admin-row-actions">
                <MediaUploadButton
                  purpose="SCENE"
                  imageOnly
                  label="확대 그림 올리기"
                  disabled={!canEdit}
                  onUploaded={(key) => setHotspot(i, { mediaKey: key })}
                />
                <span className="t-caption muted admin-mono">
                  {h.x}, {h.y} · {h.width}×{h.height}
                </span>
                <button
                  type="button"
                  className="admin-button"
                  onClick={() => {
                    update({ ...form, hotspots: form.hotspots.filter((_, j) => j !== i) })
                    setSelected(null)
                  }}
                >
                  삭제
                </button>
              </div>
            </li>
          ))}
        </ol>

        <label className="inspector__switch">
          <input
            type="checkbox"
            role="switch"
            checked={form.lock !== null}
            disabled={published}
            onChange={(e) => {
              update({ ...form, lock: e.target.checked ? { ...NEW_LOCK } : null })
              setSelected(e.target.checked ? 'lock' : null)
            }}
          />
          <span>{form.lock ? '자물쇠 있음 (맞혀야 다음 장면)' : '자물쇠 없음'}</span>
          {published && <span className="t-caption muted">(공개된 회차는 자물쇠를 붙이거나 뗄 수 없어요)</span>}
        </label>

        {form.lock && (
          <div className={`investigation-editor__item ${selected === 'lock' ? 'is-selected' : ''}`}>
            <div className="inspector__row">
              <label className="admin-field">
                <span className="t-label-sm muted">형식</span>
                <select
                  value={form.lock.answerType}
                  onChange={(e) => setLock({ answerType: e.target.value as GraphLock['answerType'] })}
                >
                  <option value="DIGITS">숫자 (키패드)</option>
                  <option value="TEXT">글자</option>
                </select>
              </label>
              <label className="admin-field inspector__grow">
                <span className="t-label-sm muted">정답 (사용자에게는 보내지 않음)</span>
                <input
                  className="admin-mono"
                  value={form.lock.answer}
                  required
                  maxLength={30}
                  inputMode={form.lock.answerType === 'DIGITS' ? 'numeric' : 'text'}
                  onChange={(e) => setLock({ answer: e.target.value })}
                />
              </label>
            </div>
            <label className="admin-field">
              <span className="t-label-sm muted">안내 (입력 시트 제목)</span>
              <input
                value={form.lock.prompt}
                required
                maxLength={100}
                placeholder="예: 금고 비밀번호 4자리"
                onChange={(e) => setLock({ prompt: e.target.value })}
              />
            </label>
            <label className="admin-field">
              <span className="t-label-sm muted">힌트 · 한 줄에 하나, 순서대로 열림 (5개까지)</span>
              <textarea
                className="inspector__dialogue"
                rows={3}
                value={form.lock.hints}
                onChange={(e) => setLock({ hints: e.target.value })}
              />
            </label>
            <div className="admin-row-actions">
              <button type="button" className="admin-button" aria-pressed={lockMode} onClick={() => setLockMode((m) => !m)}>
                {lockMode ? '그림 위에서 끌어 자물쇠 영역 그리기…' : '자물쇠 영역 다시 그리기'}
              </button>
              <span className="t-caption muted admin-mono">
                {form.lock.x}, {form.lock.y} · {form.lock.width}×{form.lock.height}
              </span>
            </div>
            {lockProblem && <p className="t-caption admin-error">{lockProblem}</p>}
          </div>
        )}
      </fieldset>

      {outside.length > 0 && (
        <p className="t-caption admin-error">휴대폰에서 잘리거나 막대에 가릴 수 있는 영역: {outside.join(', ')}</p>
      )}
      {canEdit && (
        <div className="admin-form__actions">
          <button
            type="button"
            className="admin-button admin-button--primary"
            disabled={saving || !dirty || form.hotspots.some((h) => !h.label.trim())}
            onClick={save}
          >
            {saving ? '저장 중…' : '조사 저장'}
          </button>
          {dirty && <span className="t-caption muted">저장하지 않은 변경이 있어요</span>}
        </div>
      )}
      {error && (
        <p className="t-caption admin-error" role="alert">
          {error}
        </p>
      )}
    </section>
  )
}
