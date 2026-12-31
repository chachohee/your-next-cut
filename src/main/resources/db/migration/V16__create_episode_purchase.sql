-- 회원이 연 유료 회차 (service-plan.md 8장 F-12·F-16). 지금은 포인트로만 엶
CREATE TABLE episode_purchase (
    member_id  BIGINT      NOT NULL,
    episode_id BIGINT      NOT NULL,
    price      INT         NOT NULL, -- 열 때 쓴 포인트 (나중에 가격이 바뀌어도 기록은 그대로). 원장은 point_ledger EPISODE:{회차 id}
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (member_id, episode_id), -- 같은 회차는 한 번만: if문이 아니라 PK가 막음
    CONSTRAINT ck_episode_purchase_price CHECK (price > 0),
    CONSTRAINT fk_episode_purchase_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_episode_purchase_episode FOREIGN KEY (episode_id) REFERENCES episode (id)
);
