// 서비스 워커: 홈 화면에 추가한 앱이 빨리 뜨고, 잠깐 끊겨도 빈 화면 대신 앱 화면이 뜨게 함
// 라이브러리(Workbox) 없이 필요한 규칙 3개만 직접 씀:
//   1) 화면 주소(이동): 네트워크 먼저 → 실패하면 저장해 둔 index.html (배포하면 바로 새 화면)
//   2) /assets/*: 저장본 먼저 (파일 이름에 내용 해시가 있어 이름이 같으면 내용도 같음)
//   3) 그 밖(/api, 이미지 등 다른 주소): 건드리지 않음. API 응답은 캐시하면 안 됨(선택 비율·기록)
// __BUILD_ID__는 빌드 때 바뀜(vite.config.ts) → 배포마다 새 워커가 되어 지난 버전 저장본을 지움
const CACHE = 'ync-__BUILD_ID__'

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE).then((cache) => cache.add('/index.html')))
  self.skipWaiting()
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((key) => key !== CACHE).map((key) => caches.delete(key))))
      .then(() => self.clients.claim()),
  )
})

self.addEventListener('fetch', (event) => {
  const request = event.request
  if (request.method !== 'GET') return
  const url = new URL(request.url)
  if (url.origin !== self.location.origin) return

  // 로그인(카카오·구글로 이동·돌아오기)은 서버로 바로: 화면 저장본으로 대신하면 안 됨
  if (url.pathname.startsWith('/api/')) return

  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (response.ok) {
            const copy = response.clone()
            caches.open(CACHE).then((cache) => cache.put('/index.html', copy))
          }
          return response
        })
        .catch(() => caches.match('/index.html')),
    )
    return
  }

  if (url.pathname.startsWith('/assets/')) {
    event.respondWith(
      caches.match(request).then(
        (cached) =>
          cached ??
          fetch(request).then((response) => {
            if (response.ok) {
              const copy = response.clone()
              caches.open(CACHE).then((cache) => cache.put(request, copy))
            }
            return response
          }),
      ),
    )
  }
})

// 웹 푸시 알림 (docs/02-design/web-push.md). 서버가 브라우저 키로 암호화해 보낸 내용을 브라우저가 풀어서 줌
// 내용: {title, body, url, tag}. 같은 종류(tag)는 새 알림이 앞 알림을 바꿈
self.addEventListener('push', (event) => {
  let data = {}
  try {
    data = event.data ? event.data.json() : {}
  } catch {
    // 형식이 틀려도 알림은 띄움 (userVisibleOnly: 받은 푸시는 반드시 보여야 함)
  }
  event.waitUntil(
    self.registration.showNotification(data.title || '다음 컷은 네가', {
      body: data.body || '',
      icon: '/pwa-192.png',
      badge: '/pwa-192.png',
      tag: data.tag,
      lang: 'ko',
      data: { url: data.url },
    }),
  )
})

// 알림을 누르면: 우리 사이트 경로만 엶. 이미 열린 창이 있으면 그 창으로
self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const target = new URL(event.notification.data?.url || '/', self.location.origin)
  const url = target.origin === self.location.origin ? target.href : self.location.origin + '/'
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((windows) => {
      const open = windows.find((w) => new URL(w.url).origin === self.location.origin)
      if (open) return open.focus().then(() => open.navigate(url))
      return self.clients.openWindow(url)
    }),
  )
})
