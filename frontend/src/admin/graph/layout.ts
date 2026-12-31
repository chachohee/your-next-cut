import type { LineEffect } from '../../api/types'
import type { EpisodeGraph } from '../types'

/**
 * 노드 자동 배치. 좌표는 저장하지 않음 (api.md 4.1: 장면이 10개 안팎이라 충분).
 * - 열: 시작 장면에서 가장 긴 경로의 길이 → 합류 장면이 앞쪽 가지보다 오른쪽에 옴
 * - 행: 앞 열의 부모 위치 평균(바리센터)으로 정렬해 선이 덜 꼬이게
 * - 시작에서 못 가는 장면은 맨 오른쪽 열에 따로 (검증 ALL_REACHABLE 실패로도 보임)
 */
export const NODE_WIDTH = 132
export const NODE_HEIGHT = 58
const COLUMN_GAP = 64
const ROW_GAP = 34
const PADDING = 28

export type Edge = {
  key: string
  from: number
  to: number
  /** 선택지 문구. 자동 진행이면 null */
  label: string | null
}

export type NodePosition = { x: number; y: number; column: number }

export type Layout = {
  positions: Map<number, NodePosition>
  edges: Edge[]
  /** 들어오는 선이 2개 이상 (Figma의 "합류") */
  merges: Set<number>
  unreachable: Set<number>
  width: number
  height: number
}

export function edgesOf(graph: EpisodeGraph): Edge[] {
  const choices = [...graph.choices]
    .sort((a, b) => a.sortOrder - b.sortOrder)
    .map((c) => ({ key: `c${c.id}`, from: c.fromSceneId, to: c.toSceneId, label: c.label }))
  const autos = graph.scenes
    .filter((s) => s.nextSceneId !== null)
    .map((s) => ({ key: `n${s.id}`, from: s.id, to: s.nextSceneId as number, label: null }))
  return [...choices, ...autos]
}

export function layoutGraph(graph: EpisodeGraph): Layout {
  const ids = graph.scenes.map((s) => s.id)
  const edges = edgesOf(graph)
  const depth = new Map<number, number>()

  if (graph.startSceneId !== null) {
    depth.set(graph.startSceneId, 0)
    // 가장 긴 경로: 장면 수만큼만 반복해 순환이 있어도 끝남
    for (let round = 0; round < ids.length; round++) {
      let changed = false
      for (const e of edges) {
        const d = depth.get(e.from)
        if (d === undefined || d + 1 >= ids.length) continue
        if (d + 1 > (depth.get(e.to) ?? -1)) {
          depth.set(e.to, d + 1)
          changed = true
        }
      }
      if (!changed) break
    }
  }

  const unreachable = new Set(ids.filter((id) => !depth.has(id)))
  const lastColumn = depth.size === 0 ? 0 : Math.max(...depth.values()) + 1
  const columnOf = (id: number) => depth.get(id) ?? lastColumn

  const columns: number[][] = []
  for (const id of ids) {
    ;(columns[columnOf(id)] ??= []).push(id)
  }

  const row = new Map<number, number>()
  const parents = (id: number) => edges.filter((e) => e.to === id).map((e) => e.from)
  for (const column of columns) {
    if (!column) continue
    const weight = (id: number) => {
      const placed = parents(id).filter((p) => row.has(p))
      return placed.length === 0 ? Infinity : placed.reduce((sum, p) => sum + (row.get(p) as number), 0) / placed.length
    }
    // 부모가 없는 장면은 원래(id) 순서대로 뒤에
    column.sort((a, b) => weight(a) - weight(b) || a - b)
    column.forEach((id, i) => row.set(id, i - (column.length - 1) / 2))
  }

  const maxRows = Math.max(1, ...columns.map((c) => c?.length ?? 0))
  const height = PADDING * 2 + maxRows * NODE_HEIGHT + (maxRows - 1) * ROW_GAP
  const positions = new Map<number, NodePosition>()
  for (const id of ids) {
    const column = columnOf(id)
    positions.set(id, {
      column,
      x: PADDING + column * (NODE_WIDTH + COLUMN_GAP),
      y: height / 2 - NODE_HEIGHT / 2 + (row.get(id) as number) * (NODE_HEIGHT + ROW_GAP),
    })
  }

  const incoming = new Map<number, number>()
  for (const e of edges) incoming.set(e.to, (incoming.get(e.to) ?? 0) + 1)
  const merges = new Set([...incoming].filter(([, n]) => n >= 2).map(([id]) => id))

  const columnCount = Math.max(1, columns.length)
  return {
    positions,
    edges,
    merges,
    unreachable,
    width: PADDING * 2 + columnCount * NODE_WIDTH + (columnCount - 1) * COLUMN_GAP,
    height,
  }
}

/** 대사 입력: 한 줄에 하나, "화자: 대사". 화자 없이 쓰면 내레이션 */
const SPEAKER_LINE = /^([^:\n]{1,30}):\s(.+)$/

/** 그림·음성 줄: [scenes/이름.webp]만 있는 줄은 다음 대사부터 이 그림, [scenes/이름.m4a]는 다음 대사 한 줄의 음성 */
const IMAGE_LINE = /^\[(scenes\/[^\]\s]+)\]$/
const isAudioKey = (key: string) => /\.(m4a|mp3)$/.test(key)

/** 연출 줄: "[알림] 지은: 야 나 차였어"처럼 앞에 붙임. 화자(보낸 사람)는 알림에만 있음 */
const EFFECT_LABEL: Record<LineEffect, string> = {
  CUT: '그림만',
  ALERT: '알림',
  STAMP: '큰글자',
  TITLE: '제목',
  SEARCH: '검색',
}
const EFFECT_LINE = /^\[(그림만|알림|큰글자|제목|검색)\]\s*(.+)$/
const effectOf = (label: string) =>
  (Object.keys(EFFECT_LABEL) as LineEffect[]).find((effect) => EFFECT_LABEL[effect] === label) ?? null

type ParsedLine = {
  speaker: string | null
  text: string
  mediaKey: string | null
  audioKey: string | null
  effect: LineEffect | null
}

export function parseDialogue(text: string): ParsedLine[] {
  const lines: ParsedLine[] = []
  let pendingImage: string | null = null
  let pendingAudio: string | null = null
  for (const raw of text.split('\n')) {
    const line = raw.trim()
    if (line.length === 0) continue
    const media = IMAGE_LINE.exec(line)
    if (media) {
      // 같은 종류가 연달아 있으면 마지막 것. 뒤에 대사가 없으면 버려짐
      if (isAudioKey(media[1])) pendingAudio = media[1]
      else pendingImage = media[1]
      continue
    }
    const tagged = EFFECT_LINE.exec(line)
    const effect = tagged ? effectOf(tagged[1]) : null
    const body = tagged ? tagged[2] : line
    const match = effect === null || effect === 'ALERT' ? SPEAKER_LINE.exec(body) : null
    const base = match ? { speaker: match[1].trim(), text: match[2].trim() } : { speaker: null, text: body }
    lines.push({ ...base, mediaKey: pendingImage, audioKey: pendingAudio, effect })
    pendingImage = null
    pendingAudio = null
  }
  return lines
}

/** 대사 칸에 그림 줄이 대사 없이 끝에 남았는지 (저장하면 버려지므로 알려 줌) */
export function hasDanglingImage(text: string) {
  const filled = text.split('\n').map((l) => l.trim()).filter((l) => l.length > 0)
  return filled.length > 0 && IMAGE_LINE.test(filled[filled.length - 1])
}

export const formatDialogue = (
  lines: {
    speaker: string | null
    text: string
    mediaKey?: string | null
    audioKey?: string | null
    effect?: LineEffect | null
  }[],
) =>
  lines
    .flatMap((l) => [
      ...(l.mediaKey ? [`[${l.mediaKey}]`] : []),
      ...(l.audioKey ? [`[${l.audioKey}]`] : []),
      (l.effect ? `[${EFFECT_LABEL[l.effect]}] ` : '') + (l.speaker ? `${l.speaker}: ${l.text}` : l.text),
    ])
    .join('\n')
