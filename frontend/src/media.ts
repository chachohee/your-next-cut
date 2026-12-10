/**
 * 다음 장면 이미지를 미리 받아 그릴 준비(decode)까지 마침.
 * 장면을 바꾸기 전에 기다려서, 바뀐 화면에 이미지가 늦게 채워지며 깜빡이는 것을 막음.
 * 실패·느린 연결이어도 플레이가 멈추면 안 되므로 오류 없이 끝나고, 최대 timeoutMs만 기다림.
 * 영상은 미리 받지 않음 (용량이 커서 장면이 바뀐 뒤 자연스럽게 재생 시작)
 */
export function preloadImage(url?: string | null, mediaType?: 'IMAGE' | 'VIDEO' | null, timeoutMs = 1500): Promise<void> {
  if (!url || mediaType === 'VIDEO') return Promise.resolve()
  const image = new Image()
  image.src = url
  const loaded = image.decode().catch(() => {
    // 못 불러와도 SceneFrame이 컷 표시로 대신 보여줌
  })
  const timeout = new Promise<void>((resolve) => setTimeout(resolve, timeoutMs))
  return Promise.race([loaded, timeout])
}

type Framed = {
  mediaUrl?: string | null
  mediaType?: 'IMAGE' | 'VIDEO' | null
  dialogue: { mediaUrl?: string | null }[]
}

/**
 * 대사 index번째 줄에서 보여줄 그림: 그 줄까지 마지막으로 그림을 붙인 줄의 그림, 없으면 장면 그림(영상일 수 있음).
 * 대사 줄 그림은 이미지만 받음 (api.md 4.2)
 */
export function frameAt(scene: Framed, index: number): { url: string | null; type: 'IMAGE' | 'VIDEO' | null } {
  for (let i = Math.min(index, scene.dialogue.length - 1); i >= 0; i--) {
    const url = scene.dialogue[i].mediaUrl
    if (url) return { url, type: 'IMAGE' }
  }
  return { url: scene.mediaUrl ?? null, type: scene.mediaType ?? null }
}
