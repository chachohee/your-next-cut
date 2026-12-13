import { useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { useApi } from '../hooks/useApi'
import { pad } from '../format'
import { useAdminContext, useCan } from './adminContext'
import { MediaUploadButton } from './MediaUploadButton'
import {
  createEpisode,
  createStory,
  errorMessage,
  featureStory,
  fetchAdminGenres,
  fetchAdminStory,
  hideStory,
  showStory,
  unfeatureStory,
  updateEpisode,
  updateStory,
} from './api'
import type { AdminEpisodeItem, AdminGenre, AdminStoryDetail, PublishStatus } from './types'
import { useAdminTitle } from './useAdminTitle'

export function StatusBadge({ status }: { status: PublishStatus }) {
  return <span className={`t-label-sm admin-status is-${status.toLowerCase()}`}>{status}</span>
}

type SaveState = { kind: 'idle' } | { kind: 'saving' } | { kind: 'saved' } | { kind: 'error'; message: string }

function SaveMessage({ state }: { state: SaveState }) {
  if (state.kind === 'saved') return <span className="t-caption muted" role="status">저장했어요</span>
  if (state.kind === 'error')
    return (
      <span className="t-caption admin-error" role="alert">
        {state.message}
      </span>
    )
  return null
}

/** 작품 정보 폼. 생성·수정 같은 폼 (PATCH도 화면 값을 통째로 보냄, api.md 4.0-2) */
function StoryForm({
  story,
  genres,
  onSaved,
}: {
  story: AdminStoryDetail | null
  genres: AdminGenre[]
  onSaved: (title: string) => void
}) {
  const navigate = useNavigate()
  const { reloadSidebar } = useAdminContext()
  const canEdit = useCan('STORY_EDIT')
  const coverInput = useRef<HTMLInputElement>(null)
  const [primary, setPrimary] = useState(story?.primaryGenreCode ?? '')
  const [tags, setTags] = useState<string[]>(story?.genreCodes ?? [])
  const [save, setSave] = useState<SaveState>({ kind: 'idle' })

  const toggleTag = (code: string) =>
    setTags((current) => (current.includes(code) ? current.filter((c) => c !== code) : [...current, code]))

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const coverKey = String(form.get('coverKey')).trim()
    const body = {
      title: String(form.get('title')).trim(),
      logline: String(form.get('logline')).trim(),
      primaryGenreCode: primary,
      genreCodes: tags,
      coverKey: coverKey === '' ? null : coverKey,
    }
    setSave({ kind: 'saving' })
    try {
      if (story) {
        await updateStory(story.id, body)
        setSave({ kind: 'saved' })
        onSaved(body.title)
      } else {
        const created = await createStory(body)
        navigate(`/admin/stories/${created.id}`, { replace: true })
      }
      reloadSidebar()
    } catch (error) {
      setSave({ kind: 'error', message: errorMessage(error) })
    }
  }

  return (
    <form className="admin-card admin-form" onSubmit={submit} onChange={() => save.kind === 'saved' && setSave({ kind: 'idle' })}>
      {/* 권한이 없으면 읽기만 (서버도 403으로 막음) */}
      <fieldset className="admin-plain-fieldset admin-stack" disabled={!canEdit}>
      <label className="admin-field">
        <span className="t-label-sm muted">제목</span>
        <input name="title" defaultValue={story?.title} required maxLength={100} />
      </label>
      <label className="admin-field">
        <span className="t-label-sm muted">한 줄 소개</span>
        <input name="logline" defaultValue={story?.logline} required maxLength={255} />
      </label>
      <label className="admin-field">
        <span className="t-label-sm muted">대표 장르 (화면 테마)</span>
        <select value={primary} onChange={(e) => setPrimary(e.target.value)} required>
          <option value="" disabled>
            고르세요
          </option>
          {genres.map((g) => (
            <option key={g.code} value={g.code}>
              {g.name}
            </option>
          ))}
        </select>
      </label>
      <fieldset className="admin-field">
        <legend className="t-label-sm muted">장르 태그 (대표 장르는 자동으로 포함)</legend>
        <div className="admin-tags">
          {genres.map((g) => (
            <label key={g.code} className="admin-tag">
              <input
                type="checkbox"
                checked={g.code === primary || tags.includes(g.code)}
                disabled={g.code === primary}
                onChange={() => toggleTag(g.code)}
              />
              {g.name}
            </label>
          ))}
        </div>
      </fieldset>
      <label className="admin-field">
        <span className="t-label-sm muted">커버 이미지 키 (선택)</span>
        <input
          ref={coverInput}
          name="coverKey"
          defaultValue={story?.coverKey ?? ''}
          placeholder="covers/이름.webp"
          pattern="covers/.+\.(webp|png|jpg)"
          className="admin-mono"
        />
      </label>
      <MediaUploadButton
        purpose="COVER"
        disabled={!canEdit}
        onUploaded={(key) => {
          if (coverInput.current) coverInput.current.value = key
          setSave({ kind: 'idle' })
        }}
      />
      {canEdit && (
        <div className="admin-form__actions">
          <button type="submit" className="admin-button admin-button--primary" disabled={save.kind === 'saving'}>
            {save.kind === 'saving' ? '저장 중…' : story ? '저장' : '작품 만들기'}
          </button>
          <SaveMessage state={save} />
        </div>
      )}
      </fieldset>
    </form>
  )
}

function EpisodeRow({ episode, canEdit }: { episode: AdminEpisodeItem; canEdit: boolean }) {
  const [title, setTitle] = useState(episode.title)
  const [saved, setSaved] = useState(episode.title)
  const [save, setSave] = useState<SaveState>({ kind: 'idle' })

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setSave({ kind: 'saving' })
    try {
      await updateEpisode(episode.id, title.trim())
      setSaved(title.trim())
      setSave({ kind: 'saved' })
    } catch (error) {
      setSave({ kind: 'error', message: errorMessage(error) })
    }
  }

  return (
    <li className="admin-episode">
      <span className="t-label">EP.{pad(episode.episodeNo)}</span>
      <form onSubmit={submit} className="admin-episode__title">
        <input
          value={title}
          onChange={(e) => {
            setTitle(e.target.value)
            setSave({ kind: 'idle' })
          }}
          aria-label={`${episode.episodeNo}화 제목`}
          readOnly={!canEdit}
          required
          maxLength={100}
        />
        {canEdit && title.trim() !== saved && (
          <button type="submit" className="admin-button" disabled={save.kind === 'saving'}>
            저장
          </button>
        )}
        <SaveMessage state={save} />
      </form>
      <StatusBadge status={episode.status} />
      <Link to={`/admin/episodes/${episode.id}`} className="admin-link">
        {canEdit ? '그래프 편집 →' : '그래프 보기 →'}
      </Link>
    </li>
  )
}

/** 회차 추가는 응답으로 받은 회차를 목록에 붙임 (페이지를 다시 불러오면 작품 폼에 입력 중이던 값이 사라짐) */
function Episodes({ story }: { story: AdminStoryDetail }) {
  const canEdit = useCan('STORY_EDIT')
  const [episodes, setEpisodes] = useState(story.episodes)
  const [save, setSave] = useState<SaveState>({ kind: 'idle' })

  const add = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const formElement = event.currentTarget
    const title = String(new FormData(formElement).get('title')).trim()
    setSave({ kind: 'saving' })
    try {
      const created = await createEpisode(story.id, title)
      setEpisodes((current) => [...current, created])
      formElement.reset()
      setSave({ kind: 'idle' })
    } catch (error) {
      setSave({ kind: 'error', message: errorMessage(error) })
    }
  }

  return (
    <section className="admin-card" aria-labelledby="episodes-title">
      <h2 id="episodes-title" className="admin-card__title">
        회차 <span className="t-label-sm muted">{episodes.length}</span>
      </h2>
      {episodes.length === 0 ? (
        <p className="t-caption muted">아직 회차가 없어요. 회차를 만들고 그래프를 편집해 공개해요.</p>
      ) : (
        <ul className="admin-episodes">
          {episodes.map((episode) => (
            <EpisodeRow key={episode.id} episode={episode} canEdit={canEdit} />
          ))}
        </ul>
      )}
      {canEdit && (
        <form className="admin-inline-form" onSubmit={add}>
          <input name="title" placeholder={`${episodes.length + 1}화 제목`} aria-label="새 회차 제목" required maxLength={100} />
          <button type="submit" className="admin-button" disabled={save.kind === 'saving'}>
            + 회차 추가
          </button>
          <SaveMessage state={save} />
        </form>
      )}
    </section>
  )
}

const loadPage = (storyId: string | undefined) =>
  Promise.all([fetchAdminGenres(), storyId ? fetchAdminStory(storyId) : Promise.resolve(null)])

/**
 * 공개한 작품을 사용자 화면에서 내리거나(HIDDEN) 다시 올림. 회차·플레이 기록·엔딩 도감은 그대로라 다시 공개하면 이어짐.
 * 공개 여부라 회차 공개와 같은 권한 (EPISODE_PUBLISH)
 */
function VisibilityControl({ story, onChanged }: { story: AdminStoryDetail; onChanged: () => void }) {
  const { reloadSidebar } = useAdminContext()
  const canPublish = useCan('EPISODE_PUBLISH')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const hidden = story.status === 'HIDDEN'

  async function toggle() {
    const message = hidden
      ? `'${story.title}'을(를) 다시 공개할까요? 홈과 목록에 바로 보여요.`
      : `'${story.title}'을(를) 비공개로 바꿀까요? 홈·목록·링크에서 바로 사라져요. 플레이 기록과 엔딩 도감은 남아요.`
    if (!window.confirm(message)) return
    setBusy(true)
    setError(null)
    try {
      await (hidden ? showStory(story.id) : hideStory(story.id))
      reloadSidebar()
      onChanged()
    } catch (e) {
      setError(errorMessage(e))
      setBusy(false)
    }
  }

  async function toggleFeatured() {
    const message = story.featured
      ? `'${story.title}'을(를) 홈 대표에서 뺄까요? 홈 맨 위에는 가장 최근 작품이 나와요.`
      : `'${story.title}'을(를) 홈 맨 위 큰 카드로 정할까요? 지금 대표인 작품이 있으면 그 지정은 풀려요.`
    if (!window.confirm(message)) return
    setBusy(true)
    setError(null)
    try {
      await (story.featured ? unfeatureStory(story.id) : featureStory(story.id))
      onChanged()
    } catch (e) {
      setError(errorMessage(e))
      setBusy(false)
    }
  }

  return (
    <div className="admin-visibility">
      <p className="t-caption muted">
        {hidden ? '비공개 중이에요. 사용자 화면에 보이지 않아요.' : '공개 중이에요.'}
        {story.featured && ' 홈 대표(맨 위 큰 카드)예요.'}
      </p>
      {canPublish && (
        <button type="button" className="admin-button" onClick={toggle} disabled={busy}>
          {hidden ? '다시 공개' : '비공개로 전환'}
        </button>
      )}
      {canPublish && !hidden && (
        <button type="button" className="admin-button" onClick={toggleFeatured} disabled={busy}>
          {story.featured ? '홈 대표 풀기' : '홈 대표로 지정'}
        </button>
      )}
      {error && (
        <p className="t-caption admin-error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}

/** /admin/stories/new, /admin/stories/:storyId. 다른 작품으로 옮기면 화면을 새로 그림 (입력 중이던 값이 남지 않게) */
export function StoryEditRoute() {
  const { storyId } = useParams()
  return <StoryEditPage key={storyId ?? 'new'} storyId={storyId} />
}

function StoryEditPage({ storyId }: { storyId: string | undefined }) {
  const canEdit = useCan('STORY_EDIT')
  const { state, reload } = useApi(() => loadPage(storyId), storyId ?? 'new')
  const [savedTitle, setSavedTitle] = useState<string | null>(null)
  const loadedStory = state.status === 'done' ? state.data[1] : undefined
  useAdminTitle(state.status !== 'done' ? undefined : loadedStory ? (savedTitle ?? loadedStory.title) : '새 작품')

  if (state.status === 'loading') return <p className="t-caption muted">불러오는 중…</p>
  if (state.status === 'error') {
    return (
      <div role="alert" className="admin-stack">
        <p className="t-caption muted">{errorMessage(state.error, '작품을 불러오지 못했어요.')}</p>
        <button type="button" className="chip" onClick={reload}>
          다시 시도
        </button>
      </div>
    )
  }

  const [genres, story] = state.data
  if (!story && !canEdit) {
    return <p className="t-caption muted">작품 편집 권한이 있어야 새 작품을 만들 수 있어요.</p>
  }
  return (
    <div className="admin-stack">
      <header className="admin-page-header">
        <p className="t-label-sm muted">{story ? `STORY #${story.id}` : 'NEW STORY'}</p>
        <h1 className="t-display-md">
          {story ? (savedTitle ?? story.title) : '새 작품'} {story && <StatusBadge status={story.status} />}
        </h1>
        {story && story.status === 'DRAFT' && <p className="t-caption muted">첫 회차를 공개하면 작품도 공개돼요.</p>}
        {story && story.status !== 'DRAFT' && <VisibilityControl story={story} onChanged={reload} />}
        {!canEdit && (
          <p className="t-caption admin-error" role="status">
            작품 편집 권한이 없어 읽기만 할 수 있어요. 권한은 루트 관리자가 줘요.
          </p>
        )}
      </header>
      <StoryForm story={story} genres={genres} onSaved={setSavedTitle} />
      {story && <Episodes story={story} />}
    </div>
  )
}
