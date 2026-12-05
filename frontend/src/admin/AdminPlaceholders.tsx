import { Link } from 'react-router'

/** /admin: 왼쪽에서 작품을 고르기 전 */
export function AdminHome() {
  return (
    <div className="admin-stack">
      <header className="admin-page-header">
        <p className="t-label-sm muted">ADMIN</p>
        <h1 className="t-display-md">작품을 골라 주세요</h1>
        <p className="t-caption muted">
          왼쪽 목록에서 작품을 고르거나 <Link to="/admin/stories/new" className="admin-link">새 작품</Link>을 만들어요.
        </p>
      </header>
    </div>
  )
}

/** /admin/episodes/:episodeId: 그래프 에디터는 다음 PR */
export function EpisodeEditorPlaceholder() {
  return (
    <div className="admin-stack">
      <header className="admin-page-header">
        <p className="t-label-sm muted">COMING SOON</p>
        <h1 className="t-display-md">그래프 에디터</h1>
        <p className="t-caption muted">장면·선택지 편집, 그래프 검증, 공개는 다음 단계에서 만들어요.</p>
      </header>
    </div>
  )
}
