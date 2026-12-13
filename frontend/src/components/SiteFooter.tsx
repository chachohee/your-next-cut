import { Link } from 'react-router'
import './SiteFooter.css'

/** 법적 고지·AI 이미지·음성 안내 (와이어프레임 v0.2, compliance.md) */
export function SiteFooter() {
  return (
    <footer className="site-footer">
      <nav aria-label="안내">
        <ul>
          <li>
            <Link to="/privacy" className="site-footer__strong">
              개인정보처리방침
            </Link>
          </li>
          <li>
            <Link to="/terms">이용약관</Link>
          </li>
          <li>
            <Link to="/me/records">내 기록 지우기</Link>
          </li>
          <li>
            <Link to="/ai-notice">AI 이미지·음성 안내</Link>
          </li>
        </ul>
      </nav>
    </footer>
  )
}
