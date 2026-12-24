import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { fetchAccount, PROVIDER_NAME } from '../api/auth'
import { ApiError } from '../api/client'
import { unsubscribeBrowserOnly } from '../api/push'
import { eraseMyRecords } from '../api/visitor'
import { useApi } from '../hooks/useApi'
import './EraseRecordsSheet.css'

type Status = 'idle' | 'erasing' | 'done' | 'failed' | 'unlinkFailed'

/**
 * 09 내 기록 지우기 확인 시트 (와이어프레임 v0.2, compliance.md 20번). 홈 위에 아래에서 올라오는 시트로 띄움.
 * 로그인한 기기면 같은 시트가 탈퇴 확인이 됨(지우는 것도 같음: 기록 + 회원). 계정 확인이 끝나기 전에는 비회원 문구를 보여 주고,
 * 회원이면 탈퇴 문구로 바뀜. 버튼은 계정 확인과 상관없이 바로 누를 수 있음(서버가 회원 여부를 다시 판단함)
 * <dialog>.showModal(): 뒤 화면은 눌리지 않고, 키보드 포커스가 시트 안에서만 돌고, Esc로 닫힘(브라우저 기본 기능)
 */
/** backTo: 취소하면 돌아갈 화면 (홈 위에 띄우면 '/', 내 계정 위에 띄우면 '/me') */
export function EraseRecordsSheet({ backTo = '/' }: { backTo?: string }) {
  const navigate = useNavigate()
  const dialogRef = useRef<HTMLDialogElement>(null)
  const cancelRef = useRef<HTMLButtonElement>(null)
  const homeRef = useRef<HTMLButtonElement>(null)
  const [status, setStatus] = useState<Status>('idle')
  const { state: account } = useApi(fetchAccount, 'account')
  const member = account.status === 'done' && account.data.linked ? account.data.provider : undefined

  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog && !dialog.open) dialog.showModal()
    // showModal()은 첫 버튼(기록 지우기)에 포커스를 줌 → 실수로 Enter를 눌러도 지워지지 않게 취소로 옮김
    // (React autoFocus는 HTML 속성을 남기지 않아 showModal이 무시함)
    cancelRef.current?.focus()
  }, [])

  useEffect(() => {
    if (status === 'done') homeRef.current?.focus()
  }, [status])

  const close = () => navigate(backTo, { replace: true })

  // 지운 뒤에는 새로고침으로 홈을 다시 염: 뒤에 떠 있던 홈 화면과 메모리에 남은 값(엔딩 도감 수 등)이
  // 지우기 전 방문자 기준이라, 화면을 통째로 새로 그려야 확실히 비워짐
  const goHomeFresh = () => window.location.replace('/')

  const erase = async () => {
    setStatus('erasing')
    try {
      await eraseMyRecords()
      await unsubscribeBrowserOnly() // 서버의 알림 구독도 같이 지워짐 (web-push.md 3장)
      setStatus('done')
    } catch (error) {
      setStatus(error instanceof ApiError && error.code === 'SOCIAL_UNLINK_FAILED' ? 'unlinkFailed' : 'failed')
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="erase-sheet"
      aria-labelledby="erase-sheet-title"
      aria-describedby="erase-sheet-body"
      onCancel={(event) => {
        // Esc: 지우는 중에는 닫지 않음
        event.preventDefault()
        if (status === 'done') goHomeFresh()
        else if (status !== 'erasing') close()
      }}
      onClick={(event) => {
        // 시트 바깥(어두운 배경)을 누르면 닫힘
        if (event.target !== event.currentTarget) return
        if (status === 'done') goHomeFresh()
        else if (status !== 'erasing') close()
      }}
    >
      <div className="erase-sheet__body">
        <p className="t-label muted">PRIVACY</p>
        {status === 'done' ? (
          <>
            <h2 id="erase-sheet-title" className="t-display-md">
              {member ? '탈퇴했어요' : '기록을 지웠어요'}
            </h2>
            <p id="erase-sheet-body" className="t-body muted" role="status">
              {member
                ? '계정과 플레이 기록, 엔딩 도감, 보관함이 모두 지워졌어요. 다시 로그인하면 새 계정으로 가입돼요.'
                : '플레이 기록과 엔딩 도감, 보관함이 모두 지워졌어요. 다시 플레이하면 처음부터 새로 쌓여요.'}
            </p>
            <div className="erase-sheet__actions">
              <button ref={homeRef} type="button" className="btn btn--primary" onClick={goHomeFresh}>
                홈으로
              </button>
            </div>
          </>
        ) : (
          <>
            <h2 id="erase-sheet-title" className="t-display-md">
              {member ? '탈퇴할까요?' : '내 기록을 지울까요?'}
            </h2>
            {member ? (
              <div id="erase-sheet-body" className="erase-sheet__text">
                <p className="t-body muted">
                  {PROVIDER_NAME[member]} 계정으로 가입한 회원 정보와 플레이 기록·엔딩 도감·보관함이 모두 지워지고
                  되돌릴 수 없어요. 다른 기기에서도 더 이상 이어 볼 수 없어요.
                </p>
                <p className="t-caption muted">
                  {member === 'KAKAO'
                    ? '카카오 계정과 이 서비스의 연결도 함께 끊어요.'
                    : 'Google 계정과의 연결은 Google 계정 설정의 연결된 앱 목록에서 직접 끊을 수 있어요.'}{' '}
                  이미 반영된 선택 비율은 누가 골랐는지 알 수 없는 합계라 남아요.
                </p>
              </div>
            ) : (
              <p id="erase-sheet-body" className="t-body muted">
                이 기기로 플레이한 기록과 엔딩 도감, 보관함이 모두 지워지고 되돌릴 수 없어요. 로그인한 계정이면 계정도 함께
                지워져요(탈퇴). 이미 반영된 선택 비율은 누가 골랐는지 알 수 없는 합계라 남아요.
              </p>
            )}
            {status === 'failed' && (
              <p className="t-caption erase-sheet__error" role="alert">
                지우지 못했어요. 잠시 뒤 다시 시도해 주세요.
              </p>
            )}
            {status === 'unlinkFailed' && (
              <p className="t-caption erase-sheet__error" role="alert">
                카카오 계정 연결을 끊지 못해 탈퇴하지 못했어요. 아무것도 지우지 않았으니 잠시 뒤 다시 시도해 주세요.
              </p>
            )}
            <div className="erase-sheet__actions">
              <button type="button" className="btn btn--primary" onClick={erase} disabled={status === 'erasing'}>
                {status === 'erasing' ? '지우는 중…' : member ? '탈퇴하기' : '기록 지우기'}
              </button>
              <button ref={cancelRef} type="button" className="btn btn--ghost" onClick={close} disabled={status === 'erasing'}>
                취소
              </button>
            </div>
          </>
        )}
      </div>
    </dialog>
  )
}
