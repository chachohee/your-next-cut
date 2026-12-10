import { useNavigate } from 'react-router'

/**
 * 플레이 화면에서 나가기. 작품 화면으로 새로 이동하면 방문 기록이 `작품 → 플레이 → 작품`으로 쌓여
 * 브라우저 뒤로 가기가 다시 대사 화면을 엶 → 앱 안에서 들어왔으면 뒤로 가기와 같게 돌아감.
 * 링크로 플레이 화면에 바로 들어온 경우(돌아갈 곳 없음)만 작품 화면으로 바꿔 넣음.
 */
export function useExitToStory(storyId: number) {
  const navigate = useNavigate()
  return () => {
    const idx = (window.history.state as { idx?: number } | null)?.idx ?? 0
    if (idx > 0) navigate(-1)
    else navigate(`/stories/${storyId}`, { replace: true })
  }
}
