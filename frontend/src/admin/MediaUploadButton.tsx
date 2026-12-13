import { useRef, useState } from 'react'
import { ApiError } from '../api/client'
import { errorMessage, uploadMedia, type MediaPurpose } from './api'

const ACCEPT: Record<MediaPurpose, string> = {
  SCENE: 'image/webp,image/png,image/jpeg,video/mp4',
  COVER: 'image/webp,image/png,image/jpeg',
}

/**
 * 파일 고르기 → 업로드 URL 받기 → 저장소에 바로 올리기 → key를 입력칸에 넣음.
 * 형식·크기는 서버가 다시 확인하고(api.md 4.3), 장면·작품 저장은 사용자가 따로 누름
 */
export function MediaUploadButton({
  purpose,
  disabled,
  onUploaded,
  label = '파일 올리기',
  imageOnly = false,
  audioOnly = false,
}: {
  purpose: MediaPurpose
  disabled?: boolean
  onUploaded: (mediaKey: string) => void
  label?: string
  /** 대사 줄 그림처럼 이미지만 받는 곳 */
  imageOnly?: boolean
  /** 대사 줄 음성 */
  audioOnly?: boolean
}) {
  const input = useRef<HTMLInputElement>(null)
  const [state, setState] = useState<{ kind: 'idle' | 'uploading' } | { kind: 'error'; text: string }>({ kind: 'idle' })

  const upload = async (file: File | undefined) => {
    if (!file) return
    setState({ kind: 'uploading' })
    try {
      onUploaded(await uploadMedia(purpose, file))
      setState({ kind: 'idle' })
    } catch (e) {
      const text =
        e instanceof ApiError && e.code === 'STORAGE_NOT_CONFIGURED'
          ? '파일 저장소가 설정되지 않은 서버예요(로컬 개발). key를 직접 적어요.'
          : // 저장소로 바로 올리다 실패한 경우는 서버 응답이 아니라 기본 문구
            errorMessage(e, '파일을 올리지 못했어요. 잠시 뒤 다시 시도해 주세요.')
      setState({ kind: 'error', text })
    } finally {
      if (input.current) input.current.value = '' // 같은 파일을 다시 고를 수 있게
    }
  }

  return (
    <div className="media-upload">
      <input
        ref={input}
        type="file"
        accept={audioOnly ? 'audio/mp4,audio/x-m4a,audio/mpeg,.m4a,.mp3' : imageOnly ? ACCEPT.COVER : ACCEPT[purpose]}
        hidden
        onChange={(e) => upload(e.target.files?.[0])}
      />
      <button
        type="button"
        className="admin-button"
        disabled={disabled || state.kind === 'uploading'}
        onClick={() => input.current?.click()}
      >
        {state.kind === 'uploading' ? '올리는 중…' : label}
      </button>
      <span className="t-caption muted">
        {audioOnly
          ? 'm4a·mp3 5MB까지'
          : purpose === 'SCENE' && !imageOnly
            ? 'webp·png·jpg 5MB, mp4 50MB까지'
            : 'webp·png·jpg 5MB까지'}
      </span>
      {state.kind === 'error' && (
        <p className="t-caption admin-error" role="alert">
          {state.text}
        </p>
      )}
    </div>
  )
}
