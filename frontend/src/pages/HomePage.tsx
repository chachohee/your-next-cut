import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { fetchGenres, fetchStories } from '../api/catalog'
import type { Genre, StorySummary } from '../api/types'
import { SceneFrame } from '../components/SceneFrame'
import { SiteFooter } from '../components/SiteFooter'
import { themeOf } from '../theme'
import './HomePage.css'

type Load<T> = { status: 'loading' } | { status: 'error' } | { status: 'done'; data: T }

const genreLabel = (code: string) => code.replaceAll('_', ' ')
const pad = (n: number) => String(n).padStart(2, '0')

function StoryMeta({ story }: { story: StorySummary }) {
  return (
    <p className="t-label-sm story-meta">
      EP.{pad(story.episodeCount)}
      <span aria-hidden="true"> · </span>선택 {story.choiceCount}
      <span aria-hidden="true"> · </span>엔딩 {story.endingCount}
    </p>
  )
}

function FeaturedCard({ story }: { story: StorySummary }) {
  return (
    <Link to={`/stories/${story.id}`} className="featured-card" data-theme={themeOf(story.primaryGenre)}>
      <SceneFrame imageUrl={story.thumbnailUrl} placeholder="SCENE" corners="top-right" />
      <span className="featured-card__fade" aria-hidden="true" />
      <span className="featured-card__tag t-label-sm">{genreLabel(story.primaryGenre)}</span>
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
        <span className="t-label-sm row-card__genre" data-theme={theme}>
          {genreLabel(story.primaryGenre)}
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

  const [genres, setGenres] = useState<Load<Genre[]>>({ status: 'loading' })
  const [retry, setRetry] = useState(0)

  // 결과에 어떤 요청(장르·재시도)의 결과인지 표시 → 요청이 바뀌면 렌더 중에 '불러오는 중'으로 판단
  const storiesKey = `${selected ?? ''}|${retry}`
  const [storiesResult, setStoriesResult] = useState<{ key: string; load: Load<StorySummary[]> } | null>(null)
  const stories: Load<StorySummary[]> =
    storiesResult?.key === storiesKey ? storiesResult.load : { status: 'loading' }

  useEffect(() => {
    let ignore = false
    fetchGenres()
      .then((data) => !ignore && setGenres({ status: 'done', data }))
      .catch(() => !ignore && setGenres({ status: 'error' }))
    return () => {
      ignore = true
    }
  }, [retry])

  useEffect(() => {
    let ignore = false
    fetchStories(selected)
      .then((data) => !ignore && setStoriesResult({ key: storiesKey, load: { status: 'done', data } }))
      .catch(() => !ignore && setStoriesResult({ key: storiesKey, load: { status: 'error' } }))
    return () => {
      ignore = true
    }
  }, [selected, storiesKey])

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
        <Link to="/endings" className="t-caption home-header__dex">
          엔딩 도감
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
              <button type="button" className="chip" onClick={() => setRetry((n) => n + 1)}>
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

      <SiteFooter />
    </div>
  )
}
