-- 관리자 여러 명 (Notion T-14, docs/02-design/api.md 4.0-3·4.0-4)
-- 루트 관리자는 환경 변수라 이 테이블에 없음

CREATE TABLE admin_account (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    username                 VARCHAR(30)  NOT NULL,
    password_hash            VARCHAR(100) NOT NULL,
    enabled                  BOOLEAN      NOT NULL DEFAULT TRUE,
    password_change_required BOOLEAN      NOT NULL DEFAULT TRUE,
    session_version          INT          NOT NULL DEFAULT 0,
    last_login_at            DATETIME(6)  NULL,
    created_at               DATETIME(6)  NOT NULL,
    updated_at               DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_admin_account_username UNIQUE (username)
);

CREATE TABLE admin_permission (
    admin_id   BIGINT      NOT NULL,
    permission VARCHAR(30) NOT NULL,
    PRIMARY KEY (admin_id, permission),
    CONSTRAINT fk_admin_permission_admin FOREIGN KEY (admin_id) REFERENCES admin_account (id)
);

-- 추가만 하는 기록. admin_id는 FK 없음 (루트·로그인 실패는 NULL, 계정은 지우지 않음)
CREATE TABLE admin_audit_log (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    admin_id       BIGINT       NULL,
    actor_username VARCHAR(100) NOT NULL,
    root           BOOLEAN      NOT NULL,
    method         VARCHAR(10)  NOT NULL,
    path           VARCHAR(255) NOT NULL,
    status         INT          NOT NULL,
    request_body   JSON         NULL,
    ip             VARCHAR(45)  NULL,
    created_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_admin_audit_log_actor (actor_username, id)
);
