package com.yournextcut.story;

import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface StoryRepository extends JpaRepository<Story, Long> {

    /**
     * 공개 작품 목록 + 대표 장르 + 장르 태그를 쿼리 1번으로 (fetch join).
     * 장르 필터는 서브쿼리로 거름: fetch join한 genres에 바로 조건을 걸면 태그 목록이 필터한 장르 하나로 잘림
     */
    @Query("""
            SELECT s FROM Story s
            JOIN FETCH s.primaryGenre
            JOIN FETCH s.genres
            WHERE s.status = :status
              AND (:genreCode IS NULL OR s.id IN (
                    SELECT s2.id FROM Story s2 JOIN s2.genres g2 WHERE g2.code = :genreCode))
            ORDER BY s.id DESC
            """)
    List<Story> findAllWithGenres(PublishStatus status, @Nullable String genreCode);

    boolean existsByIdAndStatus(Long id, PublishStatus status);

    /** 홈 대표는 한 번에 하나: 새로 지정하기 전에 기존 지정을 모두 지움 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Story s SET s.featuredAt = NULL WHERE s.featuredAt IS NOT NULL")
    int clearFeatured();

    /** 관리자: DRAFT 포함 전체 */
    @Query("""
            SELECT DISTINCT s FROM Story s
            JOIN FETCH s.primaryGenre
            JOIN FETCH s.genres
            ORDER BY s.id DESC
            """)
    List<Story> findAllForAdmin();

    @Query("""
            SELECT s FROM Story s
            JOIN FETCH s.primaryGenre
            JOIN FETCH s.genres
            WHERE s.id = :id
            """)
    Optional<Story> findForAdmin(Long id);

    /** 장르 삭제 전 확인 (대표 장르는 태그에도 항상 들어 있음) */
    boolean existsByGenres_Id(Long genreId);

    @Query("""
            SELECT s FROM Story s
            JOIN FETCH s.primaryGenre
            JOIN FETCH s.genres
            WHERE s.id = :id AND s.status = :status
            """)
    Optional<Story> findWithGenres(Long id, PublishStatus status);
}
