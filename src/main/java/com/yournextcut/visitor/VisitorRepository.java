package com.yournextcut.visitor;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface VisitorRepository extends JpaRepository<Visitor, UUID> {

    /**
     * 방문자 확인(CurrentVisitorArgumentResolver)이 요청마다 부름. 기본값(SimpleJpaRepository의 읽기 전용 트랜잭션)이면
     * 컨트롤러보다 먼저 트랜잭션을 따로 열어 SELECT 하나에 SET 4번 + COMMIT 1번이 붙음 (2026-12 부하 측정에서 찾음).
     * SUPPORTS: 이미 트랜잭션 안이면 거기에 참여하고, 아니면 트랜잭션 없이(autocommit) SELECT만 보냄. 읽기 하나라 충분함
     */
    @Override
    @Transactional(propagation = Propagation.SUPPORTS)
    boolean existsById(UUID id);
}
