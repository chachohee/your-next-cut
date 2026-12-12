import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { readCaseNotes, writeCaseNotes, type CaseNotes } from '../../../api/caseNotes'
import type { Hotspot, Investigation } from '../../../api/types'
import { ClueZoom } from './ClueZoom'
import { coverRect, DEFAULT_IMAGE, type Size } from './coverRect'
import { LockSheet } from './LockSheet'
import { Sheet } from './Sheet'
import './Investigation.css'

type Props = {
  /** 수첩을 저장할 세션. 관리자 미리보기는 null → 저장하지 않음 */
  sessionId: number | null
  sceneId: number
  investigation: Investigation
  /** 지금 보이는 장면 그림. 영역을 그림 위 같은 자리에 두려고 원래 크기를 읽음 */
  imageUrl: string | null
  busy: boolean
  /** 자물쇠가 없는 장면에서 다음으로: 선택지가 있으면 선택 화면, 없으면 자동 진행 */
  onContinue: () => void
  continueLabel: string
  onUnlock: (answer: string) => Promise<boolean>
  /** 대사 다시 보기 */
  onReread?: () => void
}

type Rect = { left: number; top: number; width: number; height: number }

type Open = { kind: 'clue'; hotspot: Hotspot; stage: Rect; spot: Rect; isNew: boolean } | { kind: 'notes' } | { kind: 'hints' } | { kind: 'lock' } | null

/**
 * 조사 모드 (investigation.md 3장, wireframe.md 조사 장면). 대사를 다 본 뒤 그림을 눌러 단서를 찾음.
 * 영역은 찾기 전후 모두 그림에 표시하지 않음(몰입, 2026-12-12 피드백). PC는 마우스를 올리면 살짝 빛남, 누르면 그림이 그 물건 쪽으로 확대(ClueZoom, 2026-12-12 2차 피드백). 찾은 개수는 아래 막대, 내용은 수첩. 영역은 진짜 버튼이라 키보드(Tab)·화면 읽기 프로그램으로도 찾을 수 있음
 */
export function InvestigationView(props: Props) {
  const { sessionId, sceneId, investigation, imageUrl, busy, onContinue, continueLabel, onUnlock, onReread } = props
  const { hotspots, lock } = investigation
  const layerRef = useRef<HTMLDivElement>(null)
  const [box, setBox] = useState<Size | null>(null)
  const [image, setImage] = useState<Size>(DEFAULT_IMAGE)
  const [notes, setNotes] = useState<CaseNotes>(() =>
    sessionId === null ? { found: [], hints: 0 } : readCaseNotes(sessionId, sceneId),
  )
  const [open, setOpen] = useState<Open>(null)

  // 화면 크기: 회전·주소창 접힘에도 다시 계산
  useLayoutEffect(() => {
    const layer = layerRef.current
    if (!layer) return
    const measure = () => setBox({ width: layer.clientWidth, height: layer.clientHeight })
    measure()
    const observer = new ResizeObserver(measure)
    observer.observe(layer)
    return () => observer.disconnect()
  }, [])

  // 그림 원래 크기 (이미 받아 둔 그림이라 바로 옴). 못 받으면 9:16으로 계산
  useEffect(() => {
    if (!imageUrl) return
    const probe = new Image()
    probe.onload = () => {
      if (probe.naturalWidth > 0) setImage({ width: probe.naturalWidth, height: probe.naturalHeight })
    }
    probe.src = imageUrl
  }, [imageUrl])

  const save = (next: CaseNotes) => {
    setNotes(next)
    if (sessionId !== null) writeCaseNotes(sessionId, sceneId, next)
  }

  const look = (hotspot: Hotspot) => {
    const layer = layerRef.current
    if (!layer || !box) return
    const isNew = !notes.found.includes(hotspot.no)
    if (isNew) save({ ...notes, found: [...notes.found, hotspot.no] })
    const { left, top, width, height } = layer.getBoundingClientRect()
    setOpen({ kind: 'clue', hotspot, stage: { left, top, width, height }, spot: coverRect(hotspot, image, box), isNew })
  }

  const found = hotspots.filter((h) => notes.found.includes(h.no))
  const hints = lock?.hints ?? []

  return (
    <>
      <div ref={layerRef} className="case-layer">
        {box &&
          hotspots.map((hotspot) => {
            const rect = coverRect(hotspot, image, box)
            const seen = notes.found.includes(hotspot.no)
            return (
              <button
                key={hotspot.no}
                type="button"
                className="case-spot"
                style={rect}
                onClick={() => look(hotspot)}
                aria-label={`${hotspot.label} 살펴보기${seen ? ' (찾음)' : ''}`}
              />
            )
          })}
        {box && lock && (
          <button
            type="button"
            className="case-spot is-lock"
            style={coverRect(lock, image, box)}
            onClick={() => setOpen({ kind: 'lock' })}
            aria-label={`${lock.prompt} 열어 보기`}
          />
        )}
      </div>

      <nav className="case-bar" aria-label="조사">
        <p className="case-bar__count t-label-sm" aria-live="polite">
          단서{' '}
          {/* 찾을 때마다 숫자가 톡 튐: key가 바뀌면 애니메이션을 다시 시작 */}
          <span key={found.length} className={found.length > 0 ? 'case-bar__found' : undefined}>
            {found.length}
          </span>{' '}
          / {hotspots.length}
        </p>
        <div className="case-bar__actions">
          {onReread && (
            <button type="button" className="case-bar__button" onClick={onReread}>
              대사
            </button>
          )}
          <button type="button" className="case-bar__button" onClick={() => setOpen({ kind: 'notes' })}>
            수첩
          </button>
          {hints.length > 0 && (
            <button type="button" className="case-bar__button" onClick={() => setOpen({ kind: 'hints' })}>
              힌트
            </button>
          )}
          {lock ? (
            <button type="button" className="case-bar__button is-main" onClick={() => setOpen({ kind: 'lock' })}>
              자물쇠
            </button>
          ) : (
            <button type="button" className="case-bar__button is-main" onClick={onContinue} disabled={busy}>
              {continueLabel}
            </button>
          )}
        </div>
      </nav>

      {open?.kind === 'clue' && (
        <ClueZoom
          hotspot={open.hotspot}
          imageUrl={imageUrl}
          stage={open.stage}
          spot={open.spot}
          isNew={open.isNew}
          onClose={() => setOpen(null)}
        />
      )}

      {open?.kind === 'notes' && (
        <Sheet label="NOTES" title="수첩" onClose={() => setOpen(null)}>
          {found.length === 0 ? (
            <p className="t-body muted">아직 찾은 단서가 없다. 그림을 눌러 살펴보자.</p>
          ) : (
            <ul className="case-notes">
              {found.map((h) => (
                <li key={h.no}>
                  <p className="t-body-strong">{h.label}</p>
                  {h.text && <p className="t-body muted">{h.text}</p>}
                </li>
              ))}
            </ul>
          )}
        </Sheet>
      )}

      {open?.kind === 'hints' && (
        <Sheet label="HINT" title="힌트" onClose={() => setOpen(null)}>
          <ol className="case-hints">
            {hints.slice(0, notes.hints).map((hint, i) => (
              <li key={i} className="t-body">
                {hint}
              </li>
            ))}
          </ol>
          {notes.hints < hints.length ? (
            <button type="button" className="chip" onClick={() => save({ ...notes, hints: notes.hints + 1 })}>
              힌트 {notes.hints + 1} 보기 ({notes.hints + 1} / {hints.length})
            </button>
          ) : (
            <p className="t-caption muted">힌트를 모두 봤어요.</p>
          )}
        </Sheet>
      )}

      {open?.kind === 'lock' && lock && (
        <LockSheet lock={lock} busy={busy} onTry={onUnlock} onClose={() => setOpen(null)} />
      )}
    </>
  )
}
