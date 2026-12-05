package com.yournextcut.story;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChoiceRepository extends JpaRepository<Choice, Long> {

    List<Choice> findByFromSceneIdOrderBySortOrder(Long fromSceneId);

    @Query("SELECT c FROM Choice c JOIN FETCH c.toScene WHERE c.id = :id")
    Optional<Choice> findWithToScene(Long id);
}
