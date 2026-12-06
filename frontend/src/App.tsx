import { lazy, Suspense, useEffect } from 'react'
import { Route, Routes, useLocation } from 'react-router'
import { recordVisit } from './api/events'
import { HomePage } from './pages/HomePage'
import { AiNoticePage } from './pages/legal/AiNoticePage'
import { PrivacyPage } from './pages/legal/PrivacyPage'
import { TermsPage } from './pages/legal/TermsPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { EndingCollectionPage } from './pages/EndingCollectionPage'
import { EraseRecordsSheet } from './pages/EraseRecordsSheet'
import { StoryDetailPage } from './pages/StoryDetailPage'
import { PlayPage } from './pages/play/PlayPage'

// 관리자 화면은 따로 묶어 관리자만 내려받음 (방문자 첫 화면 용량에 넣지 않음)
const AdminRoutes = lazy(() => import('./admin/AdminRoutes'))

let visited = false

export default function App() {
  const location = useLocation()

  // 앱을 열 때 한 번 VISIT (첫 방문이면 이때 방문자 UUID를 발급받음)
  useEffect(() => {
    if (visited || location.pathname.startsWith('/admin')) return
    visited = true
    recordVisit(location.pathname)
  }, [location.pathname])

  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route path="/stories/:storyId" element={<StoryDetailPage />} />
      <Route path="/sessions/:sessionId" element={<PlayPage />} />
      <Route path="/endings" element={<EndingCollectionPage />} />
      {/* 09 내 기록 지우기: 홈 위에 확인 시트 */}
      <Route
        path="/me/records"
        element={
          <>
            <HomePage />
            <EraseRecordsSheet />
          </>
        }
      />
      <Route
        path="/admin/*"
        element={
          <Suspense fallback={null}>
            <AdminRoutes />
          </Suspense>
        }
      />
      <Route path="/privacy" element={<PrivacyPage />} />
      <Route path="/terms" element={<TermsPage />} />
      <Route path="/ai-notice" element={<AiNoticePage />} />
      <Route path="*" element={<NotFoundPage message="없는 페이지예요." />} />
    </Routes>
  )
}
