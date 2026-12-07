import { Link, useLocation } from 'react-router'
import { useCan } from './adminContext'
import { useAdminTitle } from './useAdminTitle'

/** /admin: 왼쪽에서 작품을 고르기 전 */
export function AdminHome() {
  useAdminTitle('')
  const canEdit = useCan('STORY_EDIT')
  const passwordChanged = (useLocation().state as { passwordChanged?: boolean } | null)?.passwordChanged
  return (
    <div className="admin-stack">
      {passwordChanged && (
        <p className="t-caption muted" role="status">
          비밀번호를 바꿨어요.
        </p>
      )}
      <header className="admin-page-header">
        <p className="t-label-sm muted">ADMIN</p>
        <h1 className="t-display-md">작품을 골라 주세요</h1>
        <p className="t-caption muted">
          {canEdit ? (
            <>
              왼쪽 목록에서 작품을 고르거나{' '}
              <Link to="/admin/stories/new" className="admin-link">
                새 작품
              </Link>
              을 만들어요.
            </>
          ) : (
            '왼쪽 목록에서 작품을 골라요. 작품 편집 권한이 없어 읽기만 할 수 있어요.'
          )}
        </p>
      </header>
    </div>
  )
}

/** /admin/episodes/:episodeId: 그래프 에디터는 다음 PR */
