import { Link } from 'react-router'
import { SiteFooter } from '../components/SiteFooter'
import { usePageTitle } from '../hooks/usePageTitle'

type Props = {
  label?: string
  message: string
}

/** 없는 화면·없는 작품, 그리고 아직 만들지 않은 화면 */
export function NotFoundPage({ label = 'NOT FOUND', message }: Props) {
  usePageTitle(message)
  return (
    <div className="screen">
      <main className="page-message page-message--full">
        <p className="t-label-sm muted">{label}</p>
        <h1 className="t-display-lg">{message}</h1>
        <Link to="/" className="t-caption page-message__link">
          홈으로
        </Link>
      </main>
      <SiteFooter />
    </div>
  )
}
