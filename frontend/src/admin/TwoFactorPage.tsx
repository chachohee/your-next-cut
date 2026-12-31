import { useMemo, useState, type FormEvent } from 'react'
import qrcode from 'qrcode-generator'
import { ApiError } from '../api/client'
import { useAdminContext } from './adminContext'
import { disableTwoFactor, enableTwoFactor, errorMessage, setupTwoFactor } from './api'
import type { TwoFactorSetup } from './types'
import { useAdminTitle } from './useAdminTitle'

const QUIET_ZONE = 4 // QR 규격: 둘레에 빈칸 4칸이 있어야 잘 읽힘

/** 비밀값이 든 주소라 외부 QR 서비스에 보내지 않고 브라우저에서 그림 */
function QrCode({ value }: { value: string }) {
  const { path, size } = useMemo(() => {
    const qr = qrcode(0, 'M')
    qr.addData(value)
    qr.make()
    const count = qr.getModuleCount()
    let d = ''
    for (let row = 0; row < count; row++) {
      for (let col = 0; col < count; col++) {
        if (qr.isDark(row, col)) d += `M${col + QUIET_ZONE} ${row + QUIET_ZONE}h1v1h-1z`
      }
    }
    return { path: d, size: count + QUIET_ZONE * 2 }
  }, [value])
  return (
    <svg className="admin-qr" viewBox={`0 0 ${size} ${size}`} role="img" aria-label="인증 앱으로 찍을 QR 코드" shapeRendering="crispEdges">
      <rect width={size} height={size} fill="#fff" />
      <path d={path} fill="#000" />
    </svg>
  )
}

/** 화면 안에서 쓰는 폼 제출: 보내는 중·오류 문구 */
function useSubmit() {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const run = async (action: () => Promise<void>) => {
    setBusy(true)
    setError(null)
    try {
      await action()
    } catch (e) {
      setError(
        e instanceof ApiError && e.code === 'ADMIN_TWO_FACTOR_NOT_CONFIGURED'
          ? '서버에 2단계 인증 키(ADMIN_TWO_FACTOR_KEY)가 아직 없어요. 키를 넣고 서버를 다시 띄우면 켤 수 있어요.'
          : errorMessage(e, '처리하지 못했어요. 잠시 뒤 다시 시도해 주세요.'),
      )
    } finally {
      setBusy(false)
    }
  }
  return { busy, error, run }
}

function ErrorText({ children }: { children: string | null }) {
  if (!children) return null
  return (
    <p className="t-caption admin-error" role="alert">
      {children}
    </p>
  )
}

function PasswordField({ username }: { username: string }) {
  return (
    <>
      <input type="text" name="username" autoComplete="username" value={username} readOnly hidden />
      <label className="admin-field">
        <span className="t-label-sm muted">비밀번호 확인</span>
        <input name="password" type="password" autoComplete="current-password" required maxLength={72} />
      </label>
    </>
  )
}

function StartForm({ username, onStarted }: { username: string; onStarted: (setup: TwoFactorSetup) => void }) {
  const { busy, error, run } = useSubmit()
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const password = String(new FormData(event.currentTarget).get('password'))
    run(async () => onStarted(await setupTwoFactor(password)))
  }
  return (
    <form className="admin-card admin-form admin-form--narrow" onSubmit={submit}>
      <h2 className="admin-card__title">켜기</h2>
      <PasswordField username={username} />
      <ErrorText>{error}</ErrorText>
      <div className="admin-form__actions">
        <button type="submit" className="admin-button admin-button--primary" disabled={busy}>
          {busy ? '확인 중…' : 'QR 코드 보기'}
        </button>
      </div>
    </form>
  )
}

function ConfirmForm({ setup, onEnabled }: { setup: TwoFactorSetup; onEnabled: (codes: string[]) => void }) {
  const { busy, error, run } = useSubmit()
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const code = String(new FormData(event.currentTarget).get('code'))
    run(async () => onEnabled((await enableTwoFactor(code)).recoveryCodes))
  }
  return (
    <form className="admin-card admin-form admin-form--narrow" onSubmit={submit}>
      <h2 className="admin-card__title">인증 앱에 등록</h2>
      <p className="t-caption muted">인증 앱에서 계정 추가를 누르고 QR 코드를 찍으세요.</p>
      <QrCode value={setup.otpauthUri} />
      <details>
        <summary className="t-caption">QR 코드를 찍을 수 없어요</summary>
        <p className="t-caption muted">앱에서 "설정 키 입력"을 고르고 이 글자를 넣으세요. (시간 기준)</p>
        <code className="admin-mono admin-two-factor__secret">{setup.secret.match(/.{1,4}/g)?.join(' ')}</code>
      </details>
      <label className="admin-field">
        <span className="t-label-sm muted">앱에 나온 6자리 숫자</span>
        <input name="code" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9 ]{6,7}" required autoFocus />
      </label>
      <ErrorText>{error}</ErrorText>
      <div className="admin-form__actions">
        <button type="submit" className="admin-button admin-button--primary" disabled={busy}>
          {busy ? '확인 중…' : '2단계 인증 켜기'}
        </button>
      </div>
    </form>
  )
}

function RecoveryCodes({ codes, onDone }: { codes: string[]; onDone: () => void }) {
  const [copied, setCopied] = useState(false)
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(codes.join('\n'))
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }
  return (
    <section className="admin-card admin-issued admin-form--narrow" role="status" aria-labelledby="recovery-title">
      <h2 id="recovery-title" className="admin-card__title">
        2단계 인증을 켰어요. 복구 코드를 보관하세요
      </h2>
      <ul className="admin-recovery-codes admin-mono">
        {codes.map((code) => (
          <li key={code}>{code}</li>
        ))}
      </ul>
      <p className="t-caption muted">
        <strong>이 화면을 벗어나면 다시 볼 수 없어요.</strong> 휴대폰을 잃어버렸을 때 숫자 대신 넣어요. 코드마다 한 번만 쓸 수
        있어요. 휴대폰이 아닌 곳에 두세요.
      </p>
      <div className="admin-inline-form">
        <button type="button" className="admin-button" onClick={copy}>
          {copied ? '복사했어요' : '모두 복사'}
        </button>
        <button type="button" className="admin-button admin-button--primary" onClick={onDone}>
          보관했어요
        </button>
      </div>
    </section>
  )
}

function DisableForm({ username, onDisabled }: { username: string; onDisabled: () => void }) {
  const { busy, error, run } = useSubmit()
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    run(async () => {
      await disableTwoFactor(String(form.get('password')), String(form.get('code')))
      onDisabled()
    })
  }
  return (
    <form className="admin-card admin-form admin-form--narrow" onSubmit={submit}>
      <h2 className="admin-card__title">끄기</h2>
      <p className="t-caption muted">휴대폰을 바꿀 때는 끈 다음 새 휴대폰으로 다시 켜세요.</p>
      <PasswordField username={username} />
      <label className="admin-field">
        <span className="t-label-sm muted">6자리 숫자 또는 복구 코드</span>
        <input name="code" autoComplete="one-time-code" required maxLength={40} />
      </label>
      <ErrorText>{error}</ErrorText>
      <div className="admin-form__actions">
        <button type="submit" className="admin-button" disabled={busy}>
          {busy ? '끄는 중…' : '2단계 인증 끄기'}
        </button>
      </div>
    </form>
  )
}

/** /admin/two-factor: 내 2단계 인증 켜기·끄기 (api.md 4.0-7) */
export function TwoFactorPage() {
  useAdminTitle('2단계 인증')
  const { me, reloadMe } = useAdminContext()
  const [setup, setSetup] = useState<TwoFactorSetup | null>(null)
  const [codes, setCodes] = useState<string[] | null>(null)

  let content
  if (codes) {
    // reloadMe는 화면을 새로 그려 복구 코드가 사라지므로, 보관했다고 누른 뒤에
    content = <RecoveryCodes codes={codes} onDone={reloadMe} />
  } else if (me.twoFactorEnabled) {
    content = <DisableForm username={me.username} onDisabled={reloadMe} />
  } else if (setup) {
    content = <ConfirmForm setup={setup} onEnabled={setCodes} />
  } else {
    content = <StartForm username={me.username} onStarted={setSetup} />
  }

  return (
    <div className="admin-stack">
      <header className="admin-page-header">
        <p className="t-label-sm muted">{me.username}</p>
        <h1 className="t-display-md">2단계 인증</h1>
        <p className="t-caption muted">
          {me.twoFactorEnabled || codes ? '켜져 있어요. ' : '꺼져 있어요. 켜면 '}
          로그인할 때 비밀번호 다음에 인증 앱의 6자리 숫자를 넣어요.
        </p>
      </header>
      {content}
    </div>
  )
}
