import { createHash } from 'node:crypto'
import { readFileSync, writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import react from '@vitejs/plugin-react'
import { defineConfig, type Plugin } from 'vite'

// public/sw.js의 __BUILD_ID__를 이번 빌드 index.html의 해시로 바꿈.
// 화면이 바뀌면 sw.js 내용도 바뀌어 브라우저가 새 서비스 워커를 받고, 지난 버전 저장본을 지움
function serviceWorkerBuildId(): Plugin {
  let outDir = 'dist'
  return {
    name: 'service-worker-build-id',
    apply: 'build',
    configResolved(config) {
      outDir = resolve(config.root, config.build.outDir)
    },
    closeBundle() {
      const html = readFileSync(resolve(outDir, 'index.html'))
      const id = createHash('sha256').update(html).digest('hex').slice(0, 12)
      const file = resolve(outDir, 'sw.js')
      writeFileSync(file, readFileSync(file, 'utf8').replaceAll('__BUILD_ID__', id))
    },
  }
}

// 운영은 CloudFront가 /api/*를 EC2로 보내 "도메인 하나" (T-13).
// 로컬은 Vite 개발 서버가 같은 역할: /api 요청을 Spring Boot(8080)로 프록시 → CORS 설정 없음
// /api 프록시: 개발 서버와 미리보기(npm run preview: 서비스 워커가 있는 운영 빌드, 웹 푸시 확인용)가 같이 씀
const apiProxy = {
  // 백엔드를 다른 포트로 띄웠으면 API_TARGET=http://localhost:8081 npm run dev
  // changeOrigin: false = 브라우저가 보낸 Host(localhost:5173)를 그대로 넘김. 문자열로만 쓰면 Vite가 true로 바꿔
  // 서버가 자기 주소를 백엔드 포트로 알게 되고, 카카오·구글 로그인 뒤 돌아올 주소가 백엔드 포트가 됨 (운영 nginx도 Host를 그대로 넘김)
  '/api': { target: process.env.API_TARGET ?? 'http://localhost:8080', changeOrigin: false },
}

export default defineConfig({
  plugins: [react(), serviceWorkerBuildId()],
  build: {
    // 한글 글꼴은 글자 범위별 조각 파일(unicode-range)이라 쓰는 조각만 받음.
    // 작은 조각을 CSS에 base64로 넣으면 안 쓰는 조각까지 전부 받게 되므로 글꼴은 넣지 않음
    assetsInlineLimit: (file) => (/\.woff2?$/.test(file) ? false : undefined),
  },
  server: { proxy: apiProxy },
  preview: { proxy: apiProxy },
})
