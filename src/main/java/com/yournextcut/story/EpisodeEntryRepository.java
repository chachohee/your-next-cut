package com.yournextcut.story;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface EpisodeEntryRepository extends JpaRepository<EpisodeEntry, Long> {

    /** 플레이 시작: 앞 화 결말로 이 회차의 시작 장면 찾기 */
    @Query("""
            SELECT ee FROM EpisodeEntry ee JOIN FETCH ee.startScene
            WHERE ee.episode.id = :episodeId AND ee.prevEndScene.id = :prevEndSceneId
            """)
    Optional<EpisodeEntry> findEntry(Long episodeId, Long prevEndSceneId);

    List<EpisodeEntry> findByEpisodeId(Long episodeId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM EpisodeEntry ee WHERE ee.episode.id = :episodeId")
    void deleteByEpisodeId(Long episodeId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM EpisodeEntry ee WHERE ee.prevEndScene.id = :sceneId")
    void deleteByPrevEndSceneId(Long sceneId);
}
