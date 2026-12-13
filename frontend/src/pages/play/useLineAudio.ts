import { useEffect, useRef, useState } from 'react'

/**
 * 대사 한 줄의 음성 재생 (2026-12-13). 줄이 바뀌거나 소리를 끄면 바로 멈추고, 켜져 있으면 새 줄 음성을 처음부터.
 * Audio 하나만 씀: 두 줄이 겹쳐 들리지 않게. 브라우저가 재생을 막으면(사용자가 아직 화면을 누르지 않음) 조용히 넘어감
 * @returns ended: 지금 줄의 음성이 끝났거나(실패 포함) 재생할 음성이 없음 → 자동 넘김이 이걸 기다림
 */
export function useLineAudio(url: string | null | undefined, enabled: boolean, lineKey: string) {
  const audio = useRef<HTMLAudioElement | null>(null)
  const [endedKey, setEndedKey] = useState<string | null>(null)

  useEffect(() => {
    if (!url || !enabled) return
    const player = audio.current ?? new Audio()
    audio.current = player
    const done = () => setEndedKey(lineKey)
    player.addEventListener('ended', done)
    player.addEventListener('error', done)
    player.src = url
    player.currentTime = 0
    player.play().catch(done)
    return () => {
      player.removeEventListener('ended', done)
      player.removeEventListener('error', done)
      player.pause()
    }
  }, [url, enabled, lineKey])

  // 화면을 떠나면 멈춤
  useEffect(() => () => audio.current?.pause(), [])

  const playing = Boolean(url && enabled)
  return { ended: !playing || endedKey === lineKey }
}

/** 소리를 켰을 때 지금 장면의 음성을 미리 받아 둠 (꺼져 있으면 받지 않음: 데이터 절약) */
export function preloadAudio(urls: (string | null | undefined)[]) {
  for (const url of urls) {
    if (!url) continue
    const probe = new Audio()
    probe.preload = 'auto'
    probe.src = url
  }
}
