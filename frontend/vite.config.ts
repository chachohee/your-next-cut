import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// 운영은 CloudFront가 /api/*를 EC2로 보내 "도메인 하나" (T-13).
// 로컬은 Vite 개발 서버가 같은 역할: /api 요청을 Spring Boot(8080)로 프록시 → CORS 설정 없음
export default defineConfig({
  plugins: [react()],
  build: {
    // 한글 글꼴은 글자 범위별 조각 파일(unicode-range)이라 쓰는 조각만 받음.
    // 작은 조각을 CSS에 base64로 넣으면 안 쓰는 조각까지 전부 받게 되므로 글꼴은 넣지 않음
    assetsInlineLimit: (file) => (/\.woff2?$/.test(file) ? false : undefined),
  },
  server: {
    proxy: {
      // 백엔드를 다른 포트로 띄웠으면 API_TARGET=http://localhost:8081 npm run dev
      '/api': process.env.API_TARGET ?? 'http://localhost:8080',
    },
  },
})
