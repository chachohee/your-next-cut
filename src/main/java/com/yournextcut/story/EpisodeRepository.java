package com.yournextcut.story;

import com.yournextcut.story.dto.StoryEpisodeStats;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface EpisodeRepository extends JpaRepository<Episode, Long> {

    /** 플레이할 수 있는 회차: 회차와 작품이 모두 공개 상태 */
    @Query("""
            SELECT e FROM Episode e
            JOIN FETCH e.story s
            JOIN FETCH s.primaryGenre
            LEFT JOIN FETCH e.startScene
            WHERE e.id = :id AND e.status = :status AND s.status = :status
            """)
    Optional<Episode> findPlayable(Long id, PublishStatus status);

    List<Episode> findByStoryIdAndStatusOrderByEpisodeNo(Long storyId, PublishStatus status);

    List<Episode> findByStoryIdOrderByEpisodeNo(Long storyId);

    /** 앞 화·다음 화 찾기 (이어지는 회차, P-22) */
    Optional<Episode> findByStoryIdAndEpisodeNo(Long storyId, int episodeNo);

    /**
     * 구조를 바꾸는 편집과 공개는 회차 행을 잠그고 함 (SELECT … FOR UPDATE).
     * 공개 검증 중에 다른 탭에서 장면을 바꿔, 검증한 그래프와 공개된 그래프가 달라지는 일을 막음
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Episode e WHERE e.id = :id")
    Optional<Episode> findByIdForUpdate(Long id);

    /** 에디터 위쪽 경로(작품 / 회차)에 작품 제목이 필요해 같이 읽음 */
    @Query("SELECT e FROM Episode e JOIN FETCH e.story WHERE e.id = :id")
    Optional<Episode> findWithStory(Long id);

    @Query("SELECT COALESCE(MAX(e.episodeNo), 0) FROM Episode e WHERE e.story.id = :storyId")
    int findMaxEpisodeNo(Long storyId);

    /** 관리자 작품 목록: 전체 회차 수와 공개 회차 수를 한 번에 */
    @Query("""
            SELECT new com.yournextcut.story.admin.dto.AdminEpisodeCount(
                e.story.id, COUNT(e), SUM(CASE WHEN e.status = :published THEN 1 ELSE 0 END))
            FROM Episode e
            WHERE e.story.id IN :storyIds
            GROUP BY e.story.id
            """)
    List<com.yournextcut.story.admin.dto.AdminEpisodeCount> countForAdmin(
            Collection<Long> storyIds, PublishStatus published);

    /** 작품 목록의 회차 수·선택 수·엔딩 수를 작품마다 따로 조회하지 않고 한 번에 (N+1 방지) */
    @Query("""
            SELECT new com.yournextcut.story.dto.StoryEpisodeStats(
                e.story.id, COUNT(e), COALESCE(SUM(e.choiceCount), 0), COALESCE(SUM(e.endingCount), 0),
                MIN(e.publishedAt))
            FROM Episode e
            WHERE e.story.id IN :storyIds AND e.status = :status
            GROUP BY e.story.id
            """)
    List<StoryEpisodeStats> findStatsByStoryIds(Collection<Long> storyIds, PublishStatus status);
}
