import { Link } from 'react-router'
import { LegalPage, Value } from './LegalPage'
import { OPERATOR } from './operator'

/** 이용약관 (compliance.md 2번). MVP: 무료·로그인 없음. 2차(회원·유료 회차) 때 조항 추가 */
export function TermsPage() {
  return (
    <LegalPage
      label="TERMS"
      title="이용약관"
      meta={
        <>
          시행일 <Value value={OPERATOR.effectiveDate} what="공개일" />
        </>
      }
    >
      <h2>1. 서비스</h2>
      <p>
        "다음 컷은 네가"(이하 서비스)는 장면마다 선택지를 골라 이야기를 진행하는 1인칭 선택형 애니를 무료로
        제공합니다. 운영자: <Value value={OPERATOR.name} what="운영자 성명" />
      </p>

      <h2>2. 이용</h2>
      <ul>
        <li>로그인 없이 누구나 이용할 수 있습니다. 플레이 기록은 이 기기에 저장된 익명 방문자 ID로 이어집니다.</li>
        <li>
          브라우저 데이터를 지우거나 다른 기기를 쓰면 기록이 이어지지 않습니다. 기록 처리는{' '}
          <Link to="/privacy">개인정보처리방침</Link>을 따릅니다.
        </li>
      </ul>

      <h2>3. 콘텐츠 권리</h2>
      <ul>
        <li>작품의 이야기·대사·이미지·영상에 대한 권리는 서비스에 있습니다.</li>
        <li>
          작품 이미지는 AI로 만들었습니다 (<Link to="/ai-notice">AI 이미지 안내</Link>). 등장인물·장소·사건은 모두
          창작입니다.
        </li>
        <li>개인적인 감상·공유(링크, 짧은 화면 캡처)는 괜찮지만, 작품을 통째로 옮기거나 상업적으로 쓰면 안 됩니다.</li>
      </ul>

      <h2>4. 하면 안 되는 일</h2>
      <ul>
        <li>선택 비율 등 통계를 조작하려고 자동화된 요청을 반복해서 보내는 일</li>
        <li>서비스 서버·운영자 화면에 허락 없이 접근하거나 정상 운영을 방해하는 일</li>
        <li>다른 사람의 방문자 ID를 알아내 그 기록을 보거나 지우는 일</li>
      </ul>
      <p>이런 요청은 막거나 기록에서 뺄 수 있습니다.</p>

      <h2>5. 서비스 변경·중단</h2>
      <ul>
        <li>작품·화면은 더 나은 방향으로 바뀔 수 있습니다.</li>
        <li>점검·장애·운영 종료로 서비스를 멈출 수 있으며, 미리 알 수 있는 경우 이 서비스 화면에 알립니다.</li>
      </ul>

      <h2>6. 책임</h2>
      <p>
        서비스는 무료로 제공되며, 운영자의 고의나 중대한 과실이 아닌 장애·기록 손실에 대해서는 책임을 지지 않습니다.
      </p>

      <h2>7. 약관 변경</h2>
      <p>약관을 바꾸면 시행 7일 전부터(이용자에게 불리하게 바뀌면 30일 전부터) 이 화면에 알립니다.</p>

      <h2>8. 문의</h2>
      <p>
        <a href={`mailto:${OPERATOR.email}`}>{OPERATOR.email}</a>
      </p>
    </LegalPage>
  )
}
