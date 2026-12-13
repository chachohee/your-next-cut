import { LegalPage } from './LegalPage'

/** AI 이미지·음성 안내 (CLAUDE.md 콘텐츠 규칙, compliance.md 19번) */
export function AiNoticePage() {
  return (
    <LegalPage label="AI NOTICE" title="AI 이미지·음성 안내">
      <ul>
        <li>작품의 장면 이미지는 AI 이미지 생성 도구로 만들었습니다.</li>
        <li>일부 작품의 대사 음성은 AI 음성 합성으로 만들었습니다. 실제 사람의 목소리가 아닙니다.</li>
        <li>
          사용한 도구: Google Gemini
        </li>
        <li>등장인물·배경·이야기는 모두 창작이며, 실제 인물·단체·사건과 관계없습니다.</li>
        <li>다른 작품의 캐릭터나 그림체를 따라 만들지 않습니다.</li>
      </ul>
    </LegalPage>
  )
}
