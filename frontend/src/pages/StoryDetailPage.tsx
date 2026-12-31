import { useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { fetchGenres, fetchStory } from '../api/catalog'
import { ApiError } from '../api/client'
import { fetchCurrentSession, startSession } from '../api/play'
import type { EpisodeSummary, StoryDetail } from '../api/types'
import { SceneFrame } from '../components/SceneFrame'
import { SiteFooter } from '../components/SiteFooter'
import { UnlockEpisodeDialog } from '../components/UnlockEpisodeDialog'
import { BookmarkButton } from '../components/BookmarkButton'
import { useApi } from '../hooks/useApi'
import { usePageTitle } from '../hooks/usePageTitle'
import { genreLabel, pad } from '../format'
import { themeOf } from '../theme'
import { NotFoundPage } from './NotFoundPage'
import './StoryDetailPage.css'

/** 컷 번호 = 지금까지 한 선택 수 + 1 (플레이 화면 상단 바와 같은 기준) */
const cutNo = (choicesMade: number) => pad(choicesMade + 1)

function ShareButton({ title }: { title: string }) {
  const [message, setMessage] = useState('')

  const share = async () => {
    const url = window.location.href
    try {
      if (navigator.share) {
        await navigator.share({ title, url })
        return
      }
      await navigator.clipboard.writeText(url)
      setMessage('링크를 복사했어요')
    } catch (error) {
      // 공유 창을 닫은 경우(AbortError)는 그냥 둠
      if (!(error instanceof DOMException && error.name === 'AbortError')) setMessage('공유하지 못했어요')
    }
  }

  return (
    <>
      <button type="button" className="detail-nav__link" onClick={share}>
        공유
      </button>
      <span className="visually-hidden" role="status">
        {message}
      </span>
      {message && (
        <span className="detail-toast t-caption" aria-hidden="true">
          {message}
        </span>
      )}
    </>
  )
}

function EndingSlots({ episode }: { episode: EpisodeSummary }) {
  const found = episode.myEndingCount ?? 0
  return (
    <section className="detail-endings" aria-labelledby="endings-title">
      <div className="detail-endings__head">
        <h2 id="endings-title" className="t-label">
          ENDINGS
        </h2>
        <span className="t-label-sm muted">
          {found} / {episode.endingCount} 발견
        </span>
      </div>
      {/* 어떤 엔딩을 봤는지는 엔딩 도감에서. 여기서는 개수만 (못 본 엔딩은 이름도 숨김) */}
      <ul className="detail-endings__slots" aria-hidden="true">
        {Array.from({ length: episode.endingCount }, (_, i) => (
          <li key={i} className={i < found ? 'is-found' : undefined}>
            {i < found ? '✓' : '?'}
          </li>
        ))}
      </ul>
    </section>
  )
}

/**
 * 릴스(첫 선택지 직전에서 끊김)를 보고 프로필 링크로 온 사람: `?from=reel`
 * 영상에서 본 대사를 다시 넘기지 않게 첫 선택지부터 시작하는 버튼을 먼저 보여 줌. 세션은 버튼을 눌러야 만듦 (들어오기만 한 사람은 플레이 기록 없음)
 */
function EpisodeActions({ episode, fromReel }: { episode: EpisodeSummary; fromReel: boolean }) {
  const current = useApi(() => fetchCurrentSession(episode.id), `current-${episode.id}`)
  const { start, starting, startError } = useStartEpisode(episode.id)

  const session = current.state.status === 'done' ? current.state.data : null

  // 보던 기록이 있으면 이어보기가 주 버튼, 새로 시작은 보조 하나만 (잘못 눌러 처음부터 시작하지 않게)
  if (session) {
    return (
      <div className="detail-cta">
        <Link to={`/sessions/${session.sessionId}`} className="btn btn--primary">
          이어보기 · CUT {cutNo(session.choicesMade)}부터
        </Link>
        <button type="button" className="btn btn--ghost" onClick={() => start(fromReel)} disabled={starting}>
          {starting ? '시작하는 중…' : fromReel ? '새로 · 첫 선택부터' : '처음부터 다시 보기'}
        </button>
        {startError && (
          <p className="t-caption detail-error" role="alert">
            {startError}
          </p>
        )}
      </div>
    )
  }

  return (
    <div className="detail-cta">
      {fromReel && (
        <button type="button" className="btn btn--primary" onClick={() => start(true)} disabled={starting}>
          {starting ? '시작하는 중…' : '릴스에서 이어서 · 첫 선택부터'}
        </button>
      )}
      <button
        type="button"
        className={fromReel ? 'btn btn--ghost' : 'btn btn--primary'}
        onClick={() => start(false)}
        disabled={starting}
      >
        {starting && !fromReel ? '시작하는 중…' : fromReel ? '처음부터 보기' : `${episode.episodeNo}화 시작하기`}
      </button>
      {startError && (
        <p className="t-caption detail-error" role="alert">
          {startError}
        </p>
      )}
    </div>
  )
}

/** 회차 시작: 세션을 만들고 첫 장면을 같이 넘겨서 플레이 화면이 다시 조회하지 않게 */
function useStartEpisode(episodeId: number) {
  const navigate = useNavigate()
  const [starting, setStarting] = useState(false)
  const [startError, setStartError] = useState('')

  const start = async (startAtChoice: boolean) => {
    setStarting(true)
    setStartError('')
    try {
      const play = await startSession(episodeId)
      navigate(`/sessions/${play.sessionId}`, { state: { ...play, startAtChoice } })
    } catch (error) {
      // 아직 열지 않은 유료 회차(목록이 오래된 경우 대비), 2화부터는 앞 화를 끝내야 시작 (P-22)
      const code = error instanceof ApiError ? error.code : ''
      setStartError(
        code === 'EPISODE_NOT_PURCHASED'
          ? '포인트로 열어야 볼 수 있어요. 화면을 새로고침해 주세요.'
          : code === 'PREVIOUS_EPISODE_NOT_FINISHED'
            ? '앞 화를 끝내야 이어서 볼 수 있어요.'
            : '시작하지 못했어요. 잠시 뒤 다시 눌러 주세요.',
      )
      setStarting(false)
    }
  }

  return { start, starting, startError }
}

/** 회차가 둘 이상일 때 회차 목록. 1~2화는 무료, 3화부터 포인트로 열기 (api.md 3.22) */
function EpisodeList({ storyId, episodes }: { storyId: number; episodes: EpisodeSummary[] }) {
  const price = episodes.find((episode) => !episode.free)?.pointPrice
  return (
    <section className="detail-episodes" aria-labelledby="episodes-title">
      <div className="detail-endings__head">
        <h2 id="episodes-title" className="t-label">
          EPISODES
        </h2>
        {price && <span className="t-label-sm muted">1~2화 무료 · 3화부터 {price}P</span>}
      </div>
      <ol className="detail-episodes__list">
        {episodes.map((episode) => (
          <EpisodeRow key={episode.id} storyId={storyId} episode={episode} />
        ))}
      </ol>
      <p className="t-caption muted detail-episodes__note">
        회차는 앞 화의 결말에서 이어져요.{price && ' 포인트는 출석하면 받을 수 있어요.'}
      </p>
    </section>
  )
}

function EpisodeRow({ storyId, episode }: { storyId: number; episode: EpisodeSummary }) {
  const [unlocking, setUnlocking] = useState(false)
  // 열었는데 시작만 실패해도 다시 열라고 하지 않게
  const [unlocked, setUnlocked] = useState(episode.purchased)
  const locked = !episode.free && !unlocked
  const { start, starting, startError } = useStartEpisode(episode.id)
  return (
    <li className="detail-episode">
      <span className="detail-episode__no t-label">EP.{pad(episode.episodeNo)}</span>
      <span className="detail-episode__title">
        {episode.title}
        <span className={episode.free ? 'detail-episode__tag' : 'detail-episode__tag is-paid'}>
          {episode.free ? '무료' : unlocked ? '열림' : `${episode.pointPrice}P`}
        </span>
      </span>
      {!locked ? (
        <button type="button" className="chip" onClick={() => start(false)} disabled={starting}>
          {starting ? '시작하는 중…' : '시작'}
          <span className="visually-hidden"> · {episode.episodeNo}화</span>
        </button>
      ) : (
        <button type="button" className="chip" onClick={() => setUnlocking(true)}>
          열기
          <span className="visually-hidden"> · {episode.episodeNo}화</span>
        </button>
      )}
      {unlocking && (
        <UnlockEpisodeDialog
          storyId={storyId}
          episode={episode}
          price={episode.pointPrice ?? 0}
          onClose={() => setUnlocking(false)}
          onUnlocked={() => {
            setUnlocked(true)
            setUnlocking(false)
            void start(false)
          }}
        />
      )}
      {startError && (
        <p className="t-caption detail-error detail-episode__error" role="alert">
          {startError}
        </p>
      )}
    </li>
  )
}

function StoryDetailView({ story }: { story: StoryDetail }) {
  usePageTitle(story.title)
  const [params] = useSearchParams()
  const fromReel = params.get('from') === 'reel'
  const genres = useApi(fetchGenres, 'genres')
  const names = new Map(genres.state.status === 'done' ? genres.state.data.map((g) => [g.code, g.name]) : [])
  const otherGenres = names.size > 0 ? story.genres.filter((code) => code !== story.primaryGenre) : []
  // 위쪽(선택·엔딩·시작 버튼)은 첫 회차 기준. 회차가 둘 이상이면 아래에 회차 목록 (EpisodeList)
  const episode = story.episodes[0]

  return (
    <div className="screen story-detail" data-theme={themeOf(story.primaryGenre)}>
      <div className="detail-hero">
        <SceneFrame imageUrl={story.coverUrl} placeholder="SCENE" corners="top" reveal />
        <span className="detail-hero__fade" aria-hidden="true" />
        <nav className="detail-nav" aria-label="작품">
          <Link to="/" className="detail-nav__link">
            <span aria-hidden="true">← </span>홈
          </Link>
          <span className="detail-nav__group">
            <BookmarkButton storyId={story.id} className="detail-nav__link" />
            <ShareButton title={story.title} />
          </span>
        </nav>
      </div>

      <main className="detail-content">
        <div className="detail-heading">
          <p className="t-label detail-heading__meta">
            {genreLabel(story.primaryGenre)}
            {episode && <> · EP.{pad(episode.episodeNo)}</>}
          </p>
          <h1 className="t-display-xl motion-rise">{story.title}</h1>
          <p className="t-body">{story.logline}</p>
        </div>

        {/* 대표 장르는 위 줄에 있으니 나머지 장르만. 누르는 기능이 없어 칩이 아니라 글자로 */}
        {otherGenres.length > 0 && (
          <ul className="detail-tags t-caption muted" aria-label="함께 속한 장르">
            {otherGenres.map((code) => (
              <li key={code}>#{names.get(code) ?? code}</li>
            ))}
          </ul>
        )}

        {episode ? (
          <>
            <p className="t-caption muted detail-facts">
              선택 {episode.choiceCount}번 · 엔딩 {episode.endingCount}개
              {story.episodes.length > 1 && <> · 전 {story.episodes.length}화</>}
            </p>
            <EndingSlots episode={episode} />
            <EpisodeActions episode={episode} fromReel={fromReel} />
            {story.episodes.length > 1 && <EpisodeList storyId={story.id} episodes={story.episodes} />}
          </>
        ) : (
          <p className="t-caption muted">공개된 회차가 아직 없어요.</p>
        )}
      </main>

      <SiteFooter />
    </div>
  )
}

export function StoryDetailPage() {
  const { storyId = '' } = useParams()
  const { state, reload } = useApi(() => fetchStory(storyId), storyId)

  if (state.status === 'error') {
    if (state.error instanceof ApiError && state.error.status === 404) {
      return <NotFoundPage message="찾는 작품이 없거나 아직 공개되지 않았어요." />
    }
    return (
      <div className="screen">
        <main className="page-message" role="alert">
          <p className="t-caption muted">작품을 불러오지 못했어요.</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </main>
      </div>
    )
  }

  if (state.status === 'loading') {
    return (
      <div className="screen">
        <p className="t-caption muted page-message">불러오는 중…</p>
      </div>
    )
  }

  return <StoryDetailView story={state.data} />
}
