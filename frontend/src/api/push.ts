import { api, ApiError } from './client'

/**
 * 웹 푸시 알림 (docs/02-design/web-push.md, api.md 3.21).
 * 브라우저 구독(pushManager)과 서버 설정(받을 종류)을 같이 다룸. 권한 창은 버튼을 누른 뒤에만 띄움
 */

export type PushKinds = {
  /** 운영 공지 (정보성) */
  notice: boolean
  /** 새 작품·새 회차 (광고성) */
  newStory: boolean
  /** 출석 리마인더 (광고성, 회원만 실제로 받음) */
  attendance: boolean
}

export type PushState =
  /** browser: 알림을 못 받는 브라우저, ios-install: 아이폰은 홈 화면에 추가해야 받음, dev: 개발 서버(서비스 워커 없음) */
  | { status: 'unsupported'; reason: 'browser' | 'ios-install' | 'dev' }
  /** 서버에 키가 없어 알림 기능이 꺼짐 */
  | { status: 'disabled' }
  /** 브라우저 설정에서 이 사이트 알림을 막음 */
  | { status: 'denied' }
  | { status: 'off' }
  | { status: 'on'; kinds: PushKinds; marketingAgreedAt: string | null }

const PROMPT_DISMISSED_KEY = 'ync.pushPrompt.dismissed'

const isIos = () => /iPad|iPhone|iPod/.test(navigator.userAgent)
const isStandalone = () => window.matchMedia('(display-mode: standalone)').matches

function unsupported(): PushState | null {
  if (!('serviceWorker' in navigator) || !('PushManager' in window) || !('Notification' in window)) {
    return { status: 'unsupported', reason: isIos() && !isStandalone() ? 'ios-install' : 'browser' }
  }
  return null
}

/** 서비스 워커는 운영 빌드에서만 등록됨 (main.tsx). 개발 서버에서 확인하려면 npm run build && npm run preview */
async function registration(): Promise<ServiceWorkerRegistration | null> {
  return (await navigator.serviceWorker.getRegistration()) ?? null
}

let publicKey: Promise<string | null> | null = null

/** 키가 없는 서버면 null (404 PUSH_NOT_CONFIGURED). 한 번만 물어봄 */
function fetchPublicKey(): Promise<string | null> {
  publicKey ??= api<{ publicKey: string }>('/push/public-key')
    .then((r) => r.publicKey)
    .catch((e: unknown) => {
      if (e instanceof ApiError && e.status === 404) return null
      publicKey = null // 네트워크 오류면 다음에 다시
      throw e
    })
  return publicKey
}

function toBase64Url(buffer: ArrayBuffer | null): string {
  const bytes = new Uint8Array(buffer ?? new ArrayBuffer(0))
  let binary = ''
  bytes.forEach((b) => (binary += String.fromCharCode(b)))
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

function fromBase64Url(value: string): Uint8Array<ArrayBuffer> {
  const base64 = value.replace(/-/g, '+').replace(/_/g, '/') + '='.repeat((4 - (value.length % 4)) % 4)
  const binary = atob(base64)
  const bytes = new Uint8Array(new ArrayBuffer(binary.length))
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
  return bytes
}

/** 지금 이 기기의 알림 상태 */
export async function readPushState(): Promise<PushState> {
  const notSupported = unsupported()
  if (notSupported) return notSupported
  if ((await fetchPublicKey()) === null) return { status: 'disabled' }
  if (Notification.permission === 'denied') return { status: 'denied' }
  const reg = await registration()
  if (!reg) return { status: 'unsupported', reason: 'dev' }
  const subscription = await reg.pushManager.getSubscription()
  if (!subscription || Notification.permission !== 'granted') return { status: 'off' }
  try {
    const settings = await api<PushKinds & { marketingAgreedAt: string | null }>('/me/push-subscription/lookup', {
      method: 'POST',
      body: { endpoint: subscription.endpoint },
      visitor: true,
    })
    const { marketingAgreedAt, ...kinds } = settings
    return { status: 'on', kinds, marketingAgreedAt }
  } catch (e) {
    // 서버에 없음: 기록 지우기·로그아웃으로 지워졌거나 다른 방문자의 것 → 꺼진 것으로
    if (e instanceof ApiError && e.status === 404) return { status: 'off' }
    throw e
  }
}

/**
 * 알림 켜기·종류 바꾸기. 처음이면 브라우저 권한 창을 띄우므로 버튼 클릭 안에서 불러야 함.
 * 광고성(newStory·attendance)을 켜면 agreeMarketing이 true여야 함 (화면에 동의 문구를 보여 준 뒤)
 */
export async function savePush(kinds: PushKinds, agreeMarketing: boolean): Promise<PushState> {
  if (!kinds.notice && !kinds.newStory && !kinds.attendance) return disablePush()
  const notSupported = unsupported()
  if (notSupported) return notSupported
  const key = await fetchPublicKey()
  if (key === null) return { status: 'disabled' }
  const reg = await registration()
  if (!reg) return { status: 'unsupported', reason: 'dev' }

  const permission = Notification.permission === 'granted' ? 'granted' : await Notification.requestPermission()
  if (permission !== 'granted') return { status: permission === 'denied' ? 'denied' : 'off' }

  const subscription =
    (await reg.pushManager.getSubscription()) ??
    (await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: fromBase64Url(key) }))
  await api<void>('/me/push-subscription', {
    method: 'PUT',
    visitor: true,
    body: {
      endpoint: subscription.endpoint,
      p256dh: toBase64Url(subscription.getKey('p256dh')),
      auth: toBase64Url(subscription.getKey('auth')),
      ...kinds,
      agreeMarketing,
    },
  })
  return readPushState()
}

/** 이 기기 알림 끄기: 서버 설정을 지우고 브라우저 구독도 해제 */
export async function disablePush(): Promise<PushState> {
  const reg = 'serviceWorker' in navigator ? await registration() : null
  const subscription = reg ? await reg.pushManager.getSubscription() : null
  if (subscription) {
    await api<void>('/me/push-subscription', {
      method: 'PUT',
      visitor: true,
      body: {
        endpoint: subscription.endpoint,
        p256dh: toBase64Url(subscription.getKey('p256dh')),
        auth: toBase64Url(subscription.getKey('auth')),
        notice: false,
        newStory: false,
        attendance: false,
        agreeMarketing: false,
      },
    }).catch(() => undefined) // 서버에 이미 없어도 브라우저 구독은 해제
    await subscription.unsubscribe()
  }
  return readPushState()
}

/**
 * 로그아웃 전에 (아직 회원 방문자일 때): 서버 설정과 브라우저 구독을 같이 지움.
 * 로그아웃 뒤 이 기기를 쓰는 사람이 회원의 출석 알림을 받지 않게. 실패해도 로그아웃은 진행
 */
export async function forgetPushOnThisDevice(): Promise<void> {
  try {
    await disablePush()
  } catch {
    // 무시
  }
}

/** 기록 지우기 뒤에: 서버 설정은 이미 지워졌으니 브라우저 구독만 해제 (서버에 새 방문자를 만들지 않게) */
export async function unsubscribeBrowserOnly(): Promise<void> {
  try {
    const reg = 'serviceWorker' in navigator ? await registration() : null
    await (await reg?.pushManager.getSubscription())?.unsubscribe()
  } catch {
    // 무시
  }
}

/** 홈 배너·엔딩 카드에서 "괜찮아요"를 눌렀는지 (다시 묻지 않음) */
export const isPushPromptDismissed = () => localStorage.getItem(PROMPT_DISMISSED_KEY) === '1'
export const dismissPushPrompt = () => localStorage.setItem(PROMPT_DISMISSED_KEY, '1')
