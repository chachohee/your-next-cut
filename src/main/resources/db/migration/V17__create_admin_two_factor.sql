-- 관리자 2단계 인증 (docs/02-design/api.md 4.0-7). 행이 있으면 켜진 것
-- 루트는 환경 변수라 admin_account에 없어서 아이디로 묶음. 루트 아이디는 대소문자를 가리므로 _bin
CREATE TABLE admin_two_factor (
    username       VARCHAR(50) COLLATE utf8mb4_bin NOT NULL,
    secret         VARBINARY(100) NOT NULL, -- 인증 앱과 나눠 가진 비밀값. AES-GCM으로 암호화 (키는 환경 변수라 DB 백업만으로는 못 읽음)
    last_used_step BIGINT         NOT NULL, -- 마지막으로 쓴 숫자의 30초 칸. 이보다 뒤의 칸만 받아 같은 숫자를 두 번 못 씀
    created_at     DATETIME(6)    NOT NULL,
    PRIMARY KEY (username)
);

-- 휴대폰을 잃어버렸을 때 숫자 대신 쓰는 코드. 한 번만, 해시만 저장
CREATE TABLE admin_recovery_code (
    username  VARCHAR(50) COLLATE utf8mb4_bin NOT NULL,
    code_hash CHAR(64)    NOT NULL,
    used_at   DATETIME(6) NULL,
    PRIMARY KEY (username, code_hash),
    CONSTRAINT fk_admin_recovery_code_two_factor FOREIGN KEY (username) REFERENCES admin_two_factor (username) ON DELETE CASCADE
);
