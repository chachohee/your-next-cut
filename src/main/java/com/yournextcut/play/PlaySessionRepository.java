package com.yournextcut.play;

import com.yournextcut.play.dto.EpisodeEndingCount;
import com.yournextcut.play.dto.StoryPlayerCount;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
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

    /** 다음 화 시작: 앞 화에서 가장 최근에 끝낸 내 세션 (P-22, 인덱스: visitor_id, episode_id, finished_at) */
    Optional<PlaySession> findFirstByVisitorIdAndEpisodeIdAndFinishedAtIsNotNullOrderByFinishedAtDescIdDesc(
            UUID visitorId, Long episodeId);

    /** 이 세션보다 먼저 같은 엔딩을 본 적이 있는지 → 엔딩 화면의 "처음 본 엔딩" 표시 */
    boolean existsByVisitorIdAndEndingSceneIdAndIdLessThan(UUID visitorId, Long endingSceneId, Long sessionId);

    /** 내가 본 엔딩 장면 id (엔딩 도감) */
    @Query("""
            SELECT DISTINCT ps.endingScene.id FROM PlaySession ps
            WHERE ps.visitor.id = :visitorId
              AND ps.episode.id IN :episodeIds
              AND ps.endingScene IS NOT NULL
            """)
    List<Long> findMyEndingSceneIds(UUID visitorId, Collection<Long> episodeIds);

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

    /**
     * HOT 표시: since 뒤에 플레이를 시작한 사람 수(방문자 중복 없이)가 많은 공개 작품 순.
     * 같은 사람이 여러 번 다시 해도 1명 (인덱스: started_at, episode_id)
     */
    @Query("""
            SELECT new com.yournextcut.play.dto.StoryPlayerCount(e.story.id, COUNT(DISTINCT ps.visitor.id))
            FROM PlaySession ps
            JOIN ps.episode e
            WHERE ps.startedAt >= :since
              AND e.story.status = com.yournextcut.story.PublishStatus.PUBLISHED
            GROUP BY e.story.id
            HAVING COUNT(DISTINCT ps.visitor.id) >= :minPlayers
            ORDER BY COUNT(DISTINCT ps.visitor.id) DESC, e.story.id DESC
            """)
    List<StoryPlayerCount> findTopStoriesByPlayers(LocalDateTime since, long minPlayers, Limit limit);
}
