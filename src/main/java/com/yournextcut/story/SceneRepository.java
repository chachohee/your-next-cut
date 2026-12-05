package com.yournextcut.story;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SceneRepository extends JpaRepository<Scene, Long> {

    List<Scene> findByEpisodeIdOrderById(Long episodeId);

    List<Scene> findByNextSceneId(Long nextSceneId);

    boolean existsByEpisodeIdAndCode(Long episodeId, String code);

    /** 회차들의 엔딩 장면을 회차 순서·장면 코드 순서로 */
    @Query("""
            SELECT s FROM Scene s
            JOIN FETCH s.episode e
            WHERE e.id IN :episodeIds AND s.isEnding = true
            ORDER BY e.episodeNo, s.code
            """)
    List<Scene> findEndings(Collection<Long> episodeIds);
}
