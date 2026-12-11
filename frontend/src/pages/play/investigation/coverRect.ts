import type { Area } from '../../../api/types'

export type Size = { width: number; height: number }

/** 그림을 받기 전·못 받았을 때: 장면 그림 기본 비율 9:16 */
export const DEFAULT_IMAGE: Size = { width: 9, height: 16 }

/**
 * 그림 기준 % 영역 → 화면 px. 플레이 화면은 그림을 object-fit: cover(가운데 기준)로 채우므로,
 * 화면이 그림보다 길면 좌우가, 넓으면 위아래가 잘림. 같은 계산으로 영역도 옮겨야 그림 속 물건 위에 정확히 놓임
 */
export function coverRect(area: Area, image: Size, box: Size) {
  const scale = Math.max(box.width / image.width, box.height / image.height)
  const shownWidth = image.width * scale
  const shownHeight = image.height * scale
  const offsetX = (box.width - shownWidth) / 2
  const offsetY = (box.height - shownHeight) / 2
  return {
    left: offsetX + (area.x / 100) * shownWidth,
    top: offsetY + (area.y / 100) * shownHeight,
    width: (area.width / 100) * shownWidth,
    height: (area.height / 100) * shownHeight,
  }
}
