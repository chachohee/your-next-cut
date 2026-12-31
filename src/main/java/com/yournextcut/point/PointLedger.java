package com.yournextcut.point;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 포인트 원장 (F-13, erd.md "포인트"). 적립·사용·소멸 모두 같은 순서로 처리:
 * <ol>
 *   <li>회원의 잔액 행(point_account)을 FOR UPDATE로 잠금 → 한 회원의 적립·사용·소멸이 동시에 섞이지 않음</li>
 *   <li>원장(point_ledger)에 한 줄 추가 + 잔액 갱신을 같은 트랜잭션에서</li>
 * </ol>
 * 같은 일로 두 번 적립·사용되지 않게 if문이 아니라 UNIQUE(member_id, ref_key)로 막음 (CLAUDE.md 보안).
 * 잔액이 음수가 되는 것은 DB CHECK(balance >= 0)로 한 번 더 막음.
 *
 * <p>잠금·조건부 갱신을 SQL 그대로 보이려고 JPA 엔티티 대신 JdbcTemplate을 씀 (choice_stat과 같은 방식)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PointLedger {

    private final JdbcTemplate jdbc;

    /**
     * 적립. expiresAt이 null이면 소멸 없음 (유효기간은 아직 정하지 않음 [ ]).
     *
     * @return 적립했으면 true, 같은 refKey로 이미 적립했으면 false (아무것도 바꾸지 않음)
     */
    public boolean earn(long memberId, PointReason reason, int amount, String refKey,
                        @Nullable LocalDateTime expiresAt, LocalDateTime now) {
        requireKind(reason, PointReason.Kind.EARN);
        requirePositive(amount);
        int balance = lockAccount(memberId, now);
        try {
            insert(memberId, reason, amount, balance + amount, amount, expiresAt, refKey, now);
        } catch (DuplicateKeyException e) {
            return false;
        }
        updateBalance(memberId, balance + amount, now);
        return true;
    }

    /**
     * 사용. 소멸 시각이 먼저 오는 적립부터 쓰고(소멸 없는 적립은 맨 나중), 같으면 먼저 받은 것부터.
     * 쓰기 전에 이미 지난 적립을 먼저 소멸시켜, 소멸 배치가 돌기 전이라도 지난 포인트를 쓰지 못하게 함
     *
     * @return 사용한 원장 줄 id. 같은 refKey로 이미 썼으면 409 POINT_ALREADY_USED
     */
    public long use(long memberId, PointReason reason, int amount, String refKey, LocalDateTime now) {
        requireKind(reason, PointReason.Kind.USE);
        requirePositive(amount);
        lockAccount(memberId, now);
        int balance = expireLocked(memberId, now);
        if (balance < amount) {
            throw new BusinessException(ErrorCode.POINT_INSUFFICIENT).with("balance", balance);
        }
        long id;
        try {
            id = insert(memberId, reason, -amount, balance - amount, null, null, refKey, now);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.POINT_ALREADY_USED);
        }
        consume(memberId, amount, now);
        updateBalance(memberId, balance - amount, now);
        return id;
    }

    /**
     * 회원의 잔액 행을 잠그고 잔액을 읽음. 포인트와 다른 기록(회차 구매)을 같이 바꾸는 트랜잭션이 맨 앞에서 부름.
     * 잠그기 전에 다른 것을 읽는 트랜잭션은 READ COMMITTED여야 함 (아니면 잠근 뒤에도 옛 값을 읽음)
     */
    public int lock(long memberId, LocalDateTime now) {
        return lockAccount(memberId, now);
    }

    /** 소멸 배치(PointExpiryScheduler)에서 회원 한 명씩. 지난 적립의 남은 양을 소멸 줄로 남김 */
    public void expire(long memberId, LocalDateTime now) {
        lockAccount(memberId, now);
        expireLocked(memberId, now);
    }

    /** 소멸할 적립이 있는 회원 (매일 배치) */
    @Transactional(readOnly = true)
    public List<Long> membersWithExpired(LocalDateTime now) {
        return jdbc.queryForList("""
                SELECT DISTINCT member_id FROM point_ledger
                WHERE expires_at <= ? AND remaining > 0
                """, Long.class, now);
    }

    /**
     * 잔액 행을 잠그고 잔액을 읽음. 처음이면 0으로 만듦 (동시에 처음 만들어도 PK가 하나만 남김).
     * 행이 있으면 ON DUPLICATE KEY UPDATE도 그 행을 잠그지만, 잠금이 목적이라는 걸 FOR UPDATE로 드러냄
     * (둘 다 빼면 PointConcurrencyTest의 동시 사용이 실패하는 것을 확인)
     */
    private int lockAccount(long memberId, LocalDateTime now) {
        jdbc.update("""
                INSERT INTO point_account (member_id, balance, updated_at) VALUES (?, 0, ?)
                ON DUPLICATE KEY UPDATE member_id = member_id
                """, memberId, now);
        return jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ? FOR UPDATE",
                Integer.class, memberId);
    }

    /** 잠근 상태에서 지난 적립을 소멸. 소멸 뒤 잔액 */
    private int expireLocked(long memberId, LocalDateTime now) {
        int balance = jdbc.queryForObject("SELECT balance FROM point_account WHERE member_id = ?",
                Integer.class, memberId);
        List<long[]> expired = jdbc.query("""
                SELECT id, remaining FROM point_ledger
                WHERE member_id = ? AND expires_at <= ? AND remaining > 0
                ORDER BY expires_at, id
                """, (rs, i) -> new long[] {rs.getLong("id"), rs.getInt("remaining")}, memberId, now);
        for (long[] earn : expired) {
            int remaining = (int) earn[1];
            balance -= remaining;
            jdbc.update("UPDATE point_ledger SET remaining = 0 WHERE id = ?", earn[0]);
            // 소멸 줄은 적립 줄마다 하나 (같은 적립이 두 번 소멸되지 않게 ref_key에 적립 id)
            insert(memberId, PointReason.EXPIRED, -remaining, balance, null, null, "EXPIRED:" + earn[0], now);
        }
        if (!expired.isEmpty()) {
            updateBalance(memberId, balance, now);
        }
        return balance;
    }

    /** 사용한 양만큼 적립 줄의 남은 양을 줄임. 잠근 상태에서만 부름 */
    private void consume(long memberId, int amount, LocalDateTime now) {
        List<long[]> earns = jdbc.query("""
                SELECT id, remaining FROM point_ledger
                WHERE member_id = ? AND remaining > 0 AND (expires_at IS NULL OR expires_at > ?)
                ORDER BY expires_at IS NULL, expires_at, id
                """, (rs, i) -> new long[] {rs.getLong("id"), rs.getInt("remaining")}, memberId, now);
        int left = amount;
        for (long[] earn : earns) {
            if (left == 0) {
                break;
            }
            int take = (int) Math.min(left, earn[1]);
            jdbc.update("UPDATE point_ledger SET remaining = remaining - ? WHERE id = ?", take, earn[0]);
            left -= take;
        }
        if (left != 0) {
            // 잔액과 남은 적립 합계가 어긋남 = 버그. 트랜잭션을 되돌림
            throw new IllegalStateException("잔액과 적립 합계가 다름: memberId=" + memberId);
        }
    }

    private long insert(long memberId, PointReason reason, int amount, int balanceAfter, @Nullable Integer remaining,
                        @Nullable LocalDateTime expiresAt, String refKey, LocalDateTime now) {
        GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO point_ledger
                        (member_id, reason, amount, balance_after, remaining, expires_at, ref_key, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, memberId);
            ps.setString(2, reason.name());
            ps.setInt(3, amount);
            ps.setInt(4, balanceAfter);
            ps.setObject(5, remaining);
            ps.setTimestamp(6, expiresAt == null ? null : Timestamp.valueOf(expiresAt));
            ps.setString(7, refKey);
            ps.setTimestamp(8, Timestamp.valueOf(now));
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    private void updateBalance(long memberId, int balance, LocalDateTime now) {
        jdbc.update("UPDATE point_account SET balance = ?, updated_at = ? WHERE member_id = ?", balance, now, memberId);
    }

    private static void requireKind(PointReason reason, PointReason.Kind kind) {
        if (reason.kind() != kind) {
            throw new IllegalArgumentException(reason + "는 " + kind + "가 아님");
        }
    }

    /** 금액은 서버가 정하지만, 0·음수가 들어오면 잔액이 거꾸로 늘 수 있어 한 번 더 막음 (security.md 5번) */
    private static void requirePositive(int amount) {
        if (amount <= 0) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "포인트는 1 이상이어야 합니다.");
        }
    }
}
