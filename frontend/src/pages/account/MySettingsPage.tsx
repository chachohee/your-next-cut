import { useState } from 'react'
import { readAutoAdvance, readSound, writeAutoAdvance, writeSound } from '../../api/playPrefs'
import { SiteFooter } from '../../components/SiteFooter'
import { usePageTitle } from '../../hooks/usePageTitle'
import { AccountHeader } from './AccountHeader'
import { PushSettings } from './PushSettings'
import { TextSizeSetting } from './TextSizeSetting'
import '../MyAccountPage.css'

/** 켬·끔 두 칸짜리 고르기 (글씨 크기와 같은 칩 모양 라디오) */
function OnOffSetting({
  name,
  label,
  hint,
  initial,
  onChange,
}: {
  name: string
  label: string
  hint: string
  initial: () => boolean
  onChange: (on: boolean) => void
}) {
  const [on, setOn] = useState(initial)
  const choose = (next: boolean) => {
    setOn(next)
    onChange(next)
  }
  return (
    <fieldset className="setting-choice">
      <legend className="t-body">{label}</legend>
      <div className="setting-choice__options">
        {[false, true].map((value) => (
          <label key={String(value)} className="chip setting-choice__option">
            <input type="radio" name={name} checked={on === value} onChange={() => choose(value)} />
            {value ? '켬' : '끔'}
          </label>
        ))}
      </div>
      <p className="t-caption muted">{hint}</p>
    </fieldset>
  )
}

/**
 * 내 계정 › 설정: 화면(글씨 크기)·플레이(대사 자동 넘김·대사 음성)·알림(웹 푸시, 받을 종류는 서버에 저장).
 * 모두 개인정보가 아닌 화면 설정이라 서버에 보내지 않고 이 브라우저에만 기억 (playPrefs·displayPrefs).
 * 플레이 설정은 대사 카드의 버튼과 같은 값이라 어느 쪽에서 바꿔도 같이 바뀜
 */
export function MySettingsPage() {
  usePageTitle('설정')
  return (
    <div className="screen">
      <AccountHeader title="설정" back={{ to: '/me', label: '내 계정' }} />
      <main className="account-content">
        <TextSizeSetting />
        <section className="account-section" aria-labelledby="settings-play">
          <h2 id="settings-play" className="t-label">
            플레이
          </h2>
          <OnOffSetting
            name="auto-advance"
            label="대사 자동 넘김"
            hint="켜면 글 길이에 맞춰 다음 대사로 넘어가요. 선택지와 조사 장면에서는 멈춰요."
            initial={readAutoAdvance}
            onChange={writeAutoAdvance}
          />
          <OnOffSetting
            name="sound"
            label="대사 음성"
            hint="음성이 있는 작품에서 대사를 소리로 들려줘요."
            initial={readSound}
            onChange={writeSound}
          />
        </section>
        <PushSettings />
        <p className="t-caption muted">설정은 이 기기에만 저장돼요. 알림은 받을 종류를 서버에 저장해요.</p>
      </main>
      <SiteFooter />
    </div>
  )
}
