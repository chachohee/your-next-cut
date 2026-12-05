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

    interface GenreStoryCount {
        String getCode();

        String getName();

        long getStoryCount();
    }
}
