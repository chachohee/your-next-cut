import { useState, type FormEvent } from 'react'
import { useApi } from '../hooks/useApi'
import { useAdminContext } from './adminContext'
import { errorMessage, fetchAuditLogs } from './api'
import type { AuditLogEntry, AuditLogPage } from './types'
import { useAdminTitle } from './useAdminTitle'

const formatTime = (value: string) =>
  new Date(value).toLocaleString('ko-KR', { dateStyle: 'short', timeStyle: 'medium' })

/** 성공(2xx)과 실패를 한눈에 */
function StatusCell({ status }: { status: number }) {
  const ok = status >= 200 && status < 300
  return <span className={`t-label-sm admin-http ${ok ? 'is-ok' : 'is-fail'}`}>{status}</span>
}

function Row({ entry }: { entry: AuditLogEntry }) {
  return (
    <tr>
      <td className="t-caption muted admin-nowrap">{formatTime(entry.createdAt)}</td>
      <td>
        <span className="admin-mono">{entry.actor || '(빈 아이디)'}</span>
        {entry.root && <span className="t-label-sm admin-root-badge">ROOT</span>}
      </td>
      <td>
        <span className="admin-mono admin-break">
          <strong>{entry.method}</strong> {entry.path}
        </span>
        {entry.requestBody !== null && (
          <details className="admin-audit-body">
            <summary className="t-caption muted">요청 본문</summary>
            {/* 글자로만 보여줌 (HTML로 해석하지 않음) */}
            <pre>{JSON.stringify(entry.requestBody, null, 2)}</pre>
          </details>
        )}
      </td>
      <td>
        <StatusCell status={entry.status} />
      </td>
      <td className="t-caption muted admin-mono admin-break">{entry.ip ?? '—'}</td>
    </tr>
  )
}

/** 첫 페이지 뒤로 "더 보기"로 붙인 페이지들 */
function MorePages({ actor, firstNext }: { actor: string; firstNext: number | null }) {
  const [pages, setPages] = useState<AuditLogPage[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const next = pages.length > 0 ? pages[pages.length - 1].nextBeforeId : firstNext

  const loadMore = async () => {
    setLoading(true)
    setError(null)
    try {
      const page = await fetchAuditLogs(actor, next)
      setPages((current) => [...current, page])
    } catch (e) {
      setError(errorMessage(e, '더 불러오지 못했어요.'))
    } finally {
      setLoading(false)
    }
  }

  return (
    <>
      {pages.flatMap((page) => page.items).map((entry) => (
        <Row key={entry.id} entry={entry} />
      ))}
      <tr>
        <td colSpan={5} className="admin-table__footer">
          {next === null ? (
            <span className="t-caption muted">마지막 기록이에요.</span>
          ) : (
            <button type="button" className="admin-button" onClick={loadMore} disabled={loading}>
              {loading ? '불러오는 중…' : '더 보기'}
            </button>
          )}
          {error && (
            <span className="t-caption admin-error" role="alert">
              {' '}
              {error}
            </span>
          )}
        </td>
      </tr>
    </>
  )
}

/** /admin/audit-logs: 루트 전용. 관리자 API의 바꾸는 요청을 성공·실패 모두 (api.md 4.0-4) */
export function AuditLogsPage() {
  const { me } = useAdminContext()
  useAdminTitle('수정 이력')
  if (!me.root) {
    return <p className="t-caption muted">루트 관리자만 볼 수 있어요.</p>
  }
  return <AuditLogs />
}

function AuditLogs() {
  const [actor, setActor] = useState('')
  const [version, setVersion] = useState(0)
  const { state, reload } = useApi(() => fetchAuditLogs(actor, null), `${actor}#${version}`)

  const filter = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setActor(String(new FormData(event.currentTarget).get('actor')).trim())
  }

  return (
    <div className="admin-stack admin-stack--wide">
      <header className="admin-page-header">
        <p className="t-label-sm muted">ROOT</p>
        <h1 className="t-display-md">수정 이력</h1>
        <p className="t-caption muted">
          관리자가 바꾸려고 한 요청은 성공·실패 모두, 로그인 시도까지 남아요. 비밀번호와 인증 숫자는 ***로 가려 저장해요. 조회는 남기지
          않지만, 회원 조회는 개인정보를 보는 일이라 남겨요.
        </p>
      </header>

      <form className="admin-inline-form" onSubmit={filter} role="search">
        <label className="admin-field">
          <span className="t-label-sm muted">아이디로 거르기</span>
          <input name="actor" defaultValue={actor} placeholder="전체" className="admin-mono" />
        </label>
        <button type="submit" className="admin-button">
          거르기
        </button>
        <button type="button" className="admin-button" onClick={() => setVersion((v) => v + 1)}>
          새로고침
        </button>
      </form>

      {state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
      {state.status === 'error' && (
        <div role="alert" className="admin-stack">
          <p className="t-caption muted">{errorMessage(state.error, '수정 이력을 불러오지 못했어요.')}</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </div>
      )}
      {state.status === 'done' &&
        (state.data.items.length === 0 ? (
          <p className="t-caption muted">{actor ? `${actor}의 기록이 없어요.` : '아직 기록이 없어요.'}</p>
        ) : (
          <div className="admin-card">
            <table className="admin-table">
              <thead>
                <tr>
                  <th scope="col">시간</th>
                  <th scope="col">누가</th>
                  <th scope="col">무엇을</th>
                  <th scope="col">결과</th>
                  <th scope="col">IP</th>
                </tr>
              </thead>
              <tbody>
                {state.data.items.map((entry) => (
                  <Row key={entry.id} entry={entry} />
                ))}
                {/* 거르기·새로고침하면 붙인 페이지도 처음부터 */}
                <MorePages key={`${actor}#${version}`} actor={actor} firstNext={state.data.nextBeforeId} />
              </tbody>
            </table>
          </div>
        ))}
    </div>
  )
}
