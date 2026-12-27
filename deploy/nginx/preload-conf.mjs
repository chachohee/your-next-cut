// 빌드된 index.html에서 js·css 이름을 읽어 Link 헤더 설정(nginx 템플릿)을 만듦. 화면 이미지를 빌드할 때 한 번 실행
//   node preload-conf.mjs dist/index.html > preload.conf.template
// Cloudflare Early Hints는 HTML 응답의 Link 헤더(preload·preconnect만)를 기억했다가 다음 요청에 103으로 먼저 보냄
// 파일 이름은 빌드마다 바뀌므로 직접 적지 않음
import { readFileSync } from 'node:fs'

const html = readFileSync(process.argv[2], 'utf8')
const script = html.match(/<script type="module" crossorigin src="(\/assets\/[\w.-]+\.js)">/)?.[1]
const style = html.match(/<link rel="stylesheet" crossorigin href="(\/assets\/[\w.-]+\.css)">/)?.[1]
// 못 찾으면 이미지 빌드를 멈춤: 조용히 넘어가면 헤더가 빠진 걸 알 수 없음
if (!script || !style) throw new Error('index.html에서 js·css를 찾지 못함 (Vite가 만드는 태그 모양이 바뀌었는지 확인)')

// js·css의 crossorigin은 index.html 태그와 같아야 함. 다르면 미리 받은 파일을 쓰지 못하고 두 번 받음
// 그림 서버는 연결만 미리 함. <img>에 crossorigin이 없으므로 여기에도 붙이지 않음
const link = [
  `<${style}>; rel=preload; as=style; crossorigin`,
  `<${script}>; rel=preload; as=script; crossorigin`,
  '<${MEDIA_ORIGIN}>; rel=preconnect',
].join(', ')

console.log(`# 자동 생성 (deploy/nginx/preload-conf.mjs). HTML 응답에만 값이 있고, 빈 값이면 nginx가 헤더를 보내지 않음
map $sent_http_content_type $preload_link {
    default "";
    "~^text/html" "${link}";
}`)
