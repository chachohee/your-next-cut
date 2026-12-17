import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
// 글꼴은 npm 패키지로 직접 호스팅 (외부 글꼴 서버로 방문자 요청이 나가지 않게)
import '@fontsource/hahmlet/600.css'
import '@fontsource/hahmlet/700.css'
import '@fontsource/ibm-plex-sans-kr/400.css'
import '@fontsource/ibm-plex-sans-kr/600.css'
import '@fontsource/ibm-plex-mono/400.css'
import '@fontsource/ibm-plex-mono/500.css'
import './styles/global.css'
import App from './App'
import { applyTextSize, readTextSize } from './api/displayPrefs'

// 저장해 둔 글씨 크기를 첫 화면을 그리기 전에 적용 (그린 뒤에 바꾸면 한 번 깜빡임)
applyTextSize(readTextSize())

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </StrictMode>,
)

// 작품 그림·영상에서 우클릭·꾹 누르기 메뉴(이미지 저장)와 끌어 옮기기를 막음. 관리자 화면은 그대로 둠
function blockMediaSave(event: Event) {
  const target = event.target
  if (
    (target instanceof HTMLImageElement || target instanceof HTMLVideoElement) &&
    !window.location.pathname.startsWith('/admin')
  ) {
    event.preventDefault()
  }
}
document.addEventListener('contextmenu', blockMediaSave)
document.addEventListener('dragstart', blockMediaSave)

// 서비스 워커(public/sw.js)는 운영 빌드에서만. 개발 서버에서 켜면 저장본 때문에 수정이 바로 안 보임
if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => {
      // 등록에 실패해도 앱은 그대로 동작 (홈 화면 추가·빠른 재방문만 안 됨)
    })
  })
}
