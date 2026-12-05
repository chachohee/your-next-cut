package com.yournextcut.story;

import com.yournextcut.story.dto.StoryEpisodeStats;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EpisodeRepository extends JpaRepository<Episode, Long> {

    /** 플레이할 수 있는 회차: 회차와 작품이 모두 공개 상태 */
    @Query("""
            SELECT e FROM Episode e
            JOIN FETCH e.story s
            LEFT JOIN FETCH e.startScene
            WHERE e.id = :id AND e.status = :status AND s.status = :status
            """)
    Optional<Episode> findPlayable(Long id, PublishStatus status);

    List<Episode> findByStoryIdAndStatusOrderByEpisodeNo(Long storyId, PublishStatus status);

    /** 작품 목록의 회차 수·선택 수·엔딩 수를 작품마다 따로 조회하지 않고 한 번에 (N+1 방지) */
    @Query("""
            SELECT new com.yournextcut.story.dto.StoryEpisodeStats(
                e.story.id, COUNT(e), COALESCE(SUM(e.choiceCount), 0), COALESCE(SUM(e.endingCount), 0))
            FROM Episode e
            WHERE e.story.id IN :storyIds AND e.status = :status
            GROUP BY e.story.id
            """)
    List<StoryEpisodeStats> findStatsByStoryIds(Collection<Long> storyIds, PublishStatus status);
}
