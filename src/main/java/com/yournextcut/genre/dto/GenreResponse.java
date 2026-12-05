package com.yournextcut.genre.dto;

import com.yournextcut.genre.GenreRepository.GenreStoryCount;

public record GenreResponse(String code, String name, long storyCount) {

    public static GenreResponse from(GenreStoryCount row) {
        return new GenreResponse(row.getCode(), row.getName(), row.getStoryCount());
    }
}
