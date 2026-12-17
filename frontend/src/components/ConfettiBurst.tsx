import { useEffect, useRef } from 'react'

type Piece = {
  x: number
  y: number
  vx: number
  vy: number
  size: number
  angle: number
  spin: number
  color: string
  resting: boolean
}

const GRAVITY = 0.25
const DRAG = 0.985
const DURATION_MS = 2400

/**
 * 보상 날(연속 7·14·21·28일째) 한 번 터지는 컨페티. 기준 요소(anchor)의 윗변 가운데에서 위로 쏘아 올림.
 * 화면 전체를 덮는 캔버스지만 누르기는 통과(pointer-events: none). 움직임 줄이기 설정이면 그리지 않음
 */
export function ConfettiBurst({ anchor, colors }: { anchor: HTMLElement | null; colors: string[] }) {
  const canvasRef = useRef<HTMLCanvasElement>(null)

  useEffect(() => {
    const canvas = canvasRef.current
    if (!canvas || !anchor || matchMedia('(prefers-reduced-motion: reduce)').matches) return
    const ctx = canvas.getContext('2d')
    if (!ctx) return

    const dpr = window.devicePixelRatio || 1
    canvas.width = innerWidth * dpr
    canvas.height = innerHeight * dpr
    ctx.scale(dpr, dpr)

    const box = anchor.getBoundingClientRect()
    const floor = innerHeight - 4
    const pieces: Piece[] = Array.from({ length: 90 }, () => {
      // 위쪽으로 ±63° 원뿔, 프레임당 6~14px
      const angle = -Math.PI / 2 + (Math.random() * 2 - 1) * ((63 * Math.PI) / 180)
      const speed = 6 + Math.random() * 8
      return {
        x: box.left + box.width / 2 + (Math.random() - 0.5) * box.width * 0.6,
        y: box.top,
        vx: Math.cos(angle) * speed,
        vy: Math.sin(angle) * speed,
        size: 5 + Math.random() * 4,
        angle: Math.random() * Math.PI,
        spin: (Math.random() - 0.5) * 0.3,
        color: colors[Math.floor(Math.random() * colors.length)],
        resting: false,
      }
    })

    const start = performance.now()
    let frame = 0
    const tick = (now: number) => {
      const t = now - start
      ctx.clearRect(0, 0, innerWidth, innerHeight)
      // 마지막 0.6초 동안 흐려지며 사라짐
      ctx.globalAlpha = Math.min(1, (DURATION_MS - t) / 600)
      for (const p of pieces) {
        if (!p.resting) {
          p.vy += GRAVITY
          p.vx *= DRAG
          p.vy *= DRAG
          p.x += p.vx
          p.y += p.vy
          p.angle += p.spin
          if (p.y >= floor) {
            // 바닥에 닿으면 한 번 약하게 튀고 멈춤
            p.y = floor
            p.vy *= -0.3
            p.vx *= 0.5
            if (Math.abs(p.vy) < 1) p.resting = true
          }
        }
        ctx.save()
        ctx.translate(p.x, p.y)
        ctx.rotate(p.angle)
        ctx.fillStyle = p.color
        ctx.fillRect(-p.size / 2, -p.size / 4, p.size, p.size / 2)
        ctx.restore()
      }
      if (t < DURATION_MS) frame = requestAnimationFrame(tick)
      else ctx.clearRect(0, 0, innerWidth, innerHeight)
    }
    frame = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(frame)
  }, [anchor, colors])

  return (
    <canvas
      ref={canvasRef}
      aria-hidden="true"
      style={{
        position: 'fixed',
        inset: 0,
        width: '100vw',
        height: '100vh',
        pointerEvents: 'none',
        zIndex: 50,
      }}
    />
  )
}
