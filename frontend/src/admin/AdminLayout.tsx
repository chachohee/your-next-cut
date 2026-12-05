import { useEffect, useState } from 'react'
import { Link, Navigate, NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import { ApiError } from '../api/client'
import { useApi } from '../hooks/useApi'
import { fetchAdminGenres, fetchAdminStories, fetchMe, logout, setUnauthorizedHandler } from './api'
import type { AdminContext } from './adminContext'
import './admin.css'


const loadSidebar = () => Promise.all([fetchAdminStories(), fetchAdminGenres()])

function Sidebar({ reloadKey }: { reloadKey: number }) {
  const { state } = useApi(loadSidebar, `sidebar-${reloadKey}`)
  const [stories, genres] = state.status === 'done' ? state.data : [[], []]

  return (
    <nav className="admin-sidebar" aria-label="관리자 메뉴">
      <h2 className="t-label-sm muted">STORIES</h2>
      <ul>
        {stories.map((story) => (
          <li key={story.id}>
            <NavLink to={`/admin/stories/${story.id}`} className="admin-nav-item">
              <span>{story.title}</span>
              <span className="t-label-sm admin-nav-item__meta">
                {story.status === 'DRAFT' && 'DRAFT · '}
                {story.primaryGenreCode.slice(0, 3)}
              </span>
            </NavLink>
          </li>
        ))}
        <li>
          <NavLink to="/admin/stories/new" className="admin-nav-item">
            + 새 작품
          </NavLink>
        </li>
      </ul>
      {state.status === 'error' && <p className="t-caption muted">목록을 불러오지 못했어요.</p>}

      <h2 className="t-label-sm muted">MANAGE</h2>
      <ul>
        <li>
          <NavLink to="/admin/genres" className="admin-nav-item">
            <span>장르 관리</span>
            <span className="t-label-sm admin-nav-item__meta">{genres.length > 0 && genres.length}</span>
          </NavLink>
        </li>
      </ul>
    </nav>
  )
}

/** 관리자 화면 틀: 로그인 확인 + 위쪽 바 + 왼쪽 메뉴 (Figma 08) */
export function AdminLayout() {
  const location = useLocation()
  const navigate = useNavigate()
  const { state: me, reload } = useApi(fetchMe, 'me')
  const [sidebarVersion, setSidebarVersion] = useState(0)

  // 쓰는 중에 로그인이 풀리면(30분 동안 요청 없음, 서버 재시작 등) 로그인 화면으로. 로그인하면 보던 화면으로 돌아옴
  useEffect(() => {
    setUnauthorizedHandler(() =>
      navigate('/admin/login', { replace: true, state: { from: location.pathname, expired: true } }),
    )
    return () => setUnauthorizedHandler(null)
  }, [navigate, location.pathname])

  if (me.status === 'loading') {
    return <div className="admin" data-theme="base" />
  }
  if (me.status === 'error') {
    if (me.error instanceof ApiError && me.error.status === 401) {
      return <Navigate to="/admin/login" replace state={{ from: location.pathname }} />
    }
    return (
      <div className="admin" data-theme="base">
        <main className="page-message" role="alert">
          <p className="t-caption muted">관리자 서버에 연결하지 못했어요.</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </main>
      </div>
    )
  }

  const signOut = async () => {
    await logout().catch(() => undefined) // 이미 만료됐어도 로그인 화면으로
    navigate('/admin/login', { replace: true })
  }
  const reloadSidebar = () => setSidebarVersion((v) => v + 1)

  return (
    <div className="admin" data-theme="base">
      <header className="admin-topbar">
        <Link to="/admin" className="admin-topbar__brand">
          다음 컷은 네가 <span className="t-label-sm admin-badge">ADMIN</span>
        </Link>
        <div className="admin-topbar__user">
          <span className="t-caption muted">{me.data.username}</span>
          <button type="button" className="admin-button" onClick={signOut}>
            로그아웃
          </button>
        </div>
      </header>
      <div className="admin-body">
        <Sidebar reloadKey={sidebarVersion} />
        <main className="admin-main">
          <Outlet context={{ reloadSidebar } satisfies AdminContext} />
        </main>
      </div>
    </div>
  )
}
