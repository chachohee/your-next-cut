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
