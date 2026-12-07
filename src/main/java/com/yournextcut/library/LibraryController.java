package com.yournextcut.library;

import com.yournextcut.library.dto.BookmarkResponse;
import com.yournextcut.library.dto.BookmarkStatusResponse;
import com.yournextcut.library.dto.PlayHistoryResponse;
import com.yournextcut.visitor.CurrentVisitor;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 내 보관함 (api.md 3.16·3.17). 모두 방문자 헤더 필수 */
@RestController
@RequiredArgsConstructor
public class LibraryController {

    private final LibraryService libraryService;

    @GetMapping("/api/me/bookmarks")
    public List<BookmarkResponse> bookmarks(@CurrentVisitor UUID visitorId) {
        return libraryService.bookmarks(visitorId);
    }

    @GetMapping("/api/me/bookmarks/{storyId}")
    public BookmarkStatusResponse status(@PathVariable Long storyId, @CurrentVisitor UUID visitorId) {
        return new BookmarkStatusResponse(libraryService.isBookmarked(visitorId, storyId));
    }

    /** PUT: 같은 요청을 여러 번 보내도 결과가 같음 (두 번 눌러도 한 번만 보관) */
    @PutMapping("/api/me/bookmarks/{storyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void bookmark(@PathVariable Long storyId, @CurrentVisitor UUID visitorId) {
        libraryService.bookmark(visitorId, storyId);
    }

    @DeleteMapping("/api/me/bookmarks/{storyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unbookmark(@PathVariable Long storyId, @CurrentVisitor UUID visitorId) {
        libraryService.unbookmark(visitorId, storyId);
    }

    @GetMapping("/api/me/plays")
    public List<PlayHistoryResponse> plays(@CurrentVisitor UUID visitorId) {
        return libraryService.plays(visitorId);
    }
}
