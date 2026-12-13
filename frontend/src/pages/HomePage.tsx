import { Link, useSearchParams } from 'react-router'
import { fetchGenres, fetchStories } from '../api/catalog'
import { fetchAllMyEndings } from '../api/endings'
import type { StorySummary } from '../api/types'
import { SceneFrame } from '../components/SceneFrame'
import { AccountBox } from '../components/AccountBox'
import { SiteFooter } from '../components/SiteFooter'
import { genreLabel, pad } from '../format'
import { useApi } from '../hooks/useApi'
import { usePageTitle } from '../hooks/usePageTitle'
import { themeOf } from '../theme'
import './HomePage.css'

function StoryMeta({ story }: { story: StorySummary }) {
  return (
    <p className="t-label-sm story-meta">
      EP.{pad(story.episodeCount)}
      <span aria-hidden="true"> · </span>선택 {story.choiceCount}
      <span aria-hidden="true"> · </span>엔딩 {story.endingCount}
    </p>
  )
}

/** NEW·HOT 표시. 둘 다면 둘 다. 색만으로 구분하지 않게 글자로 씀 */
function StoryBadges({ story }: { story: StorySummary }) {
  if (!story.isNew && !story.hot) return null
  return (
    <>
      {story.isNew && <span className="story-badge story-badge--new t-label-sm">NEW</span>}
      {story.hot && <span className="story-badge story-badge--hot t-label-sm">HOT</span>}
    </>
  )
}

function FeaturedCard({ story }: { story: StorySummary }) {
  return (
    <Link to={`/stories/${story.id}`} className="featured-card" data-theme={themeOf(story.primaryGenre)}>
      <SceneFrame imageUrl={story.thumbnailUrl} placeholder="SCENE" corners="top-right" />
      <span className="featured-card__fade" aria-hidden="true" />
      <span className="featured-card__tags">
        <span className="featured-card__tag t-label-sm">{genreLabel(story.primaryGenre)}</span>
        <StoryBadges story={story} />
      </span>
      <div className="featured-card__text">
        <h3 className="t-display-lg">{story.title}</h3>
        <p className="t-caption featured-card__logline">{story.logline}</p>
        <StoryMeta story={story} />
      </div>
    </Link>
  )
}

function RowCard({ story }: { story: StorySummary }) {
  const theme = themeOf(story.primaryGenre)
  return (
    <Link to={`/stories/${story.id}`} className="row-card">
      <div className="row-card__thumb" data-theme={theme}>
        <SceneFrame imageUrl={story.thumbnailUrl} placeholder="SCENE" />
      </div>
      <div className="row-card__text">
        <span className="row-card__tags">
          <span className="t-label-sm row-card__genre" data-theme={theme}>
            {genreLabel(story.primaryGenre)}
          </span>
          <StoryBadges story={story} />
        </span>
        <h3 className="t-display-md">{story.title}</h3>
        <p className="t-caption muted">{story.logline}</p>
        <StoryMeta story={story} />
      </div>
    </Link>
  )
}

export function HomePage() {
  const [params, setParams] = useSearchParams()
  const selected = params.get('genre') ?? undefined
  usePageTitle('')

  const genres = useApi(fetchGenres, 'genres').state
  const { state: stories, reload } = useApi(() => fetchStories(selected), selected ?? '')
  // 헤더의 "엔딩 도감 2/8": 모든 작품의 내가 본 엔딩 / 전체 엔딩 (실패하면 숫자 없이 링크만)
  const endings = useApi(fetchAllMyEndings, 'my-endings').state
  const dex =
    endings.status === 'done'
      ? endings.data.reduce(
          (sum, { collection }) => ({ found: sum.found + collection.found, total: sum.total + collection.total }),
          { found: 0, total: 0 },
        )
      : null

  const select = (code?: string) => setParams(code ? { genre: code } : {}, { replace: true })
  const genreList = genres.status === 'done' ? genres.data : []
  const comingSoon = genreList.filter((g) => g.storyCount === 0)

  return (
    <div className="screen">
      <header className="home-header">
        <div>
          <p className="t-label-sm muted">YOUR NEXT CUT</p>
          <h1 className="t-display-lg">다음 컷은 네가</h1>
        </div>
        <nav className="home-header__links" aria-label="내 기록">
          <Link to="/me/library" className="t-caption home-header__dex">
            보관함
          </Link>
          <Link to="/endings" className="t-caption home-header__dex">
            엔딩 도감
            {dex && dex.total > 0 && (
              <span className="t-label home-header__count">
                {' '}
                {dex.found}/{dex.total}
                <span className="visually-hidden"> 발견</span>
              </span>
            )}
          </Link>
        </nav>
        {/* 내 계정은 위 줄 오른쪽: 아래 줄(제목·보관함·도감)은 좁은 화면에서 자리가 없음 */}
        <Link to="/me" className="t-label-sm muted home-header__account">
          내 계정
        </Link>
      </header>

      <nav className="genre-chips" aria-label="장르">
        <button type="button" className="chip" aria-pressed={!selected} onClick={() => select()}>
          전체
        </button>
        {genreList.map((g) => (
          <button
            key={g.code}
            type="button"
            className="chip"
            aria-pressed={selected === g.code}
            onClick={() => select(g.code)}
          >
            {g.name}
          </button>
        ))}
      </nav>

      <main className="home-content">
        <section aria-labelledby="now-playing">
          <div className="section-head">
            <h2 id="now-playing" className="t-label">
              NOW PLAYING
            </h2>
            {stories.status === 'done' && <span className="t-label-sm muted">{stories.data.length}편 공개</span>}
          </div>

          {stories.status === 'loading' && <p className="t-caption muted home-message">불러오는 중…</p>}
          {stories.status === 'error' && (
            <div className="home-message" role="alert">
              <p className="t-caption muted">작품을 불러오지 못했어요.</p>
              <button type="button" className="chip" onClick={reload}>
                다시 시도
              </button>
            </div>
          )}
          {stories.status === 'done' && stories.data.length === 0 && (
            <p className="t-caption muted home-message">이 장르는 아직 준비 중이에요.</p>
          )}
          {stories.status === 'done' && stories.data.length > 0 && (
            <ul className="story-list">
              {stories.data.map((story, i) => (
                <li key={story.id}>{i === 0 ? <FeaturedCard story={story} /> : <RowCard story={story} />}</li>
              ))}
            </ul>
          )}
        </section>

        {comingSoon.length > 0 && (
          <section aria-labelledby="coming-soon">
            <div className="section-head">
              <h2 id="coming-soon" className="t-label">
                COMING SOON
              </h2>
              <span className="t-label-sm muted">장르 {comingSoon.length}개 준비 중</span>
            </div>
            <ul className="soon-grid">
              {comingSoon.map((g) => (
                <li key={g.code} className="soon-card">
                  <span className="t-body-strong">{g.name}</span>
                  <span className="t-label-sm muted">준비 중</span>
                </li>
              ))}
            </ul>
          </section>
        )}
      </main>

      <AccountBox />
      <SiteFooter />
    </div>
  )
}
