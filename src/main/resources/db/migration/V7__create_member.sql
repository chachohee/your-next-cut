-- 회원 (service-plan.md 8장 F-11, erd.md MEMBER)
-- 카카오·구글 로그인으로 가입. 저장하는 개인정보는 로그인 식별자(카카오 회원번호, 구글 sub)뿐이고 닉네임·이메일은 받지 않음 (compliance.md 7번)
-- 회원 1명 = 대표 방문자 1개(visitor_id): 플레이 기록·엔딩 도감은 지금처럼 방문자에 묶이고,
-- 다른 기기에서 로그인하면 그 기기도 대표 방문자 UUID를 쓰고 그 기기의 익명 기록을 대표 방문자로 옮김

CREATE TABLE member (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    provider          VARCHAR(20)  NOT NULL, -- KAKAO, GOOGLE
    provider_user_id  VARCHAR(255) NOT NULL, -- 카카오 회원번호, 구글 sub
    visitor_id        CHAR(36)     NOT NULL, -- 대표 방문자
    terms_agreed_at   DATETIME(6)  NOT NULL, -- 이용약관 동의 (필수)
    privacy_agreed_at DATETIME(6)  NOT NULL, -- 개인정보 수집·이용 동의 (필수)
    age_confirmed_at  DATETIME(6)  NOT NULL, -- 만 14세 이상 확인 (필수, compliance.md 만 14세 미만)
    created_at        DATETIME(6)  NOT NULL,
    last_login_at     DATETIME(6)  NOT NULL, -- 1년 쓰지 않은 기록 지우기에서 "쓰는 중" 판단에 포함
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_provider (provider, provider_user_id),
    UNIQUE KEY uk_member_visitor (visitor_id),
    CONSTRAINT fk_member_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id)
);
