package com.yournextcut.admin.account;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AdminAccountRepository extends JpaRepository<AdminAccount, Long> {

    Optional<AdminAccount> findByUsername(String username);

    /** 요청마다 권한을 다시 읽을 때: 계정과 권한을 쿼리 1번으로 */
    @Query("SELECT a FROM AdminAccount a LEFT JOIN FETCH a.permissions WHERE a.id = :id")
    Optional<AdminAccount> findWithPermissions(Long id);

    @Query("SELECT DISTINCT a FROM AdminAccount a LEFT JOIN FETCH a.permissions ORDER BY a.id")
    List<AdminAccount> findAllWithPermissions();
}
