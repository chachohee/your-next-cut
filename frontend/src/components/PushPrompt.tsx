import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { dismissPushPrompt, isPushPromptDismissed, readPushState, savePush } from '../api/push'
import './PushPrompt.css'

/**
 * 홈 배너·엔딩 카드: "새 작품이 나오면 알려 드릴까요?" (web-push.md 6장).
 * 알림을 켤 수 있고 아직 안 켰고, 권한을 묻지 않았고, "괜찮아요"를 누르지 않았을 때만 보임.
 * 버튼 이름에 동의를 담고 바로 위에 무엇을 받는지 적음: 누르면 운영 공지 + 새 작품(광고) 알림
 */
export function PushPrompt({ variant }: { variant: 'banner' | 'card' }) {
  const [visible, setVisible] = useState(false)
  const [status, setStatus] = useState<'idle' | 'busy' | 'on' | 'failed'>('idle')

  useEffect(() => {
    if (isPushPromptDismissed() || !('Notification' in window) || Notification.permission !== 'default') return
    let alive = true
    readPushState()
      .then((state) => alive && setVisible(state.status === 'off'))
      .catch(() => undefined)
    return () => {
      alive = false
    }
  }, [])

  if (!visible) return null

  const enable = async () => {
    setStatus('busy')
    try {
      const state = await savePush({ notice: true, newStory: true, attendance: false }, true)
      if (state.status === 'on') {
        setStatus('on')
      } else {
        dismissPushPrompt() // 권한 창에서 거절·닫음: 다시 묻지 않음
        setVisible(false)
      }
    } catch {
      setStatus('failed')
    }
  }

  const dismiss = () => {
    dismissPushPrompt()
    setVisible(false)
  }

  if (status === 'on') {
    return (
      <aside className={`push-prompt push-prompt--${variant}`} role="status">
        <p className="t-body">알림을 켰어요.</p>
        <p className="t-caption muted">
          <Link to="/me/settings">내 계정 › 설정</Link>에서 언제든 바꾸거나 끌 수 있어요.
        </p>
      </aside>
    )
  }

  return (
    <aside className={`push-prompt push-prompt--${variant}`} aria-labelledby={`push-prompt-${variant}`}>
      <p id={`push-prompt-${variant}`} className="t-body-strong">
        새 작품이 나오면 알려 드릴까요?
      </p>
      <p className="t-caption muted">
        새 작품·새 회차 알림(광고)과 운영 공지를 이 기기로 보내요. 밤 9시~아침 8시에는 보내지 않고, 내 계정 › 설정에서
        언제든 끌 수 있어요.
      </p>
      <div className="push-prompt__actions">
        <button type="button" className="btn btn--primary btn--plain" onClick={enable} disabled={status === 'busy'}>
          {status === 'busy' ? '켜는 중…' : '동의하고 알림 받기'}
        </button>
        <button type="button" className="btn btn--ghost btn--plain" onClick={dismiss}>
          괜찮아요
        </button>
      </div>
      {status === 'failed' && (
        <p className="t-caption" role="alert">
          알림을 켜지 못했어요. 잠시 뒤 다시 시도해 주세요.
        </p>
      )}
    </aside>
  )
}
