package com.yournextcut.admin.twofactor;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 한 번만 쓰는 것(숫자·복구 코드)을 조건부 UPDATE로 막으므로 JPA 없이 직접 SQL */
@Repository
@RequiredArgsConstructor
class AdminTwoFactorRepository {

    private final JdbcTemplate jdbc;

    boolean exists(String username) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM admin_two_factor WHERE username = ?)", Boolean.class, username));
    }

    Set<String> findUsernames() {
        return new HashSet<>(jdbc.queryForList("SELECT username FROM admin_two_factor", String.class));
    }

    Optional<byte[]> findSecret(String username) {
        return jdbc.query("SELECT secret FROM admin_two_factor WHERE username = ?",
                (rs, i) -> rs.getBytes("secret"), username).stream().findFirst();
    }

    /** 이미 켜져 있으면 PK 중복 (DuplicateKeyException) */
    void insert(String username, byte[] secret, long lastUsedStep, LocalDateTime now) {
        jdbc.update("INSERT INTO admin_two_factor (username, secret, last_used_step, created_at) VALUES (?, ?, ?, ?)",
                username, secret, lastUsedStep, now);
    }

    void insertRecoveryCodes(String username, List<String> hashes) {
        jdbc.batchUpdate("INSERT INTO admin_recovery_code (username, code_hash) VALUES (?, ?)",
                hashes.stream().map(hash -> new Object[] {username, hash}).toList());
    }

    /** 마지막으로 쓴 칸보다 뒤일 때만 성공. 같은 숫자를 동시에 보내도 한 요청만 통과 */
    boolean useStep(String username, long step) {
        return jdbc.update("UPDATE admin_two_factor SET last_used_step = ? WHERE username = ? AND last_used_step < ?",
                step, username, step) == 1;
    }

    boolean useRecoveryCode(String username, String hash, LocalDateTime now) {
        return jdbc.update("""
                UPDATE admin_recovery_code SET used_at = ?
                WHERE username = ? AND code_hash = ? AND used_at IS NULL
                """, now, username, hash) == 1;
    }

    /** 복구 코드도 같이 지워짐 (ON DELETE CASCADE) */
    void delete(String username) {
        jdbc.update("DELETE FROM admin_two_factor WHERE username = ?", username);
    }
}
