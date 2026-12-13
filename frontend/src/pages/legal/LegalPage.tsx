import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { SiteFooter } from '../../components/SiteFooter'
import { usePageTitle } from '../../hooks/usePageTitle'
import './LegalPage.css'

type Props = {
  label: string
  title: string
  /** 시행일 등 제목 아래 한 줄 */
  meta?: ReactNode
  children: ReactNode
}

/** 개인정보처리방침·이용약관·AI 이미지·음성 안내 공통 틀 (compliance.md 1·2·19번) */
export function LegalPage({ label, title, meta, children }: Props) {
  usePageTitle(title)
  return (
    <div className="screen legal-page">
      <header className="legal-page__header">
        <Link to="/" className="t-caption">
          ← 홈
        </Link>
      </header>
      <main className="legal-page__body">
        <p className="t-label-sm muted">{label}</p>
        <h1 className="t-display-lg">{title}</h1>
        {meta && <p className="t-caption muted">{meta}</p>}
        {children}
      </main>
      <SiteFooter />
    </div>
  )
}

/**
 * 아직 정하지 않은 값. 추측으로 채우지 않고 화면에 그대로 "미정"으로 보이게 둠 (CLAUDE.md 문서 규칙).
 * 공개 전에 모두 채워야 함 (compliance.md 공개 전 할 일)
 */
export function Undecided({ what }: { what: string }) {
  return (
    <mark className="legal-undecided" title={`미정: ${what}`}>
      [ 미정: {what} ]
    </mark>
  )
}

/** 정해졌으면 값, 아니면 [ 미정 ] */
export function Value({ value, what }: { value: string | undefined; what: string }) {
  return value ? <>{value}</> : <Undecided what={what} />
}
