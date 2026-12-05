package com.yournextcut.genre;

import com.yournextcut.genre.dto.GenreResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class GenreController {

    private final GenreRepository genreRepository;

    /** 홈의 장르 칩. 작품 수가 0이면 프론트가 "준비 중"으로 표시 */
    @GetMapping("/api/genres")
    @Transactional(readOnly = true)
    public List<GenreResponse> list() {
        return genreRepository.findAllWithPublishedStoryCount().stream()
                .map(GenreResponse::from)
                .toList();
    }
}
