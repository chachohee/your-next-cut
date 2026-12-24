-- 웹 푸시 알림 (docs/02-design/web-push.md, 2026-12-24)

-- 알림을 켠 기기(브라우저) 하나 = 한 줄. 방문자에 묶음: 로그인하면 대표 방문자로 옮기고, 기록 지우기·탈퇴·1년 삭제 때 같이 지움
CREATE TABLE push_subscription (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    visitor_id          CHAR(36)      NOT NULL,
    endpoint            VARCHAR(2048) NOT NULL, -- 푸시 서비스 주소 (구글·애플 등, 허용한 호스트만)
    endpoint_hash       CHAR(64)      NOT NULL, -- 주소가 길어 유니크는 SHA-256(hex)로
    p256dh              VARCHAR(100)  NOT NULL, -- 내용 암호화용 브라우저 공개 키 (base64url, 65바이트)
    auth                VARCHAR(50)   NOT NULL, -- 내용 암호화용 브라우저 인증 비밀 (base64url, 16바이트)
    notice_enabled      BOOLEAN       NOT NULL, -- 운영 공지 (정보성)
    new_story_enabled   BOOLEAN       NOT NULL, -- 새 작품·새 회차 (광고성)
    attendance_enabled  BOOLEAN       NOT NULL, -- 출석 리마인더 (광고성, 회원만 실제로 받음)
    marketing_agreed_at DATETIME(6)   NULL,     -- 광고성 알림 수신 동의 시각. 광고성 둘 다 끄면 NULL (정보통신망법 50조)
    created_at          DATETIME(6)   NOT NULL,
    updated_at          DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_push_subscription_endpoint (endpoint_hash),
    KEY idx_push_subscription_visitor (visitor_id),
    CONSTRAINT fk_push_subscription_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id)
);

-- 보낸 알림 기록 (관리자 보내기 + 매일 출석 리마인더)
CREATE TABLE push_broadcast (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    kind       VARCHAR(20)  NOT NULL, -- NEW_STORY, NOTICE, ATTENDANCE
    title      VARCHAR(100) NOT NULL, -- 실제로 보낸 제목 (서버가 붙인 "(광고)" 포함)
    body       VARCHAR(300) NOT NULL, -- 실제로 보낸 본문 (출석 리마인더는 대표 문구)
    url        VARCHAR(200) NOT NULL, -- 알림을 누르면 열 화면 (우리 사이트 경로)
    sent_by    VARCHAR(100) NOT NULL, -- 관리자 아이디, 자동이면 system
    targets    INT          NOT NULL,
    sent       INT          NOT NULL,
    gone       INT          NOT NULL, -- 푸시 서비스가 만료를 알려(404·410) 지운 구독
    failed     INT          NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
);
