import { Link } from 'react-router'
import { fetchBookmarks, fetchPlays, type Bookmark, type PlayHistory } from '../api/library'
import { AccountBox } from '../components/AccountBox'
import { SceneFrame } from '../components/SceneFrame'
import { SiteFooter } from '../components/SiteFooter'
import { genreLabel, pad } from '../format'
import { useApi } from '../hooks/useApi'
import { usePageTitle } from '../hooks/usePageTitle'
import { themeOf } from '../theme'
import './LibraryPage.css'

const dateLabel = (value: string) => new Date(value).toLocaleDateString('ko-KR', { month: 'long', day: 'numeric' })

/** 진행 중이면 플레이 화면으로 바로 이어 보고, 끝났으면 작품 상세(다른 엔딩 보러 가기) */
function PlayRow({ play }: { play: PlayHistory }) {
  const theme = themeOf(play.primaryGenre)
  return (
    <Link to={play.finished ? `/stories/${play.storyId}` : `/sessions/${play.sessionId}`} className="library-card">
      <div className="library-card__thumb" data-theme={theme}>
        <SceneFrame imageUrl={play.thumbnailUrl} placeholder="SCENE" reveal />
      </div>
      <div className="library-card__text">
        <span className="t-label-sm library-card__meta" data-theme={theme}>
          {genreLabel(play.primaryGenre)} · EP.{pad(play.episodeNo)}
        </span>
        <h3 className="t-body-strong">{play.storyTitle}</h3>
        <p className="t-caption muted">
          {play.finished ? `엔딩 · ${play.endingTitle ?? ''}` : '이어 보는 중'} · {dateLabel(play.lastPlayedAt)}
        </p>
        <p className="t-label-sm muted">
          엔딩 {play.foundEndings}/{play.endingCount}
        </p>
      </div>
      <span className="t-caption library-card__action">{play.finished ? '다시 보기' : '이어보기'}</span>
    </Link>
  )
}

function BookmarkRow({ bookmark }: { bookmark: Bookmark }) {
  const theme = themeOf(bookmark.primaryGenre)
  return (
    <Link to={`/stories/${bookmark.storyId}`} className="library-card">
      <div className="library-card__thumb" data-theme={theme}>
        <SceneFrame imageUrl={bookmark.thumbnailUrl} placeholder="SCENE" reveal />
      </div>
      <div className="library-card__text">
        <span className="t-label-sm library-card__meta" data-theme={theme}>
          {genreLabel(bookmark.primaryGenre)}
        </span>
        <h3 className="t-body-strong">{bookmark.title}</h3>
        <p className="t-caption muted">{bookmark.logline}</p>
      </div>
    </Link>
  )
}

/** 목록 한 칸: 불러오는 중·실패·비었음·목록 */
function Shelf<T>({
  id,
  title,
  state,
  reload,
  empty,
  render,
}: {
  id: string
  title: string
  state: ReturnType<typeof useApi<T[]>>['state']
  reload: () => void
  empty: string
  render: (item: T) => React.ReactNode
}) {
  return (
    <section className="library-shelf" aria-labelledby={id}>
      <div className="section-head library-shelf__head">
        <h2 id={id} className="t-label">
          {title}
        </h2>
        {state.status === 'done' && <span className="t-label-sm muted">{state.data.length}</span>}
      </div>
      {state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
      {state.status === 'error' && (
        <div role="alert" className="library-shelf__error">
          <p className="t-caption muted">불러오지 못했어요.</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </div>
      )}
      {state.status === 'done' && state.data.length === 0 && <p className="t-caption muted">{empty}</p>}
      {state.status === 'done' && state.data.length > 0 && <ul className="library-list">{state.data.map(render)}</ul>}
    </section>
  )
}

/** 내 보관함 (api.md 3.16·3.17): 최근 플레이 + 나중에 볼 작품 */
export function LibraryPage() {
  usePageTitle('보관함')
  const plays = useApi(fetchPlays, 'plays')
  const bookmarks = useApi(fetchBookmarks, 'bookmarks')

  return (
    <div className="screen">
      <header className="library-header">
        <Link to="/" className="t-label-sm muted">
          <span aria-hidden="true">← </span>홈
        </Link>
        <p className="t-label-sm library-header__eyebrow">MY SHELF</p>
        <h1 className="t-display-lg">보관함</h1>
      </header>

      <main className="library-content">
        <Shelf
          id="recent-plays"
          title="최근 플레이"
          state={plays.state}
          reload={plays.reload}
          empty="아직 플레이한 작품이 없어요."
          render={(play) => (
            <li key={play.episodeId}>
              <PlayRow play={play} />
            </li>
          )}
        />
        <Shelf
          id="bookmarks"
          title="나중에 볼 작품"
          state={bookmarks.state}
          reload={bookmarks.reload}
          empty={'작품 화면의 "나중에 볼래요"를 누르면 여기에 모여요.'}
          render={(bookmark) => (
            <li key={bookmark.storyId}>
              <BookmarkRow bookmark={bookmark} />
            </li>
          )}
        />
      </main>
      <AccountBox />
      <SiteFooter />
    </div>
  )
}
