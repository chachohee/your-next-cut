import { lazy, Suspense, useEffect } from 'react'
import { Route, Routes, useLocation } from 'react-router'
import { recordVisit } from './api/events'
import { AttendancePromo } from './components/AttendancePromo'
import { HomePage } from './pages/HomePage'
import { LoginCompletePage } from './pages/auth/LoginCompletePage'
import { LoginPage } from './pages/auth/LoginPage'
import { SignupPage } from './pages/auth/SignupPage'
import { AiNoticePage } from './pages/legal/AiNoticePage'
import { PrivacyPage } from './pages/legal/PrivacyPage'
import { TermsPage } from './pages/legal/TermsPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { EndingCollectionPage } from './pages/EndingCollectionPage'
import { EraseRecordsSheet } from './pages/EraseRecordsSheet'
import { LibraryPage } from './pages/LibraryPage'
import { MyAccountPage } from './pages/MyAccountPage'
import { MyInfoPage } from './pages/account/MyInfoPage'
import { MySettingsPage } from './pages/account/MySettingsPage'
import { MyPointsPage } from './pages/account/MyPointsPage'
import { StoryDetailPage } from './pages/StoryDetailPage'
import { PlayPage } from './pages/play/PlayPage'

// 관리자 화면은 따로 묶어 관리자만 내려받음 (방문자 첫 화면 용량에 넣지 않음)
const AdminRoutes = lazy(() => import('./admin/AdminRoutes'))

let visited = false

export default function App() {
  const location = useLocation()

  // 앱을 열 때 한 번 VISIT (첫 방문이면 이때 방문자 UUID를 발급받음)
  // 로그인 완료 화면은 빼고: 이 기기 방문자는 방금 회원 기록으로 합쳐져 지워졌음. 여기서 보내면 401 → 새 익명 방문자를 발급받아
  // 로그인 결과(대표 방문자)를 덮어쓸 수 있음. "계속하기"가 앱을 새로 열 때 대표 방문자로 VISIT를 남김
  useEffect(() => {
    if (visited || location.pathname.startsWith('/admin') || location.pathname === '/login/complete') return
    visited = true
    recordVisit(location.pathname)
  }, [location.pathname])

  return (
    <Routes>
      {/* 출석 안내 창은 홈 화면에서만: HomePage 안에 넣으면 '내 기록 지우기' 시트(/me/records) 위에도 뜸 */}
      <Route
        path="/"
        element={
          <>
            <HomePage />
            <AttendancePromo />
          </>
        }
      />
      <Route path="/stories/:storyId" element={<StoryDetailPage />} />
      <Route path="/sessions/:sessionId" element={<PlayPage />} />
      <Route path="/endings" element={<EndingCollectionPage />} />
      {/* 내 보관함: 최근 플레이 + 나중에 볼 작품 (api.md 3.16·3.17) */}
      <Route path="/me/library" element={<LibraryPage />} />
      {/* 회원 로그인 (api.md 3.12~3.14) */}
      <Route path="/login" element={<LoginPage />} />
      <Route path="/signup" element={<SignupPage />} />
      <Route path="/login/complete" element={<LoginCompletePage />} />
      {/* 14 내 계정: 요약·출석 + 메뉴(포인트·내 기록·계정)·로그아웃·탈퇴 */}
      <Route path="/me" element={<MyAccountPage />} />
      {/* 내 계정 하위: 포인트 내역(3.19), 로그인·동의 내역(3.15), 설정 */}
      <Route path="/me/points" element={<MyPointsPage />} />
      <Route path="/me/info" element={<MyInfoPage />} />
      {/* 내 계정 › 설정: 글씨 크기·대사 자동 넘김·음성 (이 브라우저에만 저장) */}
      <Route path="/me/settings" element={<MySettingsPage />} />
      <Route
        path="/me/erase"
        element={
          <>
            <MyAccountPage />
            <EraseRecordsSheet backTo="/me" />
          </>
        }
      />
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
