import { useEffect, useState } from 'react'
import { fetchBookmarked, setBookmarked } from '../api/library'

/**
 * 작품 상세의 "보관" 버튼 (api.md 3.16). 누르면 바로 바뀐 모양을 보여 주고(낙관적 업데이트),
 * 서버가 실패하면 원래대로 돌리고 알림. 상태를 아직 모르면(불러오는 중·실패) 버튼을 숨김
 */
export function BookmarkButton({ storyId, className }: { storyId: number; className?: string }) {
  const [on, setOn] = useState<boolean | null>(null)
  const [message, setMessage] = useState('')
  // 담을 때만 톡 튐. 애니메이션이 끝나면 클래스를 떼서 다음에 다시 튈 수 있게 (버튼을 새로 그리면 포커스를 잃어서)
  const [popping, setPopping] = useState(false)

  useEffect(() => {
    let alive = true
    fetchBookmarked(storyId)
      .then((value) => alive && setOn(value))
      .catch(() => alive && setOn(null))
    return () => {
      alive = false
    }
  }, [storyId])

  if (on === null) return null

  const toggle = async () => {
    const next = !on
    setOn(next)
    setPopping(next)
    setMessage('')
    try {
      await setBookmarked(storyId, next)
      setMessage(next ? '보관함에 담았어요' : '보관함에서 뺐어요')
    } catch {
      setOn(!next)
      setMessage('바꾸지 못했어요. 잠시 뒤 다시 시도해 주세요')
    }
  }

  return (
    <>
      <button
        type="button"
        className={popping ? `${className ?? ''} motion-pop` : className}
        aria-pressed={on}
        onClick={toggle}
        onAnimationEnd={() => setPopping(false)}
      >
        {on ? '보관함에 있음' : '나중에 볼래요'}
      </button>
      <span className="visually-hidden" role="status">
        {message}
      </span>
    </>
  )
}
