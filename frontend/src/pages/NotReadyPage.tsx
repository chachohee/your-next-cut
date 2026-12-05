import { Link } from 'react-router'
import { SiteFooter } from '../components/SiteFooter'

/** 아직 만들지 않은 화면. 다음 PR에서 하나씩 채움 */
export function NotReadyPage() {
  return (
    <div className="screen">
      <main style={{ padding: '56px 20px', display: 'flex', flexDirection: 'column', gap: 12 }}>
        <p className="t-label-sm muted">COMING SOON</p>
        <h1 className="t-display-lg" style={{ margin: 0 }}>
          아직 준비 중인 화면이에요
        </h1>
        <Link to="/" className="t-caption" style={{ textDecoration: 'underline' }}>
          홈으로
        </Link>
      </main>
      <SiteFooter />
    </div>
  )
}
