package com.yournextcut.genre.admin.dto;

import com.yournextcut.genre.Genre;
import com.yournextcut.genre.GenreRepository.AdminGenreRow;

/** storyCount: DRAFT 포함 이 장르를 쓰는 작품 수. 0일 때만 삭제 가능 */
public record AdminGenreResponse(Long id, String code, String name, int sortOrder, long storyCount) {

    public static AdminGenreResponse from(AdminGenreRow row) {
        return new AdminGenreResponse(row.getId(), row.getCode(), row.getName(), row.getSortOrder(), row.getStoryCount());
    }

    public static AdminGenreResponse of(Genre genre, long storyCount) {
        return new AdminGenreResponse(genre.getId(), genre.getCode(), genre.getName(), genre.getSortOrder(), storyCount);
    }
}
