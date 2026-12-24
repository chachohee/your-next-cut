import { useEffect, useState, type ChangeEvent } from 'react'
import { fetchAccount } from '../../api/auth'
import { disablePush, readPushState, savePush, type PushKinds, type PushState } from '../../api/push'
import { useApi } from '../../hooks/useApi'
import { dateOnly } from './format'
import '../../components/PushPrompt.css'

const OFF: PushKinds = { notice: false, newStory: false, attendance: false }

/** 알림을 받을 수 없을 때 이유 (null이면 섹션을 숨김) */
function pushUnavailableMessage(state: PushState): string | null {
  if (state.status === 'unsupported') {
    if (state.reason === 'ios-install') {
      return '아이폰은 Safari에서 공유 › 홈 화면에 추가한 뒤, 그 앱에서 알림을 켤 수 있어요.'
    }
    if (state.reason === 'dev') return '개발 서버에서는 알림을 켤 수 없어요. (npm run build 후 preview)'
    return '이 브라우저는 알림을 받을 수 없어요.'
  }
  if (state.status === 'denied') {
    return '브라우저 설정에서 이 사이트의 알림이 막혀 있어요. 주소창 왼쪽의 사이트 설정에서 알림을 허용해 주세요.'
  }
  return null
}

/**
 * 내 계정 › 설정 › 알림 (web-push.md 6장). 운영 공지 / 새 작품·새 회차(광고) / 출석 리마인더(광고, 회원만).
 * 광고성을 하나라도 켜면 동의 체크가 있어야 저장됨 (정보통신망법 50조, 서버도 확인)
 */
export function PushSettings() {
  const [state, setState] = useState<PushState | null>(null)
  const [kinds, setKinds] = useState<PushKinds>(OFF)
  const [agree, setAgree] = useState(false)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<string | null>(null)
  const account = useApi(fetchAccount, 'account')
  const member = account.state.status === 'done' && account.state.data.linked

  const apply = (next: PushState) => {
    setState(next)
    setKinds(next.status === 'on' ? next.kinds : OFF)
    setAgree(next.status === 'on' && next.marketingAgreedAt !== null)
  }

  useEffect(() => {
    readPushState()
      .then(apply)
      .catch(() => setMessage('알림 설정을 불러오지 못했어요.'))
  }, [])

  if (state === null) {
    return message ? <p className="t-caption muted">{message}</p> : null
  }
  if (state.status === 'disabled') return null

  const unavailable = pushUnavailableMessage(state)
  const marketing = kinds.newStory || kinds.attendance
  const needsAgree = marketing && !agree

  const run = async (action: () => Promise<PushState>, done: string) => {
    setBusy(true)
    setMessage(null)
    try {
      const next = await action()
      apply(next)
      setMessage(next.status === 'denied' ? null : done)
    } catch {
      setMessage('저장하지 못했어요. 잠시 뒤 다시 시도해 주세요.')
    } finally {
      setBusy(false)
    }
  }

  const toggle = (key: keyof PushKinds) => (event: ChangeEvent<HTMLInputElement>) =>
    setKinds((current) => ({ ...current, [key]: event.target.checked }))

  return (
    <section className="account-section" aria-labelledby="settings-push">
      <h2 id="settings-push" className="t-label">
        알림
      </h2>
      {unavailable ? (
        <p className="t-caption muted">{unavailable}</p>
      ) : (
        <>
          <fieldset className="push-kinds">
            <legend className="t-caption muted">이 기기에서 받을 알림</legend>
            <label className="push-kind">
              <input type="checkbox" checked={kinds.notice} onChange={toggle('notice')} />
              <span className="t-body">운영 공지</span>
              <span className="t-caption muted">약관 변경, 점검 안내</span>
            </label>
            <label className="push-kind">
              <input type="checkbox" checked={kinds.newStory} onChange={toggle('newStory')} />
              <span className="t-body">새 작품·새 회차 (광고)</span>
              <span className="t-caption muted">새 이야기가 공개되면</span>
            </label>
            <label className="push-kind">
              <input
                type="checkbox"
                checked={kinds.attendance}
                onChange={toggle('attendance')}
                disabled={!member && !kinds.attendance}
              />
              <span className="t-body">출석 리마인더 (광고)</span>
              <span className="t-caption muted">
                {member ? '어제 출석했는데 오늘 아직이면 저녁 8시에' : '로그인하면 받을 수 있어요'}
              </span>
            </label>
          </fieldset>

          {marketing && (
            <label className="push-agree">
              <input type="checkbox" checked={agree} onChange={(e) => setAgree(e.target.checked)} />
              <span className="t-caption">
                광고성 알림(새 작품·출석) 수신에 동의해요. 밤 9시~아침 8시에는 보내지 않아요.
                {state.status === 'on' && state.marketingAgreedAt && ` (${dateOnly(state.marketingAgreedAt)} 동의)`}
              </span>
            </label>
          )}

          <div className="push-actions">
            <button
              type="button"
              className="btn btn--primary btn--plain"
              disabled={busy || needsAgree || (!kinds.notice && !marketing && state.status !== 'on')}
              onClick={() =>
                run(
                  () => savePush(kinds, marketing && agree),
                  kinds.notice || marketing ? '알림 설정을 저장했어요.' : '알림을 껐어요.',
                )
              }
            >
              {state.status === 'on' ? '저장' : '알림 켜기'}
            </button>
            {state.status === 'on' && (
              <button
                type="button"
                className="btn btn--ghost btn--plain"
                disabled={busy}
                onClick={() => run(disablePush, '이 기기의 알림을 모두 껐어요.')}
              >
                모두 끄기
              </button>
            )}
          </div>
          {needsAgree && <p className="t-caption muted">광고성 알림을 받으려면 동의에 체크해 주세요.</p>}
        </>
      )}
      {message && (
        <p className="t-caption" role="status">
          {message}
        </p>
      )}
    </section>
  )
}
