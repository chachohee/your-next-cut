package com.yournextcut.story;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChoiceRepository extends JpaRepository<Choice, Long> {

    List<Choice> findByFromSceneIdOrderBySortOrder(Long fromSceneId);

    /** 에디터 화면: 회차의 모든 선택지 */
    @Query("""
            SELECT c FROM Choice c
            WHERE c.fromScene.episode.id = :episodeId
            ORDER BY c.fromScene.id, c.sortOrder
            """)
    List<Choice> findByEpisodeId(Long episodeId);

    /** 장면을 지울 때 같이 지울 선택지 (이 장면에서 나가는 것 + 이 장면으로 들어오는 것) */
    @Query("SELECT c FROM Choice c WHERE c.fromScene.id = :sceneId OR c.toScene.id = :sceneId")
    List<Choice> findConnectedTo(Long sceneId);

    @Query("SELECT c FROM Choice c JOIN FETCH c.fromScene WHERE c.id = :id")
    Optional<Choice> findWithFromScene(Long id);

    @Query("SELECT c FROM Choice c JOIN FETCH c.toScene WHERE c.id = :id")
    Optional<Choice> findWithToScene(Long id);
}
