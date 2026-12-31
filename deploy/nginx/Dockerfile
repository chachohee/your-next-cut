# 화면 이미지: 프론트 빌드 결과 + nginx (architecture.md 1단계). 빌드는 레포 루트에서
#   docker build -f deploy/nginx/Dockerfile -t your-next-cut-web .
# 빌드 단계는 빌드하는 컴퓨터의 CPU에서 (결과가 정적 파일이라 CPU와 상관없음)
FROM --platform=$BUILDPLATFORM node:22-alpine AS build
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build
# js·css를 미리 알리는 Link 헤더 설정 (파일 이름이 빌드마다 바뀌어 빌드 결과에서 만듦)
COPY deploy/nginx/preload-conf.mjs /preload-conf.mjs
RUN node /preload-conf.mjs dist/index.html > /preload.conf.template

FROM nginx:1.28-alpine
# 기본 설정을 지우고 우리 설정만. templates/는 컨테이너가 뜰 때 환경 변수를 채워 conf.d/로 만듦 (nginx 공식 이미지 기능)
RUN rm /etc/nginx/conf.d/default.conf
COPY deploy/nginx/cloudflare-real-ip.conf /etc/nginx/cloudflare-real-ip.conf
COPY deploy/nginx/templates/ /etc/nginx/templates/
COPY --from=build /preload.conf.template /etc/nginx/templates/preload.conf.template
COPY --from=build /web/dist /usr/share/nginx/html
EXPOSE 443
