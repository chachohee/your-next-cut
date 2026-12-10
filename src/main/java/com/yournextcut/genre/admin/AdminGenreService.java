package com.yournextcut.genre.admin;

import com.yournextcut.genre.Genre;
import com.yournextcut.genre.GenreRepository;
import com.yournextcut.genre.admin.dto.AdminGenreResponse;
import com.yournextcut.genre.admin.dto.CreateGenreRequest;
import com.yournextcut.genre.admin.dto.UpdateGenreRequest;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.story.StoryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminGenreService {

    private final GenreRepository genreRepository;
    private final StoryRepository storyRepository;

    @Transactional(readOnly = true)
    public List<AdminGenreResponse> list() {
        return genreRepository.findAllForAdmin().stream().map(AdminGenreResponse::from).toList();
    }

    /** 중복 code는 미리 확인하지만, 동시에 같은 code로 만들면 DB 유니크 제약(uk_genre_code)이 막음 */
    public AdminGenreResponse create(CreateGenreRequest request) {
        if (genreRepository.existsByCode(request.code())) {
            throw new BusinessException(ErrorCode.GENRE_CODE_DUPLICATE);
        }
        try {
            Genre genre = genreRepository.saveAndFlush(new Genre(request.code(), request.name(), request.sortOrder()));
            return AdminGenreResponse.of(genre, 0);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.GENRE_CODE_DUPLICATE);
        }
    }

    public void update(Long id, UpdateGenreRequest request) {
        find(id).change(request.name(), request.sortOrder());
    }

    /** 작품이 쓰는 장르는 409. 확인과 삭제 사이에 작품이 연결되면 FK 제약이 막음 */
    public void delete(Long id) {
        Genre genre = find(id);
        if (storyRepository.existsByGenres_Id(id)) {
            throw new BusinessException(ErrorCode.GENRE_IN_USE);
        }
        try {
            genreRepository.delete(genre);
            genreRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.GENRE_IN_USE);
        }
    }

    private Genre find(Long id) {
        return genreRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.GENRE_NOT_FOUND));
    }
}
