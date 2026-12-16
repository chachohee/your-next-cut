import { Link } from 'react-router'

/** 내 계정과 그 하위 화면(포인트 내역·로그인·동의 내역)이 같이 쓰는 머리 */
export function AccountHeader({ title, back }: { title: string; back: { to: string; label: string } }) {
  return (
    <header className="account-header">
      <Link to={back.to} className="t-label-sm muted">
        <span aria-hidden="true">← </span>
        {back.label}
      </Link>
      <p className="t-label-sm account-header__eyebrow">MY ACCOUNT</p>
      <h1 className="t-display-lg">{title}</h1>
    </header>
  )
}
