import { useEffect } from 'react'
import { Route, Routes, useLocation } from 'react-router'
import { recordVisit } from './api/events'
import { HomePage } from './pages/HomePage'
import { NotReadyPage } from './pages/NotReadyPage'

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
      <Route path="*" element={<NotReadyPage />} />
    </Routes>
  )
}
