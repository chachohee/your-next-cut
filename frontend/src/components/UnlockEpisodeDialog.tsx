import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { ApiError } from '../api/client'
import { fetchPoints, purchaseEpisode } from '../api/points'
import { useApi } from '../hooks/useApi'
import { points } from '../pages/account/format'
import '../pages/account/AttendanceCelebration.css'
import './UnlockEpisodeDialog.css'

type Props = {
  storyId: number
  episode: { id: number; episodeNo: number }
  /** 서버가 내려 준 가격. 실제로 빠지는 양도 서버가 정함 */
  price: number
  onClose: () => void
  /** 열렸을 때 (이미 열려 있던 회차 포함) */
  onUnlocked: () => void
}

/** 유료 회차를 포인트로 열기 전 확인 창 (api.md 3.22): 지금 포인트·쓰는 포인트·남는 포인트를 먼저 보여 줌 */
export function UnlockEpisodeDialog({ storyId, episode, price, onClose, onUnlocked }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const { state, reload } = useApi(fetchPoints, 'unlock-points')
  const [opening, setOpening] = useState(false)
  const [error, setError] = useState('')
  const [reauth, setReauth] = useState(false)

  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog && !dialog.open) dialog.showModal()
  }, [])

  const unlock = async () => {
    setOpening(true)
    setError('')
    try {
      await purchaseEpisode(episode.id)
      onUnlocked()
    } catch (e) {
      const code = e instanceof ApiError ? e.code : ''
      if (code === 'EPISODE_ALREADY_PURCHASED') {
        onUnlocked()
        return
      }
      setOpening(false)
      if (code === 'MEMBER_REAUTH_REQUIRED' || code === 'MEMBER_LOGIN_REQUIRED') setReauth(true)
      else if (code === 'POINT_INSUFFICIENT') reload()
      else if (code === 'PREVIOUS_EPISODE_NOT_FINISHED')
        setError(`${episode.episodeNo - 1}화를 끝내야 열 수 있어요. 포인트는 그대로예요.`)
      // 응답을 못 받았을 뿐 열렸을 수도 있음. 다시 눌러도 두 번 빠지지 않음 (서버 PK)
      else setError('열지 못했어요. 다시 눌러도 포인트가 두 번 빠지지 않아요.')
    }
  }

  const loginUrl = `/login?return=${encodeURIComponent(`/stories/${storyId}`)}`
  const needsLogin = state.status === 'error' && state.error instanceof ApiError && state.error.status === 401
  const balance = state.status === 'done' ? state.data.balance : 0

  return (
    <dialog
      ref={dialogRef}
      className="reward-dialog"
      aria-labelledby="unlock-title"
      onClose={onClose}
      onClick={(e) => e.target === e.currentTarget && dialogRef.current?.close()}
    >
      <div className="reward-dialog__card unlock-dialog">
        <h2 id="unlock-title" className="t-display-md">
          {episode.episodeNo}화를 <span className="unlock-dialog__price">{points(price)}</span>로 열까요?
        </h2>

        {state.status === 'loading' && <p className="t-caption muted">포인트를 확인하는 중…</p>}

        {(needsLogin || reauth) && (
          <>
            <p className="t-caption">
              {reauth
                ? '로그인한 지 오래돼서 본인인지 한 번 더 확인할게요. 포인트는 아직 쓰지 않았어요.'
                : '포인트는 로그인한 회원만 쓸 수 있어요. 7일 연속 출석하면 100P를 받아요.'}
            </p>
            <Link to={loginUrl} className="btn btn--primary btn--plain">
              {reauth ? '다시 로그인' : '로그인'}
            </Link>
          </>
        )}

        {state.status === 'error' && !needsLogin && (
          <div role="alert">
            <p className="t-caption muted">포인트를 불러오지 못했어요.</p>
            <button type="button" className="chip" onClick={reload}>
              다시 시도
            </button>
          </div>
        )}

        {state.status === 'done' && !reauth && (
          <>
            <dl className="unlock-dialog__sum t-body">
              <div>
                <dt>지금 포인트</dt>
                <dd>{points(balance)}</dd>
              </div>
              <div>
                <dt>쓰는 포인트</dt>
                <dd>−{points(price)}</dd>
              </div>
              <div className="is-total">
                <dt>{balance >= price ? '남는 포인트' : '모자란 포인트'}</dt>
                <dd>{points(Math.abs(balance - price))}</dd>
              </div>
            </dl>
            {balance >= price ? (
              <>
                <p className="t-caption muted">한 번 열면 계속 볼 수 있어요. 연 뒤에는 포인트를 돌려받을 수 없어요.</p>
                <button type="button" className="btn btn--primary btn--plain" onClick={unlock} disabled={opening}>
                  {opening ? '여는 중…' : `${points(price)}로 열고 보기`}
                </button>
              </>
            ) : (
              <>
                <p className="t-caption muted">7일 연속 출석하면 100P를 받아요.</p>
                <Link to="/me" className="btn btn--primary btn--plain">
                  출석하러 가기
                </Link>
              </>
            )}
          </>
        )}

        {error && (
          <p className="t-caption unlock-dialog__error" role="alert">
            {error}
          </p>
        )}
        <button type="button" className="btn btn--ghost btn--plain" onClick={() => dialogRef.current?.close()}>
          닫기
        </button>
      </div>
    </dialog>
  )
}
