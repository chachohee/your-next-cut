-- 출석 체크 (service-plan.md 8장 F-17, 2026-12-16 결정): 회원이 하루 한 번 출석.
-- 연속 7·14·21·28일째에 100·120·140·160P (28일 주기, 하루라도 빠지면 연속 1일부터). 날짜는 한국 시간 기준
CREATE TABLE attendance (
    member_id   BIGINT      NOT NULL,
    attend_date DATE        NOT NULL,
    streak      INT         NOT NULL, -- 오늘까지 연속 출석 일수 (어제 출석이 있으면 어제 + 1, 없으면 1)
    reward      INT         NOT NULL, -- 이날 받은 포인트 (보상 날이 아니면 0). 원장은 point_ledger ATTENDANCE:{날짜}
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (member_id, attend_date), -- 하루 한 번: if문이 아니라 PK가 막음
    CONSTRAINT ck_attendance_streak CHECK (streak >= 1),
    CONSTRAINT fk_attendance_member FOREIGN KEY (member_id) REFERENCES member (id)
);
