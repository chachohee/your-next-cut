-- 포인트 원장 (service-plan.md 8장 F-13): 출석·쿠폰·충전 보너스로 무상 지급, 회차 구매에 씀. 회원만
-- 잔액(point_account)과 원장(point_ledger)을 같은 트랜잭션에서 바꾸고, 잔액 행을 잠가(FOR UPDATE) 한 회원의 적립·사용·소멸을 차례로 처리

-- 회원별 잔액. 원장 합계와 항상 같음 (매번 원장을 더하지 않고 바로 읽으려고 둠)
CREATE TABLE point_account (
    member_id  BIGINT      NOT NULL,
    balance    INT         NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (member_id),
    CONSTRAINT ck_point_account_balance CHECK (balance >= 0),
    CONSTRAINT fk_point_account_member FOREIGN KEY (member_id) REFERENCES member (id)
);

-- 추가만 하는 원장. 적립은 +, 사용·소멸은 -
CREATE TABLE point_ledger (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    member_id     BIGINT       NOT NULL,
    reason        VARCHAR(30)  NOT NULL, -- ATTENDANCE, COUPON, CHARGE_BONUS (적립) / EPISODE_PURCHASE (사용) / EXPIRED (소멸)
    amount        INT          NOT NULL,
    balance_after INT          NOT NULL, -- 이 줄을 반영한 뒤 잔액 (내역 화면)
    remaining     INT          NULL,     -- 적립 줄만: 아직 쓰지 않은 양. 소멸이 먼저 오는 적립부터 씀
    expires_at    DATETIME(6)  NULL,     -- 적립 줄만: 소멸 시각. NULL이면 소멸 없음 (유효기간은 아직 정하지 않음)
    ref_key       VARCHAR(100) NOT NULL, -- 같은 일로 두 번 적립·사용되지 않게 (예: ATTENDANCE:2026-12-16)
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_point_ledger_ref (member_id, ref_key),
    KEY idx_point_ledger_member (member_id, id), -- 내 내역 (최신순), 쓸 적립 찾기
    KEY idx_point_ledger_expiring (expires_at),  -- 소멸 대상 찾기 (매일)
    CONSTRAINT ck_point_ledger_amount CHECK (amount <> 0),
    CONSTRAINT ck_point_ledger_remaining CHECK (remaining IS NULL OR remaining >= 0),
    CONSTRAINT fk_point_ledger_member FOREIGN KEY (member_id) REFERENCES member (id)
);
