import { useState } from 'react'
import './SceneFrame.css'

type Props = {
  imageUrl?: string | null
  /** 이미지가 아직 없을 때(미디어 업로드 전) 가운데에 보이는 장면 표시 */
  placeholder: string
  /** 네 귀퉁이 모두(작은 썸네일), 위쪽 둘(아래가 그라데이션으로 이어지는 커버), 오른쪽 위만(큰 카드) */
  corners?: 'all' | 'top' | 'top-right'
}

/**
 * 작품 이미지 자리. 옆에 제목이 같이 보여서 이미지는 장식(alt="")으로 둠.
 * 이미지가 없거나 불러오지 못하면 와이어프레임처럼 컷 표시(모서리 선)만 보여줌
 */
export function SceneFrame({ imageUrl, placeholder, corners = 'all' }: Props) {
  const [failedUrl, setFailedUrl] = useState<string | null>(null)
  const showImage = imageUrl && imageUrl !== failedUrl

  return (
    <div className="scene-frame">
      {showImage ? (
        <img
          className="scene-frame__image"
          src={imageUrl}
          alt=""
          loading="lazy"
          onError={() => setFailedUrl(imageUrl)}
        />
      ) : (
        <span className="scene-frame__placeholder t-label" aria-hidden="true">
          {placeholder}
        </span>
      )}
      <span className={`scene-frame__corners scene-frame__corners--${corners}`} aria-hidden="true" />
    </div>
  )
}
