import { useEffect, useRef, useState } from 'react'
import type { Hotspot } from '../../../api/types'

/** 확대·축소 시간 (CSS --clue-zoom-ms와 같게) */
const ZOOM_MS = 420

type Rect = { left: number; top: number; width: number; height: number }

type Props = {
  hotspot: Hotspot
  /** 장면 그림. 없으면(영상 장면 등) 확대 없이 카드만 */
  imageUrl: string | null
  /** 장면이 그려진 자리 (화면 기준). PC에서는 가운데 기둥이라 화면 전체와 다름 */
  stage: Rect
  /** 단서 영역 (장면 기준 px, coverRect 결과) */
  spot: Rect
  /** 처음 찾은 단서면 "새 단서" */
  isNew: boolean
  onClose: () => void
}

/**
 * 단서 확대 (2026-12-12 피드백: 아래 시트는 그림에서 눈이 떨어져 몰입이 깨짐).
 * 장면 그림을 단서 영역 쪽으로 키워 그 물건이 화면 위쪽을 채우게 하고, 단서 글은 아래 카드에.
 * 새 그림 없이 지금 장면 그림을 키움. 단서별 확대 그림(hotspot.mediaUrl)이 있으면 카드에 같이 보여 줌.
 * <dialog>.showModal()이라 뒤 화면은 눌리지 않고, 포커스가 안에서만 돌고, Esc로 닫힘. 움직임 줄이기면 바로 확대된 상태로
 */
export function ClueZoom({ hotspot, imageUrl, stage, spot, isNew, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const closing = useRef(false)
  const [zoomed, setZoomed] = useState(false)
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog && !dialog.open) dialog.showModal()
    // 처음 한 프레임은 원래 크기로 그린 뒤 확대해야 전환이 보임
    let second = 0
    const first = requestAnimationFrame(() => {
      second = requestAnimationFrame(() => setZoomed(true))
    })
    return () => {
      cancelAnimationFrame(first)
      cancelAnimationFrame(second)
    }
  }, [])

  const close = () => {
    if (closing.current) return
    closing.current = true
    if (reduceMotion || !imageUrl) {
      onClose()
      return
    }
    setZoomed(false)
    window.setTimeout(onClose, ZOOM_MS)
  }

  return (
    <dialog
      ref={dialogRef}
      className={`clue-zoom ${zoomed ? 'is-zoomed' : ''}`}
      aria-labelledby="clue-zoom-title"
      onCancel={(event) => {
        event.preventDefault()
        close()
      }}
      onClick={(event) => {
        // PC: 장면 기둥 바깥(어두운 곳)을 눌러도 닫힘
        if (event.target === event.currentTarget) close()
      }}
    >
      <div className="clue-zoom__stage" style={stage} onClick={close}>
        {imageUrl && (
          <div className="clue-zoom__picture" style={{ transform: zoomed ? zoomTransform(stage, spot) : 'none' }}>
            <img src={imageUrl} alt="" />
          </div>
        )}
        <div className="clue-zoom__card" onClick={(event) => event.stopPropagation()}>
          <p className="t-label clue-zoom__label">{isNew ? `새 단서 · CLUE ${hotspot.no}` : `CLUE ${hotspot.no}`}</p>
          <h2 id="clue-zoom-title" className="t-display-md">
            {hotspot.label}
          </h2>
          {hotspot.mediaUrl && <img className="case-sheet__image" src={hotspot.mediaUrl} alt="" />}
          {hotspot.text && <p className="t-body case-sheet__text">{hotspot.text}</p>}
          <button type="button" className="chip clue-zoom__close" onClick={close} autoFocus>
            닫기
          </button>
        </div>
      </div>
    </dialog>
  )
}

/**
 * 단서 영역이 장면 위쪽(카드에 가리지 않는 곳)을 채우도록 키우고 옮김. 원점은 장면 왼쪽 위.
 * 너무 작은 영역을 끝까지 키우면 흐려지므로 최대 3.2배, 그림 가장자리 밖(빈 곳)은 보이지 않게 이동을 제한
 */
function zoomTransform(stage: Rect, spot: Rect) {
  const { width: W, height: H } = stage
  const scale = clamp(Math.min((W * 0.84) / spot.width, (H * 0.46) / spot.height), 1, 3.2)
  const centerX = spot.left + spot.width / 2
  const centerY = spot.top + spot.height / 2
  const x = clamp(W / 2 - centerX * scale, W - W * scale, 0)
  const y = clamp(H * 0.3 - centerY * scale, H - H * scale, 0)
  return `translate(${x}px, ${y}px) scale(${scale})`
}

const clamp = (value: number, min: number, max: number) => Math.min(Math.max(value, min), max)
