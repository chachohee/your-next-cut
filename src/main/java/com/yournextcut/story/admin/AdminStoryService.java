package com.yournextcut.story.admin;

import com.yournextcut.genre.Genre;
import com.yournextcut.genre.GenreRepository;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Story;
import com.yournextcut.story.StoryRepository;
import com.yournextcut.story.admin.dto.AdminEpisodeCount;
import com.yournextcut.story.admin.dto.AdminStoryDetailResponse;
import com.yournextcut.story.admin.dto.AdminStorySummaryResponse;
import com.yournextcut.story.admin.dto.EpisodeRequest;
import com.yournextcut.story.admin.dto.StoryRequest;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminStoryService {

    private final StoryRepository storyRepository;
    private final EpisodeRepository episodeRepository;
    private final GenreRepository genreRepository;
    private final com.yournextcut.global.media.MediaUrlResolver mediaUrlResolver;

    /** 작품 목록 + 회차 수: 쿼리 2번 (작품마다 회차를 세지 않음) */
    @Transactional(readOnly = true)
    public List<AdminStorySummaryResponse> list() {
        List<Story> stories = storyRepository.findAllForAdmin();
        if (stories.isEmpty()) {
            return List.of();
        }
        Map<Long, AdminEpisodeCount> counts = episodeRepository
                .countForAdmin(stories.stream().map(Story::getId).toList(), PublishStatus.PUBLISHED).stream()
                .collect(Collectors.toMap(AdminEpisodeCount::storyId, Function.identity()));
        return stories.stream().map(s -> AdminStorySummaryResponse.of(s, counts.get(s.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public AdminStoryDetailResponse get(Long id) {
        Story story = find(id);
        return AdminStoryDetailResponse.of(story, episodeRepository.findByStoryIdOrderByEpisodeNo(id),
                mediaUrlResolver.toUrl(story.getCoverKey()));
    }

    public AdminStoryDetailResponse create(StoryRequest request) {
        Genres genres = resolveGenres(request);
        Story story = new Story(request.title(), request.logline(), genres.primary());
        story.changeGenres(genres.primary(), genres.all());
        story.changeCoverKey(request.coverKey());
        storyRepository.save(story);
        return AdminStoryDetailResponse.of(story, List.of(), mediaUrlResolver.toUrl(story.getCoverKey()));
    }

    /** 공개 → 비공개. 사용자 조회는 모두 작품 status = PUBLISHED로 거르므로 목록·상세·플레이 시작에서 함께 빠짐 */
    public void hide(Long id) {
        Story story = find(id);
        if (story.getStatus() != PublishStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.STORY_STATUS_CONFLICT);
        }
        story.hide();
    }

    /** 비공개 → 다시 공개. 회차는 공개 상태 그대로라 검증을 다시 하지 않음 */
    public void show(Long id) {
        Story story = find(id);
        if (story.getStatus() != PublishStatus.HIDDEN) {
            throw new BusinessException(ErrorCode.STORY_STATUS_CONFLICT);
        }
        story.publish();
    }

    /**
     * 홈 대표로 지정 (홈 맨 위 큰 카드). 공개 중인 작품만. 한 번에 하나라서 다른 작품의 지정을 먼저 지움.
     * 동시에 두 작품을 지정해도 홈은 지정 시각이 아니라 값이 있는 작품을 앞에 두므로 화면이 깨지진 않음(둘 다 앞에 옴)
     */
    public void feature(Long id, LocalDateTime now) {
        Story story = find(id);
        if (story.getStatus() != PublishStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.STORY_STATUS_CONFLICT);
        }
        storyRepository.clearFeatured();
        find(id).feature(now);
    }

    /** 대표 지정 풀기 → 홈은 다시 최신작이 큰 카드 */
    public void unfeature(Long id) {
        find(id).unfeature();
    }

    public void update(Long id, StoryRequest request) {
        Story story = find(id);
        Genres genres = resolveGenres(request);
        story.changeInfo(request.title(), request.logline());
        story.changeGenres(genres.primary(), genres.all());
        story.changeCoverKey(request.coverKey());
    }

    /**
     * 회차 번호는 서버가 정함 (마지막 번호 + 1).
     * 동시에 두 개를 만들어 같은 번호가 나오면 UNIQUE(story_id, episode_no)가 하나를 막음 → 409
     */
    public AdminStoryDetailResponse.EpisodeItem createEpisode(Long storyId, EpisodeRequest request) {
        Story story = find(storyId);
        int episodeNo = episodeRepository.findMaxEpisodeNo(storyId) + 1;
        try {
            Episode episode = episodeRepository.saveAndFlush(new Episode(story, episodeNo, request.title()));
            return AdminStoryDetailResponse.EpisodeItem.from(episode);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.CONCURRENT_EDIT);
        }
    }

    /** 제목은 공개 뒤에도 고칠 수 있음 (구조가 아니라 문구) */
    public void updateEpisode(Long episodeId, EpisodeRequest request) {
        episodeRepository.findById(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND))
                .changeTitle(request.title());
    }

    private Story find(Long id) {
        return storyRepository.findForAdmin(id).orElseThrow(() -> new BusinessException(ErrorCode.STORY_NOT_FOUND));
    }

    /** 장르 code를 한 번에 조회. 없는 code가 있으면 무엇이 없는지 알려줌 */
    private Genres resolveGenres(StoryRequest request) {
        Set<String> codes = new HashSet<>(request.genreCodes());
        codes.add(request.primaryGenreCode());
        Map<String, Genre> found = genreRepository.findByCodeIn(codes).stream()
                .collect(Collectors.toMap(Genre::getCode, Function.identity()));
        Set<String> missing = new TreeSet<>(codes);
        missing.removeAll(found.keySet());
        if (!missing.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "없는 장르: " + String.join(", ", missing));
        }
        return new Genres(found.get(request.primaryGenreCode()), new HashSet<>(found.values()));
    }

    private record Genres(Genre primary, Set<Genre> all) {
    }
}
