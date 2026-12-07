import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { SiteFooter } from '../../components/SiteFooter'
import { usePageTitle } from '../../hooks/usePageTitle'
import './AuthPage.css'

/** 로그인·가입 동의·로그인 완료 화면 공통 틀 */
export function AuthPage({ title, children }: { title: string; children: ReactNode }) {
  usePageTitle(title)
  return (
    <div className="screen auth-page">
      <header className="auth-page__header">
        <Link to="/" className="t-caption">
          ← 홈
        </Link>
      </header>
      <main className="auth-page__body">
        <p className="t-label-sm muted">ACCOUNT</p>
        <h1 className="t-display-lg">{title}</h1>
        {children}
      </main>
      <SiteFooter />
    </div>
  )
}
