package com.yournextcut.member;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

    Optional<Member> findByVisitorId(UUID visitorId);

    boolean existsByVisitorId(UUID visitorId);
}
