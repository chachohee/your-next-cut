import { Link, useSearchParams } from 'react-router'
import { fetchGenres, fetchStories } from '../api/catalog'
import { fetchAllMyEndings } from '../api/endings'
import { fetchPlays, type PlayHistory } from '../api/library'
import type { StorySummary } from '../api/types'
import { SceneFrame } from '../components/SceneFrame'
import { AccountBox } from '../components/AccountBox'
import { PushPrompt } from '../components/PushPrompt'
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

/** 제목 줄: 제목 + NEW·HOT (둘 다면 둘 다). 제목 바로 옆이라 새 작품인지 한눈에. 색만으로 구분하지 않게 글자로 씀 */
function StoryTitle({ story, className }: { story: StorySummary; className: string }) {
  return (
    <div className="story-title-row">
      <h3 className={className}>{story.title}</h3>
      {story.isNew && <span className="story-badge story-badge--new t-label-sm">NEW</span>}
      {story.hot && <span className="story-badge story-badge--hot t-label-sm">HOT</span>}
    </div>
  )
}

function FeaturedCard({ story }: { story: StorySummary }) {
  return (
    <Link to={`/stories/${story.id}`} className="featured-card" data-theme={themeOf(story.primaryGenre)}>
      {/* 첫 화면 맨 위 그림: lazy로 미루지 않고 먼저 받음 */}
      <SceneFrame imageUrl={story.thumbnailUrl} placeholder="SCENE" corners="top-right" priority reveal />
      <span className="featured-card__fade" aria-hidden="true" />
      <span className="featured-card__tag t-label-sm">{genreLabel(story.primaryGenre)}</span>
      <div className="featured-card__text">
        <StoryTitle story={story} className="t-display-lg" />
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
        <SceneFrame imageUrl={story.thumbnailUrl} placeholder="SCENE" reveal />
      </div>
      <div className="row-card__text">
        <span className="t-label-sm row-card__genre" data-theme={theme}>
          {genreLabel(story.primaryGenre)}
        </span>
        <StoryTitle story={story} className="t-display-md" />
        <p className="t-caption muted">{story.logline}</p>
        <StoryMeta story={story} />
      </div>
    </Link>
  )
}

/**
 * 이어보기: 끝내지 않은 가장 최근 플레이 하나 (보관함 '내 플레이'와 같은 /api/me/plays, 최근 순).
 * 중간에 나갔다가 홈으로 돌아온 사람이 보관함을 몰라도 바로 이어 보게
 */
function ContinueCard({ play }: { play: PlayHistory }) {
  return (
    <section aria-labelledby="continue-title">
      <div className="section-head">
        <h2 id="continue-title" className="t-label">
          CONTINUE
        </h2>
        <Link to="/me/library" className="t-label-sm muted">
          보관함
        </Link>
      </div>
      <Link to={`/sessions/${play.sessionId}`} className="continue-card" data-theme={themeOf(play.primaryGenre)}>
        <div className="continue-card__thumb">
          <SceneFrame imageUrl={play.thumbnailUrl} placeholder="SCENE" reveal />
        </div>
        <div className="continue-card__text">
          <p className="t-body-strong">{play.storyTitle}</p>
          <p className="t-caption muted">
            {play.episodeNo}화 {play.episodeTitle && `· ${play.episodeTitle}`}
          </p>
        </div>
        <span className="continue-card__go t-caption">이어보기</span>
      </Link>
    </section>
  )
}

/** 작품 목록을 불러오는 동안: 대표 카드 1개 + 목록 3줄 모양의 자리 (글자는 화면 읽기 프로그램에만) */
function StoryListSkeleton() {
  return (
    <div className="story-list" role="status">
      <span className="visually-hidden">작품을 불러오는 중</span>
      <div className="skeleton story-skeleton__featured" aria-hidden="true" />
      {[0, 1, 2].map((i) => (
        <div key={i} className="row-card" aria-hidden="true">
          <div className="skeleton row-card__thumb" />
          <div className="row-card__text story-skeleton__text">
            <div className="skeleton story-skeleton__line" style={{ width: '30%' }} />
            <div className="skeleton story-skeleton__line story-skeleton__line--title" style={{ width: '70%' }} />
            <div className="skeleton story-skeleton__line" style={{ width: '90%' }} />
          </div>
        </div>
      ))}
    </div>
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
  const plays = useApi(fetchPlays, 'my-plays').state
  const unfinished = plays.status === 'done' ? plays.data.find((p) => !p.finished) : undefined
  const dex =
    endings.status === 'done'
      ? endings.data.reduce(
          (sum, { collection }) => ({ found: sum.found + collection.found, total: sum.total + collection.total }),
          { found: 0, total: 0 },
        )
      : null

  const select = (code?: string) => setParams(code ? { genre: code } : {}, { replace: true })
  const genreList = genres.status === 'done' ? genres.data : []
  // 칩은 작품이 있는 장르만. 준비 중인 장르는 아래 COMING SOON에서만 보여 줌 (눌러도 빈 화면이라서)
  const comingSoon = genreList.filter((g) => g.storyCount === 0)
  const chipGenres = genreList.filter((g) => g.storyCount > 0 || g.code === selected)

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
              <span className={dex.found > 0 ? 't-label home-header__count is-some' : 't-label home-header__count'}>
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
        {chipGenres.map((g) => (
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
        {/* 장르를 고른 중이면 목록에 집중 (이어보기는 '전체'에서만) */}
        {unfinished && !selected && <ContinueCard play={unfinished} />}
        {!selected && <PushPrompt variant="banner" />}
        <section aria-labelledby="now-playing">
          <div className="section-head">
            <h2 id="now-playing" className="t-label">
              NOW PLAYING
            </h2>
            {stories.status === 'done' && <span className="t-label-sm muted">{stories.data.length}편 공개</span>}
          </div>

          {stories.status === 'loading' && <StoryListSkeleton />}
          {stories.status === 'error' && (
            <div className="home-message" role="alert">
              <p className="t-caption muted">작품을 불러오지 못했어요.</p>
              <button type="button" className="chip" onClick={reload}>
                다시 시도
              </button>
            </div>
          )}
          {stories.status === 'done' && stories.data.length === 0 && (
            <div className="home-message">
              <p className="t-caption muted">이 장르는 아직 준비 중이에요.</p>
              <button type="button" className="chip" onClick={() => select()}>
                전체 작품 보기
              </button>
            </div>
          )}
          {stories.status === 'done' && stories.data.length > 0 && (
            <ul className="story-list motion-reveal">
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
