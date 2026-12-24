import { useState, type FormEvent } from 'react'
import { POINT_REASON_LABEL } from '../api/points'
import { useApi } from '../hooks/useApi'
import { useCan } from './adminContext'
import { errorMessage, fetchMember } from './api'
import type { AdminMember } from './types'
import { useAdminTitle } from './useAdminTitle'

const PROVIDER_LABEL: Record<AdminMember['provider'], string> = { KAKAO: '카카오', GOOGLE: 'Google' }

const formatTime = (value: string) =>
  new Date(value).toLocaleString('ko-KR', { dateStyle: 'short', timeStyle: 'short' })

/** /admin/members: 회원번호로 회원 한 명을 봄 (api.md 4.0-5). 권한 MEMBER_VIEW, 조회도 수정 이력에 남음 */
export function MembersPage() {
  useAdminTitle('회원 조회')
  const canView = useCan('MEMBER_VIEW')
  const [memberId, setMemberId] = useState<number | null>(null)
  const [invalid, setInvalid] = useState(false)

  if (!canView) {
    return <p className="t-caption muted">회원 조회 권한이 있는 관리자만 볼 수 있어요.</p>
  }

  const search = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const value = String(new FormData(event.currentTarget).get('memberId')).trim()
    const id = Number(value)
    const ok = /^\d+$/.test(value) && id > 0
    setInvalid(!ok)
    setMemberId(ok ? id : null)
  }

  return (
    <div className="admin-stack admin-stack--wide">
      <header className="admin-page-header">
        <p className="t-label-sm muted">MEMBER</p>
        <h1 className="t-display-md">회원 조회</h1>
        <p className="t-caption muted">
          문의한 회원이 알려 준 회원번호(내 계정 › 로그인·동의 내역)로 찾아요. 누가 언제 어느 회원을 봤는지 수정 이력에
          남아요. 카카오·Google 식별값은 문의 처리에 쓰지 않아 보여 주지 않아요.
        </p>
        <p className="t-caption">
          <strong>회원번호만으로는 본인 확인이 안 돼요.</strong> 문의 내용(로그인 방식, 날짜)과 맞는지 확인하고, 계정
          정보는 답장에 적지 말고 앱의 내 계정에서 확인하도록 안내해 주세요.
        </p>
      </header>

      <form className="admin-inline-form" onSubmit={search} role="search">
        <label className="admin-field">
          <span className="t-label-sm muted">회원번호</span>
          <input
            name="memberId"
            inputMode="numeric"
            autoComplete="off"
            className="admin-mono"
            aria-invalid={invalid}
            aria-describedby={invalid ? 'member-id-error' : undefined}
          />
        </label>
        <button type="submit" className="admin-button">
          찾기
        </button>
      </form>
      {invalid && (
        <p id="member-id-error" className="t-caption admin-error" role="alert">
          회원번호는 숫자로 입력해 주세요.
        </p>
      )}

      {memberId !== null && <MemberDetail key={memberId} id={memberId} />}
    </div>
  )
}

function MemberDetail({ id }: { id: number }) {
  const { state, reload } = useApi(() => fetchMember(id), `member#${id}`)

  if (state.status === 'loading') return <p className="t-caption muted">불러오는 중…</p>
  if (state.status === 'error') {
    return (
      <div role="alert" className="admin-stack">
        <p className="t-caption muted">{errorMessage(state.error, '회원 정보를 불러오지 못했어요.')}</p>
        <button type="button" className="chip" onClick={reload}>
          다시 시도
        </button>
      </div>
    )
  }

  const m = state.data
  return (
    <>
      <section className="admin-card" aria-labelledby="member-basic">
        <h2 id="member-basic" className="admin-card__title">
          회원번호 {m.id}
        </h2>
        <table className="admin-table">
          <tbody>
            <tr>
              <th scope="row">로그인 방식</th>
              <td>
                {PROVIDER_LABEL[m.provider]}
              </td>
            </tr>
            <tr>
              <th scope="row">가입</th>
              <td>{formatTime(m.joinedAt)}</td>
            </tr>
            <tr>
              <th scope="row">마지막 로그인</th>
              <td>{formatTime(m.lastLoginAt)}</td>
            </tr>
            <tr>
              <th scope="row">동의</th>
              <td>
                이용약관 {formatTime(m.agreements.terms)} · 개인정보 {formatTime(m.agreements.privacy)} · 만 14세{' '}
                {formatTime(m.agreements.age)}
              </td>
            </tr>
          </tbody>
        </table>
      </section>

      <section className="admin-card" aria-labelledby="member-points">
        <h2 id="member-points" className="admin-card__title">
          포인트 {m.points.balance.toLocaleString()}P
        </h2>
        {m.points.expiring.length > 0 && (
          <p className="t-caption muted">
            소멸 예정:{' '}
            {m.points.expiring.map((e) => `${formatTime(e.expiresAt)} ${e.amount.toLocaleString()}P`).join(', ')}
          </p>
        )}
        {m.points.history.length === 0 ? (
          <p className="t-caption muted">포인트 내역이 없어요.</p>
        ) : (
          <table className="admin-table">
            <caption className="t-caption muted">최근 50줄 (최신순)</caption>
            <thead>
              <tr>
                <th scope="col">시간</th>
                <th scope="col">사유</th>
                <th scope="col">변동</th>
                <th scope="col">잔액</th>
              </tr>
            </thead>
            <tbody>
              {m.points.history.map((h) => (
                <tr key={h.id}>
                  <td className="t-caption muted admin-nowrap">{formatTime(h.createdAt)}</td>
                  <td>{POINT_REASON_LABEL[h.reason]}</td>
                  <td className="admin-mono">{h.amount > 0 ? `+${h.amount}` : h.amount}</td>
                  <td className="admin-mono">{h.balanceAfter}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <section className="admin-card" aria-labelledby="member-attendance">
        <h2 id="member-attendance" className="admin-card__title">
          출석
        </h2>
        {m.attendance.length === 0 ? (
          <p className="t-caption muted">출석 기록이 없어요.</p>
        ) : (
          <table className="admin-table">
            <caption className="t-caption muted">최근 30번 (최신순)</caption>
            <thead>
              <tr>
                <th scope="col">날짜</th>
                <th scope="col">연속</th>
                <th scope="col">보상</th>
              </tr>
            </thead>
            <tbody>
              {m.attendance.map((a) => (
                <tr key={a.date}>
                  <td className="admin-mono">{a.date}</td>
                  <td>{a.streak}일째</td>
                  <td className="admin-mono">{a.reward > 0 ? `+${a.reward}P` : '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </>
  )
}
