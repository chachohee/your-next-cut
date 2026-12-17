import { useState } from 'react'
import './SceneFrame.css'

type Props = {
  imageUrl?: string | null
  /** 영상 장면이면 VIDEO */
  mediaType?: 'IMAGE' | 'VIDEO' | null
  /** 대체 텍스트. 옆에 제목이 같이 보이는 썸네일은 장식이라 비워 둠 */
  alt?: string
  /** 이미지가 아직 없을 때(미디어 업로드 전) 가운데에 보이는 장면 표시 */
  placeholder: string
  /** 네 귀퉁이 모두(작은 썸네일), 위쪽 둘(아래가 그라데이션으로 이어지는 커버), 오른쪽 위만(큰 카드) */
  corners?: 'all' | 'top' | 'top-right'
  /** 화면의 주인공 이미지(플레이 장면, 홈 대표 카드): 미루지 않고 먼저 받음. 목록 썸네일은 화면에 보일 때 받음(lazy) */
  priority?: boolean
  /** 목록·상세 표지: 그림이 다 받아지면 블러에서 선명하게 나타남. 플레이 장면은 바로 바뀌어야 해서 끔 */
  reveal?: boolean
}

/**
 * 작품·장면 이미지 자리.
 * 이미지가 없거나 불러오지 못하면 와이어프레임처럼 컷 표시(모서리 선)만 보여줌
 */
export function SceneFrame({
  imageUrl,
  mediaType,
  alt = '',
  placeholder,
  corners = 'all',
  priority = false,
  reveal = false,
}: Props) {
  const [failedUrl, setFailedUrl] = useState<string | null>(null)
  const [loadedUrl, setLoadedUrl] = useState<string | null>(null)
  const showImage = imageUrl && imageUrl !== failedUrl
  const pending = reveal && imageUrl !== loadedUrl

  return (
    <div className="scene-frame">
      {showImage && mediaType === 'VIDEO' ? (
        // 장면 영상은 소리 없이 반복. 대사는 화면에 글자로 따로 나옴
        <video
          className="scene-frame__image"
          src={imageUrl}
          aria-label={alt || undefined}
          aria-hidden={alt ? undefined : true}
          autoPlay
          muted
          loop
          playsInline
          onError={() => setFailedUrl(imageUrl)}
        />
      ) : showImage ? (
        <img
          className={pending ? 'scene-frame__image scene-frame__image--pending' : 'scene-frame__image'}
          src={imageUrl}
          alt={alt}
          onLoad={() => setLoadedUrl(imageUrl)}
          loading={priority ? 'eager' : 'lazy'}
          fetchPriority={priority ? 'high' : 'auto'}
          onError={() => setFailedUrl(imageUrl)}
        />
      ) : (
        <span className="scene-frame__placeholder t-label" role={alt ? 'img' : undefined} aria-label={alt || undefined}>
          <span aria-hidden="true">{placeholder}</span>
        </span>
      )}
      <span className={`scene-frame__corners scene-frame__corners--${corners}`} aria-hidden="true" />
    </div>
  )
}
