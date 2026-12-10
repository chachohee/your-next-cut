import { useEffect, useRef, useState } from 'react'
import type { EpisodeGraph } from '../types'
import { NODE_HEIGHT, NODE_WIDTH, type Layout } from './layout'

type Props = {
  graph: EpisodeGraph
  layout: Layout
  selectedId: number | null
  onSelect: (sceneId: number) => void
}

/** 선 하나: 오른쪽 가운데 → 다음 노드 왼쪽 가운데, 가운데에서 꺾이는 곡선 */
function edgePath(x1: number, y1: number, x2: number, y2: number) {
  const mid = x2 > x1 ? (x1 + x2) / 2 : x1 + 40 // 뒤로 가는 선(순환)은 바깥으로 돌아가게
  const back = x2 > x1 ? mid : x2 - 40
  return `M ${x1} ${y1} C ${mid} ${y1}, ${back} ${y2}, ${x2} ${y2}`
}

/**
 * 스토리 그래프 (Figma 08 가운데). 노드는 버튼이라 Tab·Enter로 고를 수 있음.
 * 선과 선택지 문구는 그림이라 스크린 리더에는 오른쪽 패널의 선택지 목록으로 전달
 */
/** 캔버스 너비에 맞춰 줄임. 너무 작아지면 글자를 못 읽으니 65%까지만, 그보다 넓으면 가로 스크롤 */
const MIN_SCALE = 0.65

function useFitScale(contentWidth: number) {
  const ref = useRef<HTMLDivElement>(null)
  const [available, setAvailable] = useState<number | null>(null)
  useEffect(() => {
    const element = ref.current
    if (!element) return
    const observer = new ResizeObserver(([entry]) => setAvailable(entry.contentRect.width))
    observer.observe(element)
    return () => observer.disconnect()
  }, [])
  const scale = available === null ? 1 : Math.max(MIN_SCALE, Math.min(1, available / contentWidth))
  return { ref, scale }
}

export function GraphCanvas({ graph, layout, selectedId, onSelect }: Props) {
  const pos = layout.positions
  const { ref, scale } = useFitScale(layout.width)
  return (
    <div ref={ref} className="graph-canvas__fit">
      <div style={{ width: layout.width * scale, height: layout.height * scale }}>
        <div
          className="graph-canvas__board"
          style={{ width: layout.width, height: layout.height, transform: `scale(${scale})` }}
        >
          <svg className="graph-canvas__edges" width={layout.width} height={layout.height} aria-hidden="true">
            {layout.edges.map((e) => {
              const from = pos.get(e.from)
              const to = pos.get(e.to)
              if (!from || !to) return null
              const selected = e.from === selectedId
              return (
                <path
                  key={e.key}
                  d={edgePath(from.x + NODE_WIDTH, from.y + NODE_HEIGHT / 2, to.x, to.y + NODE_HEIGHT / 2)}
                  className={`graph-edge${selected ? ' is-selected' : ''}${e.label === null ? ' is-auto' : ''}`}
                />
              )
            })}
          </svg>
          {layout.edges.map((e) => {
            const from = pos.get(e.from)
            const to = pos.get(e.to)
            if (!from || !to || e.label === null) return null
            return (
              <span
                key={`label-${e.key}`}
                aria-hidden="true"
                className={`graph-edge-label${e.from === selectedId ? ' is-selected' : ''}`}
                style={{
                  left: (from.x + NODE_WIDTH + to.x) / 2,
                  top: (from.y + to.y) / 2 + NODE_HEIGHT / 2,
                }}
              >
                {e.label}
              </span>
            )
          })}
          {graph.scenes.map((scene) => {
            const p = pos.get(scene.id)
            if (!p) return null
            const merge = layout.merges.has(scene.id)
            const classes = [
              'graph-node',
              scene.isEnding && 'is-ending',
              merge && 'is-merge',
              layout.unreachable.has(scene.id) && 'is-unreachable',
              scene.id === selectedId && 'is-selected',
            ]
              .filter(Boolean)
              .join(' ')
            return (
              <button
                key={scene.id}
                type="button"
                className={classes}
                style={{ left: p.x, top: p.y, width: NODE_WIDTH, height: NODE_HEIGHT }}
                aria-pressed={scene.id === selectedId}
                onClick={() => onSelect(scene.id)}
              >
                <span className="graph-node__code">
                  {scene.code}
                  {scene.id === graph.startSceneId && <span className="graph-node__tag">시작</span>}
                  {merge && <span className="graph-node__tag">합류</span>}
                  {!scene.mediaKey && (
                    <span className="graph-node__alert" title="미디어 없음">
                      !<span className="visually-hidden">미디어 없음</span>
                    </span>
                  )}
                  {layout.unreachable.has(scene.id) && <span className="visually-hidden">(시작에서 갈 수 없음)</span>}
                </span>
                <span className="graph-node__summary">{scene.isEnding ? scene.endingTitle || scene.summary : scene.summary || '요약 없음'}</span>
              </button>
            )
          })}
        </div>
      </div>
    </div>
  )
}
