package com.yournextcut.play;

import com.yournextcut.play.dto.EpisodeEndingCount;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PlaySessionRepository extends JpaRepository<PlaySession, Long> {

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
