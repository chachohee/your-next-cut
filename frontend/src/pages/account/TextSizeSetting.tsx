import { useState } from 'react'
import { readTextSize, TEXT_SIZES, writeTextSize, type TextSize } from '../../api/displayPrefs'

/**
 * 내 계정 › 설정 › 화면: 글씨 크기 작게·보통·크게. 고르는 즉시 화면 전체에 적용되고 이 기기에 저장됨.
 * 라디오 버튼이라 화살표 키로도 고를 수 있음
 */
export function TextSizeSetting() {
  const [size, setSize] = useState<TextSize>(readTextSize)

  const choose = (next: TextSize) => {
    setSize(next)
    writeTextSize(next)
  }

  return (
    <section className="account-section" aria-labelledby="account-display">
      <h2 id="account-display" className="t-label">
        화면
      </h2>
      <fieldset className="setting-choice">
        <legend className="t-body">글씨 크기</legend>
        <div className="setting-choice__options">
          {TEXT_SIZES.map((option) => (
            <label key={option.value} className="chip setting-choice__option">
              <input
                type="radio"
                name="text-size"
                value={option.value}
                checked={size === option.value}
                onChange={() => choose(option.value)}
              />
              {option.label}
            </label>
          ))}
        </div>
        <p className="t-caption muted">휴대폰의 글씨 크기 설정도 함께 적용돼요.</p>
      </fieldset>
    </section>
  )
}
