import { useEffect, useRef, useState, type FormEvent } from 'react'
import {
  changeStartScene,
  errorMessage,
  createChoice,
  deleteChoice,
  deleteScene,
  reorderChoices,
  updateChoice,
  updateScene,
} from '../api'
import type { EndingResult, EpisodeGraph, GraphChoice, GraphScene, SceneRequest } from '../types'
import { MediaUploadButton } from '../MediaUploadButton'
import { InvestigationEditor } from './InvestigationEditor'
import { formatDialogue, hasDanglingImage, parseDialogue } from './layout'

type Props = {
  graph: EpisodeGraph
  scene: GraphScene
  /** 작품 편집 권한 */
  canEdit: boolean
  /** 저장·삭제 뒤 그래프와 검증 결과를 다시 불러옴 */
  onChanged: (selectId?: number | null) => Promise<void>
  /** 저장하지 않은 입력이 있는지 (다른 장면을 고를 때 확인) */
  onDirtyChange: (dirty: boolean) => void
  /** 저장 결과. 저장하면 패널이 서버 값으로 다시 그려져서 위쪽 바에 보여줌 */
  notify: (text: string) => void
}

type Form = {
  code: string
  summary: string
  mediaKey: string
  dialogue: string
  nextSceneId: string
  isEnding: boolean
  endingTitle: string
  endingHint: string
  endingResult: '' | EndingResult
  hidden: boolean
  /** 회차 결말(다음 화에 계속, P-22) */
  episodeEnd: boolean
}

const RESULTS: { value: EndingResult; label: string }[] = [
  { value: 'CORRECT', label: '정답 ✓' },
  { value: 'PARTIAL', label: '부분 정답 △' },
  { value: 'WRONG', label: '오답 ✗' },
]

const toForm = (s: GraphScene): Form => ({
  code: s.code,
  summary: s.summary ?? '',
  mediaKey: s.mediaKey ?? '',
  dialogue: formatDialogue(s.dialogue),
  nextSceneId: s.nextSceneId === null ? '' : String(s.nextSceneId),
  isEnding: s.isEnding,
  endingTitle: s.endingTitle ?? '',
  endingHint: s.endingHint ?? '',
  endingResult: s.endingResult ?? '',
  hidden: s.isHiddenEnding,
  episodeEnd: s.isEpisodeEnd,
})

const blankToNull = (v: string) => (v.trim() === '' ? null : v.trim())

const toRequest = (f: Form): SceneRequest => ({
  code: f.code.trim(),
  summary: blankToNull(f.summary),
  dialogue: parseDialogue(f.dialogue),
  mediaKey: blankToNull(f.mediaKey),
  nextSceneId: f.isEnding || f.nextSceneId === '' ? null : Number(f.nextSceneId),
  ending: f.isEnding
    ? {
        title: f.endingTitle.trim(),
        hint: blankToNull(f.endingHint),
        result: f.endingResult || null,
        hidden: f.hidden,
        episodeEnd: f.episodeEnd,
      }
    : null,
})

const sceneName = (s: GraphScene) => `${s.code}${s.summary ? ` · ${s.summary}` : ''}`

type Message = { error: boolean; text: string } | null

/** 로컬에는 미디어 파일이 없을 수 있어 깨진 그림 대신 안내 */
function MediaPreview({ scene }: { scene: GraphScene }) {
  const [failed, setFailed] = useState(false)
  if (!scene.mediaUrl) return null
  if (failed) return <p className="t-caption muted">미디어 파일을 불러오지 못했어요. ({scene.mediaKey})</p>
  return (
    <div className="inspector__media">
      {scene.mediaType === 'VIDEO' ? (
        <video src={scene.mediaUrl} muted controls preload="metadata" aria-label={`${scene.code} 영상`} onError={() => setFailed(true)} />
      ) : (
        <img src={scene.mediaUrl} alt={`${scene.code} 장면 이미지`} onError={() => setFailed(true)} />
      )}
    </div>
  )
}

function Feedback({ message }: { message: Message }) {
  if (!message) return null
  return (
    <p className={`t-caption ${message.error ? 'admin-error' : 'muted'}`} role={message.error ? 'alert' : 'status'}>
      {message.text}
    </p>
  )
}

function ChoiceRow({
  choice,
  index,
  count,
  targets,
  structureLocked,
  canEdit,
  onMove,
  onChanged,
}: {
  choice: GraphChoice
  index: number
  count: number
  targets: GraphScene[]
  structureLocked: boolean
  canEdit: boolean
  onMove: (from: number, to: number) => void
  onChanged: () => Promise<void>
}) {
  const [label, setLabel] = useState(choice.label)
  const [to, setTo] = useState(String(choice.toSceneId))
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<Message>(null)
  const dirty = label.trim() !== choice.label || to !== String(choice.toSceneId)

  const run = async (action: () => Promise<void>) => {
    setBusy(true)
    setMessage(null)
    try {
      await action()
      await onChanged()
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
      setBusy(false)
    }
  }

  return (
    <li className="choice-row">
      <div className="choice-row__main">
        <span className="t-label-sm choice-row__key" aria-hidden="true">
          {choice.choiceKey}
        </span>
        <input
          aria-label={`선택지 ${choice.choiceKey} 문구`}
          value={label}
          maxLength={100}
          readOnly={!canEdit}
          onChange={(e) => setLabel(e.target.value)}
        />
        <select
          aria-label={`선택지 ${choice.choiceKey}이(가) 가는 장면`}
          value={to}
          disabled={!canEdit || structureLocked}
          onChange={(e) => setTo(e.target.value)}
        >
          {targets.map((s) => (
            <option key={s.id} value={s.id}>
              → {s.code}
            </option>
          ))}
        </select>
      </div>
      {canEdit && (
        <div className="admin-row-actions">
          {dirty && (
            <button
              type="button"
              className="admin-button admin-button--primary"
              disabled={busy || label.trim() === ''}
              onClick={() => run(() => updateChoice(choice.id, Number(to), label.trim()))}
            >
              저장
            </button>
          )}
          {!structureLocked && (
            <>
              <button
                type="button"
                className="admin-button"
                aria-label={`선택지 ${choice.choiceKey} 위로`}
                disabled={busy || index === 0}
                onClick={() => onMove(index, index - 1)}
              >
                ↑
              </button>
              <button
                type="button"
                className="admin-button"
                aria-label={`선택지 ${choice.choiceKey} 아래로`}
                disabled={busy || index === count - 1}
                onClick={() => onMove(index, index + 1)}
              >
                ↓
              </button>
              <button
                type="button"
                className="admin-button"
                disabled={busy}
                onClick={() => {
                  if (window.confirm(`선택지 ${choice.choiceKey} "${choice.label}"을(를) 지울까요?`)) {
                    run(() => deleteChoice(choice.id))
                  }
                }}
              >
                삭제
              </button>
            </>
          )}
        </div>
      )}
      <Feedback message={message} />
    </li>
  )
}

function Choices({
  scene,
  graph,
  canEdit,
  structureLocked,
  onChanged,
}: {
  scene: GraphScene
  graph: EpisodeGraph
  canEdit: boolean
  structureLocked: boolean
  onChanged: () => Promise<void>
}) {
  const choices = graph.choices.filter((c) => c.fromSceneId === scene.id).sort((a, b) => a.sortOrder - b.sortOrder)
  const targets = graph.scenes.filter((s) => s.id !== scene.id)
  const [message, setMessage] = useState<Message>(null)
  const [saving, setSaving] = useState(false)

  const move = async (from: number, to: number) => {
    const ids = choices.map((c) => c.id)
    const [moved] = ids.splice(from, 1)
    ids.splice(to, 0, moved)
    setMessage(null)
    try {
      await reorderChoices(scene.id, ids)
      await onChanged()
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
    }
  }

  const add = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const formElement = event.currentTarget
    const form = new FormData(formElement)
    setSaving(true)
    setMessage(null)
    try {
      await createChoice(scene.id, Number(form.get('to')), String(form.get('label')).trim())
      formElement.reset()
      await onChanged()
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="inspector-section" aria-labelledby="choices-title">
      <h3 id="choices-title" className="t-label-sm muted">
        선택지 · {choices.length}
      </h3>
      {choices.length === 0 && <p className="t-caption muted">선택지가 없어요. 엔딩이 아니면 선택지나 자동 진행이 있어야 해요.</p>}
      <ol className="choice-list">
        {choices.map((choice, i) => (
          <ChoiceRow
            key={`${choice.id}-${choice.label}-${choice.toSceneId}`}
            choice={choice}
            index={i}
            count={choices.length}
            targets={targets}
            structureLocked={structureLocked}
            canEdit={canEdit}
            onMove={move}
            onChanged={onChanged}
          />
        ))}
      </ol>
      {canEdit && !structureLocked && !scene.isEnding && scene.nextSceneId === null && targets.length > 0 && (
        <form className="choice-add" onSubmit={add}>
          <input name="label" aria-label="새 선택지 문구" placeholder="새 선택지 문구" required maxLength={100} />
          <select name="to" aria-label="새 선택지가 가는 장면" required defaultValue="">
            <option value="" disabled>
              가는 장면
            </option>
            {targets.map((s) => (
              <option key={s.id} value={s.id}>
                → {sceneName(s)}
              </option>
            ))}
          </select>
          <button type="submit" className="admin-button" disabled={saving}>
            + 선택지 추가
          </button>
        </form>
      )}
      <Feedback message={message} />
    </section>
  )
}

/** 오른쪽 패널: 고른 장면 편집 (Figma 08 오른쪽). 저장 버튼으로 화면 값을 통째로 보냄 */
export function SceneInspector({ graph, scene, canEdit, onChanged, onDirtyChange, notify }: Props) {
  const [form, setForm] = useState(() => toForm(scene))
  const dialogueRef = useRef<HTMLTextAreaElement>(null)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState<Message>(null)
  const published = graph.status === 'PUBLISHED'
  // 공개된 회차는 문구·미디어만 (api.md 4.1)
  const structureLocked = published
  const hasChoices = graph.choices.some((c) => c.fromSceneId === scene.id)
  const dirty = JSON.stringify(toRequest(form)) !== JSON.stringify(toRequest(toForm(scene)))
  // 조사 편집은 따로 저장 → 둘 중 하나라도 저장 전이면 다른 장면으로 옮길 때 확인
  const [investigationDirty, setInvestigationDirty] = useState(false)

  useEffect(() => {
    onDirtyChange(dirty || investigationDirty)
  }, [dirty, investigationDirty, onDirtyChange])

  const set = <K extends keyof Form>(key: K, value: Form[K]) => {
    setForm((f) => ({ ...f, [key]: value }))
    setMessage(null)
  }

  const save = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setSaving(true)
    setMessage(null)
    try {
      await updateScene(scene.id, toRequest(form))
      onDirtyChange(false)
      notify(`${form.code.trim()} 장면을 저장했어요.`)
      await onChanged()
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
    } finally {
      setSaving(false)
    }
  }

  const runAction = async (action: () => Promise<void>, selectAfter?: number | null) => {
    setMessage(null)
    try {
      await action()
      await onChanged(selectAfter)
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
    }
  }

  const others = graph.scenes.filter((s) => s.id !== scene.id)
  const dialogueLines = parseDialogue(form.dialogue).length

  /** 커서가 있는 대사 줄 앞에 그림·음성 줄을 넣음: 그 대사부터 이 그림 / 그 대사의 음성 */
  const insertImageLine = (key: string) => {
    const text = form.dialogue
    const cursor = dialogueRef.current?.selectionStart ?? text.length
    const lineStart = text.lastIndexOf('\n', cursor - 1) + 1
    const atEnd = text.trim().length === 0 || lineStart >= text.length
    const insert = atEnd ? `${text.length > 0 && !text.endsWith('\n') ? '\n' : ''}[${key}]\n` : `[${key}]\n`
    const at = atEnd ? text.length : lineStart
    set('dialogue', text.slice(0, at) + insert + text.slice(at))
  }

  return (
    <div className="inspector">
      <header className="inspector__header">
        <p className="t-label-sm admin-error">
          SCENE · {scene.code}
          {scene.id === graph.startSceneId && ' · 시작 장면'}
        </p>
        <h2 className="graph-heading">{scene.isEnding ? scene.endingTitle || scene.code : scene.summary || scene.code}</h2>
      </header>

      <form className="inspector__form" onSubmit={save}>
        <fieldset className="admin-plain-fieldset inspector__fields" disabled={!canEdit}>
          <div className="inspector__row">
            <label className="admin-field">
              <span className="t-label-sm muted">장면 번호</span>
              <input
                className="admin-mono"
                value={form.code}
                required
                pattern="[A-Z0-9][A-Z0-9\-]{0,19}"
                title="영문 대문자·숫자·-로 20자까지 (예: S2-A)"
                readOnly={structureLocked}
                onChange={(e) => set('code', e.target.value.toUpperCase())}
              />
            </label>
            <label className="admin-field inspector__grow">
              <span className="t-label-sm muted">요약 (에디터에만 보임)</span>
              <input value={form.summary} maxLength={255} onChange={(e) => set('summary', e.target.value)} />
            </label>
          </div>

          <label className="admin-field">
            <span className="t-label-sm muted">미디어 key</span>
            <input
              className="admin-mono"
              value={form.mediaKey}
              placeholder="예: scenes/s4b-password.webp"
              pattern="scenes/[a-z0-9\-]+\.(webp|png|jpg|mp4)"
              title="scenes/이름.webp|png|jpg|mp4 (영문 소문자·숫자·-)"
              onChange={(e) => set('mediaKey', e.target.value)}
            />
          </label>
          <MediaUploadButton purpose="SCENE" disabled={!canEdit} onUploaded={(key) => set('mediaKey', key)} />
          {scene.mediaKey === blankToNull(form.mediaKey) && <MediaPreview scene={scene} />}

          <label className="admin-field">
            <span className="t-label-sm muted">대사 · {dialogueLines}줄 (50줄까지)</span>
            <textarea
              ref={dialogueRef}
              className="inspector__dialogue"
              value={form.dialogue}
              rows={6}
              onChange={(e) => set('dialogue', e.target.value)}
            />
            <span className="t-caption muted">
              한 줄에 하나씩 "화자: 대사". 화자 없이 쓰면 내레이션이에요. [scenes/이름.webp]만 있는 줄을 넣으면 다음 대사부터 그
              그림으로 바뀌고, [scenes/이름.m4a] 줄은 바로 다음 대사 한 줄의 음성이에요. 대사 카드 대신 연출로
              보여주려면 줄 앞에 붙이세요: [그림만] 그림 설명 / [알림] 보낸 사람: 내용 / [큰글자] 글자 / [제목] 부제 / [검색] 검색어
            </span>
            {hasDanglingImage(form.dialogue) && (
              <span className="t-caption admin-error">마지막 그림·음성 줄 뒤에 대사가 없어요. 저장하면 이 줄은 빠져요.</span>
            )}
          </label>
          <MediaUploadButton
            purpose="SCENE"
            imageOnly
            label="대사에 그림 넣기"
            disabled={!canEdit}
            onUploaded={insertImageLine}
          />
          <MediaUploadButton
            purpose="SCENE"
            audioOnly
            label="대사에 음성 넣기"
            disabled={!canEdit}
            onUploaded={insertImageLine}
          />

          <label className="inspector__switch">
            <input
              type="checkbox"
              role="switch"
              checked={form.isEnding}
              disabled={structureLocked || (!form.isEnding && hasChoices)}
              onChange={(e) => set('isEnding', e.target.checked)}
            />
            <span>{form.isEnding ? '엔딩 장면' : '일반 장면'}</span>
            {!form.isEnding && hasChoices && <span className="t-caption muted">(선택지를 지워야 엔딩으로 바꿀 수 있어요)</span>}
          </label>

          {form.isEnding ? (
            <div className="inspector__ending">
              <label className="admin-field">
                <span className="t-label-sm muted">엔딩 제목</span>
                <input value={form.endingTitle} required maxLength={100} onChange={(e) => set('endingTitle', e.target.value)} />
              </label>
              <label className="admin-field">
                <span className="t-label-sm muted">힌트 (도감에서 못 본 엔딩에 보임)</span>
                <input value={form.endingHint} maxLength={255} onChange={(e) => set('endingHint', e.target.value)} />
              </label>
              <div className="inspector__row">
                <label className="admin-field">
                  <span className="t-label-sm muted">판정</span>
                  <select
                    value={form.endingResult}
                    disabled={structureLocked}
                    onChange={(e) => set('endingResult', e.target.value as Form['endingResult'])}
                  >
                    <option value="">판정 없음</option>
                    {RESULTS.map((r) => (
                      <option key={r.value} value={r.value}>
                        {r.label}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="admin-tag inspector__hidden">
                  <input
                    type="checkbox"
                    checked={form.hidden}
                    disabled={structureLocked}
                    onChange={(e) => set('hidden', e.target.checked)}
                  />
                  숨은 엔딩
                </label>
                <label className="admin-tag inspector__hidden">
                  <input
                    type="checkbox"
                    checked={form.episodeEnd}
                    disabled={structureLocked}
                    onChange={(e) => set('episodeEnd', e.target.checked)}
                  />
                  회차 결말 (다음 화에 계속)
                </label>
              </div>
            </div>
          ) : (
            !hasChoices && (
              <label className="admin-field">
                <span className="t-label-sm muted">자동 진행 (선택지 없이 넘어갈 장면)</span>
                <select value={form.nextSceneId} disabled={structureLocked} onChange={(e) => set('nextSceneId', e.target.value)}>
                  <option value="">없음 (선택지를 추가해요)</option>
                  {others.map((s) => (
                    <option key={s.id} value={s.id}>
                      → {sceneName(s)}
                    </option>
                  ))}
                </select>
              </label>
            )
          )}

          {canEdit && (
            <div className="admin-form__actions">
              <button type="submit" className="admin-button admin-button--primary" disabled={saving || !dirty}>
                {saving ? '저장 중…' : '장면 저장'}
              </button>
              {dirty && <span className="t-caption muted">저장하지 않은 변경이 있어요</span>}
            </div>
          )}
          <Feedback message={message} />
        </fieldset>
      </form>

      {!scene.isEnding && (hasChoices || form.nextSceneId === '') && (
        <Choices
          scene={scene}
          graph={graph}
          canEdit={canEdit}
          structureLocked={structureLocked}
          onChanged={() => onChanged()}
        />
      )}

      {!scene.isEnding && (
        <InvestigationEditor
          graph={graph}
          scene={scene}
          canEdit={canEdit}
          onChanged={() => onChanged()}
          onDirtyChange={setInvestigationDirty}
          notify={notify}
        />
      )}

      {canEdit && !structureLocked && (
        <div className="inspector__danger">
          {scene.id !== graph.startSceneId && (
            <button
              type="button"
              className="admin-button"
              onClick={() => runAction(() => changeStartScene(graph.episodeId, scene.id))}
            >
              시작 장면으로
            </button>
          )}
          <button
            type="button"
            className="admin-button"
            onClick={() => {
              if (window.confirm(`${scene.code} 장면을 지울까요? 이 장면으로 오가는 선택지와 자동 진행 연결도 같이 지워져요.`)) {
                runAction(() => deleteScene(scene.id), scene.id === graph.startSceneId ? null : graph.startSceneId)
              }
            }}
          >
            장면 삭제
          </button>
        </div>
      )}
      {published && <p className="t-caption muted">공개된 회차라 대사·문구·미디어만 고칠 수 있어요.</p>}
    </div>
  )
}
