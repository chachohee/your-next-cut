import { useEffect, useMemo, useState } from 'react'
import { Link, Navigate, NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import { ApiError } from '../api/client'
import { useApi } from '../hooks/useApi'
import { fetchAdminGenres, fetchAdminStories, fetchMe, logout, setUnauthorizedHandler } from './api'
import type { AdminContext } from './adminContext'
import type { AdminGenre, AdminMe, AdminStorySummary } from './types'
import './admin.css'

const loadSidebar = () => Promise.all([fetchAdminStories(), fetchAdminGenres()])

const PASSWORD_PATH = '/admin/password'

/** 작품이 몇 개 이상이면 제목 검색 칸을 보임 */
const SEARCH_FROM = 6

type GenreGroup = { code: string; name: string; stories: AdminStorySummary[] }

/** 대표 장르별로 묶음. 장르 관리의 순서대로, 작품이 없는 장르는 빼고. 장르 목록에 없는 코드는 맨 뒤 */
function groupByGenre(stories: AdminStorySummary[], genres: AdminGenre[]): GenreGroup[] {
  const order = [...genres].sort((a, b) => a.sortOrder - b.sortOrder)
  const groups: GenreGroup[] = order.map((g) => ({ code: g.code, name: g.name, stories: [] }))
  for (const story of stories) {
    let group = groups.find((g) => g.code === story.primaryGenreCode)
    if (!group) {
      group = { code: story.primaryGenreCode, name: story.primaryGenreCode, stories: [] }
      groups.push(group)
    }
    group.stories.push(story)
  }
  return groups.filter((g) => g.stories.length > 0)
}

function StoryLink({ story }: { story: AdminStorySummary }) {
  return (
    <li>
      <NavLink to={`/admin/stories/${story.id}`} className="admin-nav-item">
        <span>{story.title}</span>
        {story.status !== 'PUBLISHED' && <span className="t-label-sm admin-nav-item__meta">{story.status}</span>}
      </NavLink>
    </li>
  )
}

function Sidebar({ me, reloadKey }: { me: AdminMe; reloadKey: number }) {
  const { state } = useApi(loadSidebar, `sidebar-${reloadKey}`)
  const [stories, genres] = state.status === 'done' ? state.data : [[], []]
  const location = useLocation()
  const [query, setQuery] = useState('')
  // 펼친 장르
  const [opened, setOpened] = useState<Set<string>>(() => new Set())

  const groups = useMemo(() => groupByGenre(stories, genres), [stories, genres])
  const currentId = Number(location.pathname.match(/^\/admin\/stories\/(\d+)/)?.[1] ?? NaN)
  const currentGenre = stories.find((s) => s.id === currentId)?.primaryGenreCode
  // 다른 작품 화면으로 들어오면 그 작품의 장르를 펼침 (렌더 중 한 번만, 접는 건 사용자 마음)
  const [seenGenre, setSeenGenre] = useState<string | undefined>(undefined)
  if (currentGenre !== seenGenre) {
    setSeenGenre(currentGenre)
    if (currentGenre && !opened.has(currentGenre)) setOpened(new Set(opened).add(currentGenre))
  }
  const keyword = query.trim().toLowerCase()
  const matches = keyword ? stories.filter((s) => s.title.toLowerCase().includes(keyword)) : []

  const toggle = (code: string, open: boolean) =>
    setOpened((prev) => {
      const next = new Set(prev)
      if (open) next.add(code)
      else next.delete(code)
      return next
    })

  return (
    <nav className="admin-sidebar" aria-label="관리자 메뉴">
      <h2 className="t-label-sm muted">STORIES</h2>
      {stories.length >= SEARCH_FROM && (
        <input
          type="search"
          className="admin-sidebar__search"
          placeholder="작품 제목 검색"
          aria-label="작품 제목 검색"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
      )}
      {keyword ? (
        <ul aria-label="검색 결과">
          {matches.map((story) => (
            <StoryLink key={story.id} story={story} />
          ))}
          {matches.length === 0 && <li className="t-caption muted admin-sidebar__empty">맞는 작품이 없어요.</li>}
        </ul>
      ) : (
        <div className="admin-sidebar__groups">
          {groups.map((group) => (
            <details
              key={group.code}
              className="admin-genre-group"
              open={opened.has(group.code)}
              onToggle={(e) => toggle(group.code, e.currentTarget.open)}
            >
              <summary className="admin-nav-item admin-genre-group__summary">
                <span>{group.name}</span>
                <span className="t-label-sm admin-nav-item__meta">{group.stories.length}</span>
              </summary>
              <ul>
                {group.stories.map((story) => (
                  <StoryLink key={story.id} story={story} />
                ))}
              </ul>
            </details>
          ))}
        </div>
      )}
      {me.permissions.includes('STORY_EDIT') && (
        <ul>
          <li>
            <NavLink to="/admin/stories/new" className="admin-nav-item">
              + 새 작품
            </NavLink>
          </li>
        </ul>
      )}
      {state.status === 'error' && <p className="t-caption muted">목록을 불러오지 못했어요.</p>}

      <h2 className="t-label-sm muted">MANAGE</h2>
      <ul>
        <li>
          <NavLink to="/admin/genres" className="admin-nav-item">
            <span>장르 관리</span>
            <span className="t-label-sm admin-nav-item__meta">{genres.length > 0 && genres.length}</span>
          </NavLink>
        </li>
        {me.permissions.includes('MEMBER_VIEW') && (
          <li>
            <NavLink to="/admin/members" className="admin-nav-item">
              회원 조회
            </NavLink>
          </li>
        )}
        {me.permissions.includes('PUSH_SEND') && (
          <li>
            <NavLink to="/admin/push" className="admin-nav-item">
              알림 보내기
            </NavLink>
          </li>
        )}
      </ul>

      {me.root && (
        <>
          <h2 className="t-label-sm muted">ROOT</h2>
          <ul>
            <li>
              <NavLink to="/admin/accounts" className="admin-nav-item">
                관리자 계정
              </NavLink>
            </li>
            <li>
              <NavLink to="/admin/audit-logs" className="admin-nav-item">
                수정 이력
              </NavLink>
            </li>
          </ul>
        </>
      )}
    </nav>
  )
}

/** 관리자 화면 틀: 로그인 확인 + 위쪽 바 + 왼쪽 메뉴 (Figma 08) */
export function AdminLayout() {
  const location = useLocation()
  const navigate = useNavigate()
  const [meVersion, setMeVersion] = useState(0)
  const { state: me, reload } = useApi(fetchMe, `me#${meVersion}`)
  const [sidebarVersion, setSidebarVersion] = useState(0)

  // 쓰는 중에 로그인이 풀리면(30분 동안 요청 없음, 서버 재시작, 루트가 비활성화 등) 로그인 화면으로.
  // 로그인하면 보던 화면으로 돌아옴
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

  // 임시 비밀번호로 들어왔으면 비밀번호부터 (서버도 다른 API를 403으로 막음)
  const mustChangePassword = me.data.passwordChangeRequired
  if (mustChangePassword && location.pathname !== PASSWORD_PATH) {
    return <Navigate to={PASSWORD_PATH} replace />
  }

  const signOut = async () => {
    await logout().catch(() => undefined) // 이미 만료됐어도 로그인 화면으로
    navigate('/admin/login', { replace: true })
  }
  const context: AdminContext = {
    me: me.data,
    reloadSidebar: () => setSidebarVersion((v) => v + 1),
    reloadMe: () => setMeVersion((v) => v + 1),
  }

  return (
    <div className="admin" data-theme="base">
      {/* 키보드로 들어오면 위쪽 바·왼쪽 메뉴(8개)를 건너뛰고 본문으로. 포커스를 받을 때만 보임 */}
      <a href="#admin-main" className="admin-skip-link">
        본문으로 건너뛰기
      </a>
      <header className="admin-topbar">
        <Link to="/admin" className="admin-topbar__brand">
          다음 컷은 네가 <span className="t-label-sm admin-badge">ADMIN</span>
        </Link>
        <div className="admin-topbar__user">
          <span className="t-caption muted">
            {me.data.username}
            {me.data.root && <span className="t-label-sm admin-root-badge">ROOT</span>}
          </span>
          {!mustChangePassword && (
            <Link to="/admin/two-factor" className="admin-button">
              2단계 인증{me.data.twoFactorEnabled ? '' : ' 켜기'}
            </Link>
          )}
          {!me.data.root && !mustChangePassword && (
            <Link to={PASSWORD_PATH} className="admin-button">
              비밀번호 변경
            </Link>
          )}
          <button type="button" className="admin-button" onClick={signOut}>
            로그아웃
          </button>
        </div>
      </header>
      <div className={mustChangePassword ? 'admin-body is-single' : 'admin-body'}>
        {!mustChangePassword && <Sidebar me={me.data} reloadKey={sidebarVersion} />}
        <main id="admin-main" className="admin-main" tabIndex={-1}>
          <Outlet context={context} />
        </main>
      </div>
    </div>
  )
}
