package com.yournextcut.play;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChoiceLogRepository extends JpaRepository<ChoiceLog, Long> {

    long countBySessionId(Long sessionId);

    /** 내 경로: 고른 순서대로 선택지와 앞뒤 장면까지 한 번에 */
    @Query("""
            SELECT cl FROM ChoiceLog cl
            JOIN FETCH cl.choice c
            JOIN FETCH c.fromScene
            JOIN FETCH c.toScene
            WHERE cl.session.id = :sessionId
            ORDER BY cl.id
            """)
    List<ChoiceLog> findPath(Long sessionId);
}
