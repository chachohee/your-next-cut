import { useEffect } from 'react'
import { Route, Routes, useLocation } from 'react-router'
import { recordVisit } from './api/events'
import { HomePage } from './pages/HomePage'
import { NotFoundPage } from './pages/NotFoundPage'
import { EndingCollectionPage } from './pages/EndingCollectionPage'
import { StoryDetailPage } from './pages/StoryDetailPage'
import { PlayPage } from './pages/play/PlayPage'

let visited = false

export default function App() {
  const location = useLocation()

  // 앱을 열 때 한 번 VISIT (첫 방문이면 이때 방문자 UUID를 발급받음)
  useEffect(() => {
    if (visited) return
    visited = true
    recordVisit(location.pathname)
  }, [location.pathname])

  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route path="/stories/:storyId" element={<StoryDetailPage />} />
      <Route path="/sessions/:sessionId" element={<PlayPage />} />
      <Route path="/endings" element={<EndingCollectionPage />} />
      {/* 다음 PR에서 채울 화면 */}
      {['/privacy', '/terms', '/me/records', '/ai-notice'].map((path) => (
        <Route key={path} path={path} element={<NotFoundPage label="COMING SOON" message="아직 준비 중인 화면이에요" />} />
      ))}
      <Route path="*" element={<NotFoundPage message="없는 페이지예요." />} />
    </Routes>
  )
}
