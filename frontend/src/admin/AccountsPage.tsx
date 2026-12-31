import { useState, type FormEvent } from 'react'
import { useApi } from '../hooks/useApi'
import { useAdminContext } from './adminContext'
import {
  changeAccountEnabled,
  changeAccountPermissions,
  createAccount,
  errorMessage,
  fetchAccounts,
  resetAccountPassword,
  resetAccountTwoFactor,
} from './api'
import { PERMISSIONS, type AdminAccount, type AdminPermission } from './types'
import { useAdminTitle } from './useAdminTitle'

type Issued = { username: string; password: string; reason: 'created' | 'reset' }

const formatDateTime = (value: string | null) =>
  value ? new Date(value).toLocaleString('ko-KR', { dateStyle: 'short', timeStyle: 'short' }) : '—'

/** 임시 비밀번호는 서버가 한 번만 줌. 이 화면을 벗어나면 다시 볼 수 없음 */
function IssuedPassword({ issued, onClose }: { issued: Issued; onClose: () => void }) {
  const [copied, setCopied] = useState(false)
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(issued.password)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }
  return (
    <section className="admin-card admin-issued" role="status" aria-labelledby="issued-title">
      <h2 id="issued-title" className="admin-card__title">
        {issued.username}의 임시 비밀번호 {issued.reason === 'created' ? '(새 계정)' : '(초기화)'}
      </h2>
      <div className="admin-inline-form">
        <code className="admin-issued__password">{issued.password}</code>
        <button type="button" className="admin-button" onClick={copy}>
          {copied ? '복사했어요' : '복사'}
        </button>
        <button type="button" className="admin-button" onClick={onClose}>
          전달했어요
        </button>
      </div>
      <p className="t-caption muted">
        <strong>이 화면을 벗어나면 다시 볼 수 없어요.</strong> 관리자에게 직접 전달하세요. 첫 로그인 때 비밀번호를 바꿔야 다른
        메뉴를 쓸 수 있어요. 잃어버리면 비밀번호 초기화로 새로 발급해요.
      </p>
    </section>
  )
}

function PermissionBoxes({
  value,
  onChange,
  idPrefix,
}: {
  value: AdminPermission[]
  onChange: (next: AdminPermission[]) => void
  idPrefix: string
}) {
  return (
    <div className="admin-tags">
      {PERMISSIONS.map((p) => (
        <label key={p.value} className="admin-tag" htmlFor={`${idPrefix}-${p.value}`}>
          <input
            id={`${idPrefix}-${p.value}`}
            type="checkbox"
            checked={value.includes(p.value)}
            onChange={() =>
              onChange(value.includes(p.value) ? value.filter((v) => v !== p.value) : [...value, p.value])
            }
          />
          {p.label}
        </label>
      ))}
    </div>
  )
}

const samePermissions = (a: AdminPermission[], b: AdminPermission[]) =>
  a.length === b.length && a.every((p) => b.includes(p))

function AccountRow({
  account,
  onIssued,
  onChanged,
}: {
  account: AdminAccount
  onIssued: (issued: Issued) => void
  onChanged: () => void
}) {
  const [permissions, setPermissions] = useState(account.permissions)
  const [saved, setSaved] = useState(account.permissions)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<{ error: boolean; text: string } | null>(null)

  const run = async (action: () => Promise<void>, done: string) => {
    setBusy(true)
    setMessage(null)
    try {
      await action()
      setMessage({ error: false, text: done })
    } catch (e) {
      setMessage({ error: true, text: errorMessage(e) })
    } finally {
      setBusy(false)
    }
  }

  const savePermissions = () =>
    run(async () => {
      await changeAccountPermissions(account.id, permissions)
      setSaved(permissions)
    }, '권한을 바꿨어요. 다음 요청부터 적용돼요.')

  const toggleEnabled = () => {
    if (account.enabled && !window.confirm(`${account.username}을(를) 비활성화할까요? 로그인해 있으면 바로 로그아웃돼요.`)) {
      return
    }
    run(async () => {
      await changeAccountEnabled(account.id, !account.enabled)
      onChanged()
    }, account.enabled ? '비활성화했어요.' : '다시 활성화했어요.')
  }

  const resetPassword = () => {
    if (!window.confirm(`${account.username}의 비밀번호를 초기화할까요? 로그인해 있으면 바로 로그아웃돼요.`)) return
    run(async () => {
      const { temporaryPassword } = await resetAccountPassword(account.id)
      onIssued({ username: account.username, password: temporaryPassword, reason: 'reset' })
      onChanged()
    }, '임시 비밀번호를 새로 발급했어요.')
  }

  const resetTwoFactor = () => {
    if (!window.confirm(`${account.username}의 2단계 인증을 끌까요? 비밀번호만으로 로그인할 수 있게 돼요.`)) return
    run(async () => {
      await resetAccountTwoFactor(account.id)
      onChanged()
    }, '2단계 인증을 껐어요.')
  }

  return (
    <tr className={account.enabled ? undefined : 'is-disabled'}>
      <th scope="row">
        <span className="admin-mono">{account.username}</span>
        <span className="admin-account-tags">
          {!account.enabled && <span className="t-label-sm admin-status is-draft">비활성</span>}
          {account.passwordChangeRequired && <span className="t-label-sm admin-status is-draft">임시 비밀번호</span>}
          {account.twoFactorEnabled && <span className="t-label-sm admin-status">2단계 인증</span>}
        </span>
      </th>
      <td>
        <fieldset className="admin-plain-fieldset" disabled={busy || !account.enabled}>
          <legend className="visually-hidden">{account.username} 권한</legend>
          <PermissionBoxes value={permissions} onChange={setPermissions} idPrefix={`perm-${account.id}`} />
        </fieldset>
      </td>
      <td className="t-caption muted">{formatDateTime(account.lastLoginAt)}</td>
      <td>
        <div className="admin-row-actions">
          {!samePermissions(permissions, saved) && (
            <button type="button" className="admin-button admin-button--primary" onClick={savePermissions} disabled={busy}>
              권한 저장
            </button>
          )}
          <button type="button" className="admin-button" onClick={resetPassword} disabled={busy || !account.enabled}>
            비밀번호 초기화
          </button>
          {account.twoFactorEnabled && (
            <button type="button" className="admin-button" onClick={resetTwoFactor} disabled={busy}>
              2단계 인증 초기화
            </button>
          )}
          <button type="button" className="admin-button" onClick={toggleEnabled} disabled={busy}>
            {account.enabled ? '비활성화' : '활성화'}
          </button>
        </div>
        {message && (
          <p className={`t-caption ${message.error ? 'admin-error' : 'muted'}`} role={message.error ? 'alert' : 'status'}>
            {message.text}
          </p>
        )}
      </td>
    </tr>
  )
}

function CreateAccountForm({ onCreated }: { onCreated: (issued: Issued) => void }) {
  const [permissions, setPermissions] = useState<AdminPermission[]>([])
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const formElement = event.currentTarget
    const username = String(new FormData(formElement).get('username')).trim()
    setSaving(true)
    setError(null)
    try {
      const { temporaryPassword } = await createAccount(username, permissions)
      formElement.reset()
      setPermissions([])
      onCreated({ username, password: temporaryPassword, reason: 'created' })
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <form className="admin-card admin-form" onSubmit={submit}>
      <h2 className="admin-card__title">관리자 추가</h2>
      <label className="admin-field admin-form--narrow">
        <span className="t-label-sm muted">아이디 (영문 소문자·숫자·. _ - 3~30자)</span>
        <input name="username" required pattern="[a-z0-9._\-]{3,30}" autoComplete="off" className="admin-mono" />
      </label>
      <fieldset className="admin-field">
        <legend className="t-label-sm muted">권한 (나중에 바꿀 수 있음)</legend>
        <PermissionBoxes value={permissions} onChange={setPermissions} idPrefix="new" />
      </fieldset>
      {error && (
        <p className="t-caption admin-error" role="alert">
          {error}
        </p>
      )}
      <div className="admin-form__actions">
        <button type="submit" className="admin-button admin-button--primary" disabled={saving}>
          {saving ? '만드는 중…' : '계정 만들고 임시 비밀번호 받기'}
        </button>
      </div>
    </form>
  )
}

/** /admin/accounts: 루트 전용 (서버도 루트만 허용). 루트가 아니면 불러오지도 않음 */
export function AccountsPage() {
  const { me } = useAdminContext()
  useAdminTitle('관리자 계정')
  if (!me.root) {
    return <p className="t-caption muted">루트 관리자만 볼 수 있어요.</p>
  }
  return <Accounts />
}

function Accounts() {
  const [version, setVersion] = useState(0)
  const { state, reload } = useApi(fetchAccounts, `accounts#${version}`)
  const [issued, setIssued] = useState<Issued | null>(null)
  const changed = () => setVersion((v) => v + 1)

  return (
    <div className="admin-stack">
      <header className="admin-page-header">
        <p className="t-label-sm muted">ROOT</p>
        <h1 className="t-display-md">관리자 계정</h1>
        <p className="t-caption muted">
          권한을 바꾸거나 비활성화하면 그 관리자의 다음 요청부터 바로 적용돼요. 계정은 지우지 않고 비활성화만 해요(수정 이력의
          작성자가 남도록).
        </p>
      </header>

      {issued && <IssuedPassword issued={issued} onClose={() => setIssued(null)} />}

      {state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
      {state.status === 'error' && (
        <div role="alert" className="admin-stack">
          <p className="t-caption muted">계정을 불러오지 못했어요.</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </div>
      )}
      {state.status === 'done' && (
        <div className="admin-card">
          {state.data.length === 0 ? (
            <p className="t-caption muted">아직 관리자가 없어요. 아래에서 추가해요.</p>
          ) : (
            <table className="admin-table">
              <thead>
                <tr>
                  <th scope="col">아이디</th>
                  <th scope="col">권한</th>
                  <th scope="col">마지막 로그인</th>
                  <th scope="col">
                    <span className="visually-hidden">관리</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {state.data.map((account) => (
                  // 다시 불러오면 줄을 새로 그려 서버에 저장된 값과 맞춤
                  <AccountRow
                    key={`${account.id}-${version}`}
                    account={account}
                    onIssued={setIssued}
                    onChanged={changed}
                  />
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <CreateAccountForm
        onCreated={(next) => {
          setIssued(next)
          changed()
        }}
      />
    </div>
  )
}
