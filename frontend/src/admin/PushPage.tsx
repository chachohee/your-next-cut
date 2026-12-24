import { useState, type FormEvent } from 'react'
import { useApi } from '../hooks/useApi'
import { useCan } from './adminContext'
import { errorMessage, fetchPushBroadcasts, previewPush, sendPush } from './api'
import type { PushBroadcastKind, PushPreview, PushResult } from './types'
import { useAdminTitle } from './useAdminTitle'

const KIND_LABEL: Record<string, string> = { NEW_STORY: '새 작품·새 회차 (광고)', NOTICE: '운영 공지', ATTENDANCE: '출석 리마인더 (자동)' }

const formatTime = (value: string) =>
  new Date(value).toLocaleString('ko-KR', { dateStyle: 'short', timeStyle: 'short' })

/**
 * /admin/push: 알림 보내기 (api.md 4.0-6, web-push.md). 권한 PUSH_SEND.
 * 미리보기(서버가 붙일 "(광고)"·수신거부 문구와 받을 기기 수) → 확인 → 보내기. 광고성은 밤 9시~아침 8시에 서버가 거절
 */
export function PushPage() {
  useAdminTitle('알림 보내기')
  const canSend = useCan('PUSH_SEND')
  if (!canSend) return <p className="t-caption muted">알림 보내기 권한이 있는 관리자만 쓸 수 있어요.</p>
  return <PushForm />
}

function PushForm() {
  const [kind, setKind] = useState<PushBroadcastKind>('NEW_STORY')
  const [text, setText] = useState('')
  const [url, setUrl] = useState('/')
  const [preview, setPreview] = useState<PushPreview | null>(null)
  const [result, setResult] = useState<PushResult | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [version, setVersion] = useState(0)
  const history = useApi(fetchPushBroadcasts, `push#${version}`)

  // 내용을 바꾸면 미리보기를 다시 봐야 보낼 수 있음
  const edit = (apply: () => void) => {
    apply()
    setPreview(null)
    setResult(null)
  }

  const showPreview = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      setPreview(await previewPush(kind, text.trim(), url.trim()))
    } catch (e) {
      setError(errorMessage(e, '미리보기를 만들지 못했어요.'))
    } finally {
      setBusy(false)
    }
  }

  const send = async () => {
    setBusy(true)
    setError(null)
    try {
      setResult(await sendPush(kind, text.trim(), url.trim()))
      setPreview(null)
      setText('')
      setVersion((v) => v + 1)
    } catch (e) {
      setError(errorMessage(e, '보내지 못했어요.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="admin-stack admin-stack--wide">
      <header className="admin-page-header">
        <p className="t-label-sm muted">PUSH</p>
        <h1 className="t-display-md">알림 보내기</h1>
        <p className="t-caption muted">
          알림을 켠 기기로 보내요. 제목과 광고 표시·수신거부 안내는 서버가 붙여요. 새 작품 알림은 광고성이라 밤 9시~아침
          8시(한국 시간)에는 보낼 수 없어요. 보낸 요청은 수정 이력에 남아요.
        </p>
      </header>

      <form className="admin-card" onSubmit={showPreview}>
        <fieldset className="admin-field">
          <legend className="t-label-sm muted">종류</legend>
          <div className="admin-tags">
            {(['NEW_STORY', 'NOTICE'] as const).map((value) => (
              <label key={value} className="admin-tag">
                <input type="radio" name="kind" checked={kind === value} onChange={() => edit(() => setKind(value))} />
                {KIND_LABEL[value]}
              </label>
            ))}
          </div>
        </fieldset>
        <label className="admin-field">
          <span className="t-label-sm muted">본문 (120자까지)</span>
          <textarea
            className="inspector__dialogue"
            value={text}
            maxLength={120}
            rows={3}
            required
            onChange={(e) => edit(() => setText(e.target.value))}
            placeholder="새 작품 「클로버 찾아요」가 나왔어요"
          />
        </label>
        <label className="admin-field">
          <span className="t-label-sm muted">누르면 열 화면 (사이트 경로, 예: /stories/6)</span>
          <input
            value={url}
            required
            pattern={String.raw`/(?:[^\/\\\s].*)?`}
            className="admin-mono"
            onChange={(e) => edit(() => setUrl(e.target.value))}
          />
        </label>
        <div className="admin-inline-form">
          <button type="submit" className="admin-button" disabled={busy}>
            미리보기
          </button>
        </div>
      </form>

      {preview && (
        <section className="admin-card" aria-labelledby="push-preview">
          <h2 id="push-preview" className="admin-card__title">
            이렇게 보내요
          </h2>
          <div className="admin-push-preview">
            <p className="t-body-strong">{preview.title}</p>
            <p className="t-body admin-pre">{preview.body}</p>
          </div>
          <p className="t-caption muted">받을 기기 {preview.targets}대</p>
          {preview.quietHours ? (
            <p className="t-caption admin-error" role="alert">
              지금은 광고성 알림을 보낼 수 없는 시간이에요 (밤 9시~아침 8시).
            </p>
          ) : (
            <div className="admin-inline-form">
              <button type="button" className="admin-button" onClick={send} disabled={busy || preview.targets === 0}>
                {busy ? '보내는 중…' : `${preview.targets}대에 보내기`}
              </button>
            </div>
          )}
        </section>
      )}

      {result && (
        <p className="t-caption" role="status">
          보냈어요: 성공 {result.sent} · 만료로 정리 {result.gone} · 실패 {result.failed} (대상 {result.targets})
        </p>
      )}
      {error && (
        <p className="t-caption admin-error" role="alert">
          {error}
        </p>
      )}

      <section className="admin-card" aria-labelledby="push-history">
        <h2 id="push-history" className="admin-card__title">
          최근 보낸 알림
        </h2>
        {history.state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
        {history.state.status === 'error' && <p className="t-caption muted">불러오지 못했어요.</p>}
        {history.state.status === 'done' &&
          (history.state.data.length === 0 ? (
            <p className="t-caption muted">아직 보낸 알림이 없어요.</p>
          ) : (
            <table className="admin-table">
              <thead>
                <tr>
                  <th scope="col">시간</th>
                  <th scope="col">종류</th>
                  <th scope="col">본문</th>
                  <th scope="col">결과</th>
                  <th scope="col">보낸 사람</th>
                </tr>
              </thead>
              <tbody>
                {history.state.data.map((b) => (
                  <tr key={b.id}>
                    <td className="t-caption muted admin-nowrap">{formatTime(b.createdAt)}</td>
                    <td>{KIND_LABEL[b.kind]}</td>
                    <td className="admin-pre">{b.body}</td>
                    <td className="admin-mono admin-nowrap">
                      {b.sent}/{b.targets}
                      {b.gone + b.failed > 0 && ` (만료 ${b.gone}, 실패 ${b.failed})`}
                    </td>
                    <td className="admin-mono">{b.sentBy}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          ))}
      </section>
    </div>
  )
}
