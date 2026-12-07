import { useState, type FormEvent } from 'react'
import { useApi } from '../hooks/useApi'
import { useAdminContext, useCan } from './adminContext'
import { createGenre, deleteGenre, errorMessage, fetchAdminGenres, updateGenre } from './api'
import type { AdminGenre } from './types'
import { useAdminTitle } from './useAdminTitle'

type RowState = { kind: 'idle' } | { kind: 'saving' } | { kind: 'saved' } | { kind: 'error'; message: string }

function GenreRow({ genre, onDeleted }: { genre: AdminGenre; onDeleted: () => void }) {
  const [name, setName] = useState(genre.name)
  const [sortOrder, setSortOrder] = useState(String(genre.sortOrder))
  const [saved, setSaved] = useState({ name: genre.name, sortOrder: String(genre.sortOrder) })
  const [state, setState] = useState<RowState>({ kind: 'idle' })
  const dirty = name.trim() !== saved.name || sortOrder !== saved.sortOrder

  const save = async (event: FormEvent) => {
    event.preventDefault()
    setState({ kind: 'saving' })
    try {
      await updateGenre(genre.id, { name: name.trim(), sortOrder: Number(sortOrder) })
      setSaved({ name: name.trim(), sortOrder })
      setState({ kind: 'saved' })
    } catch (error) {
      setState({ kind: 'error', message: errorMessage(error) })
    }
  }

  const remove = async () => {
    if (!window.confirm(`'${genre.name}' 장르를 삭제할까요?`)) return
    setState({ kind: 'saving' })
    try {
      await deleteGenre(genre.id)
      onDeleted()
    } catch (error) {
      setState({ kind: 'error', message: errorMessage(error, '삭제하지 못했어요.') })
    }
  }

  const formId = `genre-${genre.id}`
  return (
    <tr>
      <td className="admin-mono">{genre.code}</td>
      <td>
        <form id={formId} onSubmit={save} />
        <input
          form={formId}
          value={name}
          onChange={(e) => {
            setName(e.target.value)
            setState({ kind: 'idle' })
          }}
          aria-label={`${genre.code} 이름`}
          required
          maxLength={30}
        />
      </td>
      <td>
        <input
          form={formId}
          type="number"
          min={0}
          value={sortOrder}
          onChange={(e) => {
            setSortOrder(e.target.value)
            setState({ kind: 'idle' })
          }}
          aria-label={`${genre.code} 순서`}
          required
          className="admin-number"
        />
      </td>
      <td className="admin-mono">{genre.storyCount}</td>
      <td>
        <div className="admin-row-actions">
        {dirty && (
          <button type="submit" form={formId} className="admin-button" disabled={state.kind === 'saving'}>
            저장
          </button>
        )}
        {/* 작품이 쓰는 장르는 서버도 409 GENRE_IN_USE로 막음 */}
        <button
          type="button"
          className="admin-button"
          onClick={remove}
          disabled={genre.storyCount > 0 || state.kind === 'saving'}
          title={genre.storyCount > 0 ? '이 장르를 쓰는 작품이 있어 삭제할 수 없어요' : undefined}
        >
          삭제
        </button>
        {state.kind === 'saved' && (
          <span className="t-caption muted" role="status">
            저장했어요
          </span>
        )}
        {state.kind === 'error' && (
          <span className="t-caption admin-error" role="alert">
            {state.message}
          </span>
        )}
        </div>
      </td>
    </tr>
  )
}

function AddGenreForm({ nextOrder, onAdded }: { nextOrder: number; onAdded: () => void }) {
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setSaving(true)
    setError(null)
    try {
      await createGenre({
        code: String(form.get('code')).trim(),
        name: String(form.get('name')).trim(),
        sortOrder: Number(form.get('sortOrder')),
      })
      onAdded()
    } catch (e) {
      setError(errorMessage(e))
      setSaving(false)
    }
  }

  return (
    <form className="admin-card admin-form" onSubmit={submit}>
      <h2 className="admin-card__title">장르 추가</h2>
      <div className="admin-inline-form">
        <label className="admin-field">
          <span className="t-label-sm muted">코드 (만든 뒤 바꿀 수 없음)</span>
          <input name="code" required pattern="[A-Z][A-Z_]{1,29}" placeholder="SPORTS" className="admin-mono" />
        </label>
        <label className="admin-field">
          <span className="t-label-sm muted">이름</span>
          <input name="name" required maxLength={30} placeholder="스포츠" />
        </label>
        <label className="admin-field">
          <span className="t-label-sm muted">순서</span>
          <input name="sortOrder" type="number" min={0} required defaultValue={nextOrder} className="admin-number" />
        </label>
        <button type="submit" className="admin-button admin-button--primary" disabled={saving}>
          추가
        </button>
      </div>
      <p className="t-caption muted">코드는 영문 대문자와 _로 2~30자. 사용자 화면의 장르 필터 주소와 테마가 코드 기준이라 바꿀 수 없어요.</p>
      {error && (
        <p className="t-caption admin-error" role="alert">
          {error}
        </p>
      )}
    </form>
  )
}

/** /admin/genres (api.md 4.0-1) */
export function GenresPage() {
  useAdminTitle('장르 관리')
  const { reloadSidebar } = useAdminContext()
  const canManage = useCan('GENRE_MANAGE')
  const [version, setVersion] = useState(0)
  const { state, reload } = useApi(fetchAdminGenres, `genres#${version}`)
  const changed = () => {
    setVersion((v) => v + 1)
    reloadSidebar()
  }

  return (
    <div className="admin-stack">
      <header className="admin-page-header">
        <p className="t-label-sm muted">MANAGE</p>
        <h1 className="t-display-md">장르 관리</h1>
        <p className="t-caption muted">작품 수는 공개 전(DRAFT) 작품까지 세요. 작품이 하나도 없어야 삭제할 수 있어요.</p>
        {!canManage && (
          <p className="t-caption admin-error" role="status">
            장르 관리 권한이 없어 읽기만 할 수 있어요. 권한은 루트 관리자가 줘요.
          </p>
        )}
      </header>
      {state.status === 'loading' && <p className="t-caption muted">불러오는 중…</p>}
      {state.status === 'error' && (
        <div role="alert" className="admin-stack">
          <p className="t-caption muted">장르를 불러오지 못했어요.</p>
          <button type="button" className="chip" onClick={reload}>
            다시 시도
          </button>
        </div>
      )}
      {state.status === 'done' && (
        <>
          <div className="admin-card">
            {/* 권한이 없으면 입력·버튼을 모두 끔 (서버도 403으로 막음) */}
            <fieldset className="admin-plain-fieldset" disabled={!canManage}>
            <table className="admin-table">
              <thead>
                <tr>
                  <th scope="col">코드</th>
                  <th scope="col">이름</th>
                  <th scope="col">순서</th>
                  <th scope="col">작품</th>
                  <th scope="col">
                    <span className="visually-hidden">관리</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {state.data.map((genre) => (
                  <GenreRow key={genre.id} genre={genre} onDeleted={changed} />
                ))}
              </tbody>
            </table>
            </fieldset>
          </div>
          {canManage && (
          <AddGenreForm
            key={state.data.length}
            nextOrder={Math.max(0, ...state.data.map((g) => g.sortOrder)) + 1}
            onAdded={changed}
          />
          )}
        </>
      )}
    </div>
  )
}
