package com.yournextcut.play;

import com.yournextcut.play.dto.EndingReachCount;
import com.yournextcut.play.dto.EpisodeEndingCount;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PlaySessionRepository extends JpaRepository<PlaySession, Long> {

    @Query("""
            SELECT ps FROM PlaySession ps
            JOIN FETCH ps.currentScene
            JOIN FETCH ps.episode e
            JOIN FETCH e.story s
            JOIN FETCH s.primaryGenre
            WHERE ps.id = :id
            """)
    Optional<PlaySession> findWithCurrentScene(Long id);

    /** 이어보기: 끝나지 않은 내 최근 세션 (인덱스: visitor_id, episode_id, finished_at) */
    Optional<PlaySession> findFirstByVisitorIdAndEpisodeIdAndFinishedAtIsNullOrderByIdDesc(
            UUID visitorId, Long episodeId);

    /** 이 세션보다 먼저 같은 엔딩을 본 적이 있는지 → 엔딩 화면의 "처음 본 엔딩" 표시 */
    boolean existsByVisitorIdAndEndingSceneIdAndIdLessThan(UUID visitorId, Long endingSceneId, Long sessionId);

    long countByEpisodeIdAndEndingSceneId(Long episodeId, Long endingSceneId);

    long countByEpisodeIdAndEndingSceneIsNotNull(Long episodeId);

    /** 내가 본 엔딩 장면 id (엔딩 도감) */
    @Query("""
            SELECT DISTINCT ps.endingScene.id FROM PlaySession ps
            WHERE ps.visitor.id = :visitorId
              AND ps.episode.id IN :episodeIds
              AND ps.endingScene IS NOT NULL
            """)
    List<Long> findMyEndingSceneIds(UUID visitorId, Collection<Long> episodeIds);

    /** 엔딩별 도달 수 (엔딩 분포). 집계 테이블 없이 GROUP BY (인덱스: episode_id, ending_scene_id) */
    @Query("""
            SELECT new com.yournextcut.play.dto.EndingReachCount(ps.episode.id, ps.endingScene.id, COUNT(ps))
            FROM PlaySession ps
            WHERE ps.episode.id IN :episodeIds AND ps.endingScene IS NOT NULL
            GROUP BY ps.episode.id, ps.endingScene.id
            """)
    List<EndingReachCount> countEndingReaches(Collection<Long> episodeIds);

    /** 회차별로 내가 본 엔딩 종류 수. 같은 엔딩을 여러 번 봐도 1개 (인덱스: visitor_id, episode_id, finished_at) */
    @Query("""
            SELECT new com.yournextcut.play.dto.EpisodeEndingCount(ps.episode.id, COUNT(DISTINCT ps.endingScene.id))
            FROM PlaySession ps
            WHERE ps.visitor.id = :visitorId
              AND ps.episode.id IN :episodeIds
              AND ps.endingScene IS NOT NULL
            GROUP BY ps.episode.id
            """)
    List<EpisodeEndingCount> countMyEndings(UUID visitorId, Collection<Long> episodeIds);
}
