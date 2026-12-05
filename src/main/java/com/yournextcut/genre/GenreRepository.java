package com.yournextcut.genre;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GenreRepository extends JpaRepository<Genre, Long> {

    /** 장르별 공개 작품 수. 작품이 없는 장르도 0으로 나와야 해서 genre 기준 LEFT JOIN */
    @Query(nativeQuery = true, value = """
            SELECT g.code AS code, g.name AS name, COUNT(s.id) AS storyCount
            FROM genre g
            LEFT JOIN story_genre sg ON sg.genre_id = g.id
            LEFT JOIN story s ON s.id = sg.story_id AND s.status = 'PUBLISHED'
            GROUP BY g.id, g.code, g.name, g.sort_order
            ORDER BY g.sort_order
            """)
    List<GenreStoryCount> findAllWithPublishedStoryCount();

    /** 관리자 장르 목록: DRAFT 포함 모든 작품 수 (삭제할 수 있는지 판단) */
    @Query(nativeQuery = true, value = """
            SELECT g.id AS id, g.code AS code, g.name AS name, g.sort_order AS sortOrder, COUNT(sg.story_id) AS storyCount
            FROM genre g
            LEFT JOIN story_genre sg ON sg.genre_id = g.id
            GROUP BY g.id, g.code, g.name, g.sort_order
            ORDER BY g.sort_order, g.id
            """)
    List<AdminGenreRow> findAllForAdmin();

    boolean existsByCode(String code);

    List<Genre> findByCodeIn(java.util.Collection<String> codes);

    java.util.Optional<Genre> findByCode(String code);

    interface AdminGenreRow {
        Long getId();

        String getCode();

        String getName();

        int getSortOrder();

        long getStoryCount();
    }

    interface GenreStoryCount {
        String getCode();

        String getName();

        long getStoryCount();
    }
}
