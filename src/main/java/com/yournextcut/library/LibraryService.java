package com.yournextcut.library;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.global.media.MediaUrlResolver;
import com.yournextcut.library.dto.BookmarkResponse;
import com.yournextcut.library.dto.PlayHistoryResponse;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 보관함: 나중에 볼 작품(북마크)과 내 플레이 목록 (api.md 3.16·3.17).
 * 둘 다 방문자에 묶여 있어서 로그인하면 대표 방문자 기준으로 모든 기기의 것이 보임.
 * 목록은 화면 하나에 필요한 열만 골라 JOIN 한 번으로 읽음 (엔티티를 여러 개 불러 조립하지 않게, 쿼리 수 고정)
 */
@Service
@RequiredArgsConstructor
public class LibraryService {

    /** 화면에 보여 줄 최대 개수. 더 많아지면 페이지 나누기 [ ] */
    static final int LIMIT = 100;

    private final JdbcTemplate jdbc;
    private final MediaUrlResolver mediaUrlResolver;

    /**
     * 보관: 이미 있으면 그대로(같은 요청을 여러 번 보내도 결과가 같음, 처음 보관한 시각 유지). 공개 작품만.
     * INSERT IGNORE를 쓰지 않음: 중복뿐 아니라 FK 오류(그사이 지워진 방문자)까지 경고로 삼켜서 401 대신 엉뚱한 404가 됨
     */
    @Transactional
    public void bookmark(UUID visitorId, Long storyId) {
        int rows = jdbc.update("""
                INSERT INTO story_bookmark (visitor_id, story_id, created_at)
                SELECT ?, s.id, ? FROM story s WHERE s.id = ? AND s.status = 'PUBLISHED'
                ON DUPLICATE KEY UPDATE created_at = story_bookmark.created_at
                """, visitorId.toString(), LocalDateTime.now(), storyId);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.STORY_NOT_FOUND);
        }
    }

    /** 보관 취소: 없어도 성공 (같은 요청을 여러 번 보내도 결과가 같음) */
    @Transactional
    public void unbookmark(UUID visitorId, Long storyId) {
        jdbc.update("DELETE FROM story_bookmark WHERE visitor_id = ? AND story_id = ?", visitorId.toString(), storyId);
    }

    @Transactional(readOnly = true)
    public boolean isBookmarked(UUID visitorId, Long storyId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM story_bookmark WHERE visitor_id = ? AND story_id = ?)",
                Boolean.class, visitorId.toString(), storyId));
    }

    /** 최근에 보관한 순. 그사이 비공개로 바뀐 작품은 빼고 보여 줌(보관 기록은 남김: 다시 공개되면 보임) */
    @Transactional(readOnly = true)
    public List<BookmarkResponse> bookmarks(UUID visitorId) {
        return jdbc.query("""
                SELECT s.id, s.title, s.logline, s.cover_key, g.code AS genre, b.created_at
                FROM story_bookmark b
                JOIN story s ON s.id = b.story_id AND s.status = 'PUBLISHED'
                JOIN genre g ON g.id = s.primary_genre_id
                WHERE b.visitor_id = ?
                ORDER BY b.created_at DESC, s.id DESC
                LIMIT ?
                """, (rs, i) -> new BookmarkResponse(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("logline"),
                mediaUrlResolver.toUrl(rs.getString("cover_key")),
                rs.getString("genre"),
                rs.getTimestamp("created_at").toLocalDateTime()), visitorId.toString(), LIMIT);
    }

    /**
     * 회차마다 가장 최근 세션 한 줄, 최근에 플레이한 순.
     * "최근"은 시작·엔딩 시각 중 늦은 것: 선택 시각까지 보려면 선택 기록을 더 읽어야 해서, 화면 순서에는 이 정도로 충분하다고 봄
     */
    @Transactional(readOnly = true)
    public List<PlayHistoryResponse> plays(UUID visitorId) {
        String id = visitorId.toString();
        return jdbc.query("""
                SELECT ps.id AS session_id, s.id AS story_id, s.title AS story_title, s.cover_key, g.code AS genre,
                       e.id AS episode_id, e.episode_no, e.title AS episode_title, e.ending_count,
                       ps.finished_at, ps.started_at, ending.ending_title,
                       (SELECT COUNT(DISTINCT f.ending_scene_id) FROM play_session f
                        WHERE f.visitor_id = ps.visitor_id AND f.episode_id = ps.episode_id
                          AND f.ending_scene_id IS NOT NULL) AS found_endings
                FROM play_session ps
                JOIN (SELECT MAX(id) AS id FROM play_session WHERE visitor_id = ? GROUP BY episode_id) latest
                  ON latest.id = ps.id
                JOIN episode e ON e.id = ps.episode_id AND e.status = 'PUBLISHED'
                JOIN story s ON s.id = e.story_id AND s.status = 'PUBLISHED'
                JOIN genre g ON g.id = s.primary_genre_id
                LEFT JOIN scene ending ON ending.id = ps.ending_scene_id
                ORDER BY GREATEST(ps.started_at, COALESCE(ps.finished_at, ps.started_at)) DESC, ps.id DESC
                LIMIT ?
                """, (rs, i) -> {
            Timestamp finished = rs.getTimestamp("finished_at");
            LocalDateTime started = rs.getTimestamp("started_at").toLocalDateTime();
            return new PlayHistoryResponse(
                    rs.getLong("session_id"),
                    rs.getLong("story_id"),
                    rs.getString("story_title"),
                    mediaUrlResolver.toUrl(rs.getString("cover_key")),
                    rs.getString("genre"),
                    rs.getLong("episode_id"),
                    rs.getInt("episode_no"),
                    rs.getString("episode_title"),
                    finished != null,
                    finished != null ? rs.getString("ending_title") : null,
                    rs.getInt("found_endings"),
                    rs.getInt("ending_count"),
                    finished != null ? finished.toLocalDateTime() : started);
        }, id, LIMIT);
    }
}
