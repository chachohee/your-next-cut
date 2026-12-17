import { Link, useSearchParams } from 'react-router'
import { fetchAllMyEndings, type StoryEndings } from '../api/endings'
import type { EndingEntry } from '../api/types'
import { AccountBox } from '../components/AccountBox'
import { SceneFrame } from '../components/SceneFrame'
import { SiteFooter } from '../components/SiteFooter'
import { pad } from '../format'
import { useApi } from '../hooks/useApi'
import { usePageTitle } from '../hooks/usePageTitle'
import { themeOf } from '../theme'
import './EndingCollectionPage.css'

const VERDICT_MARK = { CORRECT: '✓', PARTIAL: '△', WRONG: '✗' } as const
const VERDICT_LABEL = { CORRECT: '정답', PARTIAL: '부분 정답', WRONG: '오답' } as const

/** 엔딩 번호: 회차 안에서의 순서. 서버가 엔딩 화면(endingNo)과 같은 순서(장면 코드)로 내려줌 */
function numbered(endings: EndingEntry[]) {
  const counts = new Map<number, number>()
  const multiEpisode = new Set(endings.map((e) => e.episodeNo)).size > 1
  return endings.map((ending) => {
    const no = (counts.get(ending.episodeNo) ?? 0) + 1
    counts.set(ending.episodeNo, no)
    const label = `${multiEpisode ? `EP.${pad(ending.episodeNo)} · ` : ''}ENDING ${pad(no)}`
    return { ending, label }
  })
}

function EndingCard({ ending, label }: { ending: EndingEntry; label: string }) {
  if (!ending.found) {
    return (
      <li className="ending-card is-locked">
        <span className="t-label-sm">{ending.hidden ? 'HIDDEN' : label}</span>
        <span className="t-display-md" aria-label="아직 못 본 엔딩">
          ???
        </span>
        {ending.hint && <span className="t-caption">힌트 · {ending.hint}</span>}
      </li>
    )
  }
  return (
    <li className="ending-card is-found">
      <div className="ending-card__thumb">
        <SceneFrame imageUrl={ending.thumbnailUrl} placeholder={`SCENE ${ending.code}`} reveal />
      </div>
      <div className="ending-card__text">
        <span className="t-label-sm muted">
          {label}
          {ending.hidden && ' · HIDDEN'}
          {ending.result && (
            <span className="ending-card__verdict" title={VERDICT_LABEL[ending.result]}>
              <span aria-hidden="true"> {VERDICT_MARK[ending.result]}</span>
              <span className="visually-hidden"> {VERDICT_LABEL[ending.result]}</span>
            </span>
          )}
        </span>
        <span className="t-body-strong">{ending.title}</span>
      </div>
    </li>
  )
}

function Distribution({ entries, totalPlays }: { entries: ReturnType<typeof numbered>; totalPlays: number }) {
  return (
    <section className="distribution" aria-labelledby="distribution-title">
      <div className="distribution__head">
        <h2 id="distribution-title" className="t-label">
          모두의 엔딩
        </h2>
        <span className="t-label-sm muted">플레이 {totalPlays.toLocaleString()}회</span>
      </div>
      {totalPlays === 0 ? (
        <p className="t-caption muted">아직 끝까지 플레이한 기록이 없어요.</p>
      ) : (
        <ul>
          {entries.map(({ ending, label }) => (
            <li key={`${ending.episodeNo}-${ending.code}`} className={ending.found ? 'is-found' : undefined}>
              {/* 못 본 엔딩은 이름을 가림 (서버도 제목을 보내지 않음) */}
              <span className="t-caption distribution__name">{ending.found ? ending.title : '???'}</span>
              <span className="distribution__track" aria-hidden="true">
                <span style={{ width: `${ending.reachedPercent}%` }} />
              </span>
              <span className="t-label-sm distribution__percent">
                <span className="visually-hidden">{ending.found ? '' : `${label} `}</span>
                {ending.reachedPercent}%
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

function CollectionView({ all, selectedId }: { all: StoryEndings[]; selectedId: number | null }) {
  const current = all.find((s) => s.story.id === selectedId) ?? all[0]
  const entries = current ? numbered(current.collection.endings) : []

  return (
    <div className="screen" data-theme={current ? themeOf(current.story.primaryGenre) : 'base'}>
      <header className="collection-header">
        <Link to="/" className="t-label-sm muted">
          <span aria-hidden="true">← </span>홈
        </Link>
        <p className="t-label-sm collection-header__eyebrow">YOUR CUTS</p>
        <h1 className="t-display-lg">엔딩 도감</h1>
      </header>

      {all.length === 0 ? (
        <p className="t-caption muted page-message">아직 공개된 작품이 없어요.</p>
      ) : (
        <>
          <nav className="story-tabs" aria-label="작품">
            {all.map(({ story, collection }) => (
              <Link
                key={story.id}
                to={`/endings?story=${story.id}`}
                replace
                className="story-tab"
                aria-current={story.id === current?.story.id ? 'page' : undefined}
              >
                {story.title}
                <sup className="t-label-sm">
                  {collection.found}/{collection.total}
                </sup>
              </Link>
            ))}
          </nav>

          {current && (
            <main className="collection-content">
              <ul className="ending-grid" aria-label={`${current.story.title} 엔딩`}>
                {entries.map(({ ending, label }) => (
                  <EndingCard key={`${ending.episodeNo}-${ending.code}`} ending={ending} label={label} />
                ))}
              </ul>
              <Distribution entries={entries} totalPlays={current.collection.totalPlays} />
              <Link to={`/stories/${current.story.id}`} className="btn btn--ghost">
                {current.story.title} 보러 가기
              </Link>
            </main>
          )}
        </>
      )}
      <AccountBox />
      <SiteFooter />
    </div>
  )
}

export function EndingCollectionPage() {
  const [params] = useSearchParams()
  const selected = Number(params.get('story')) || null
  const { state, reload } = useApi(fetchAllMyEndings, 'all')
  usePageTitle(state.status === 'done' ? '엔딩 도감' : undefined)

  if (state.status === 'loading') {
    return (
      <div className="screen">
        <p className="t-caption muted page-message">불러오는 중…</p>
      </div>
    )
  }
  if (state.status === 'error') {
    return (
      <div className="screen">
        <main className="page-message" role="alert">
          <p className="t-caption muted">엔딩 도감을 불러오지 못했어요.</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </main>
      </div>
    )
  }
  return <CollectionView all={state.data} selectedId={selected} />
}
