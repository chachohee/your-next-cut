package com.yournextcut.story.admin;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Story;
import com.yournextcut.story.admin.GraphValidator.ValidationResult;
import com.yournextcut.story.admin.dto.PublishResponse;
import com.yournextcut.story.admin.dto.ValidationResponse;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminPublishService {

    private final EpisodeRepository episodeRepository;
    private final GraphValidator graphValidator;

    /** 에디터가 저장할 때마다 호출해 하단 패널에 표시 */
    @Transactional(readOnly = true)
    public ValidationResponse validate(Long episodeId) {
        Episode episode = episodeRepository.findById(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));
        return ValidationResponse.from(graphValidator.validate(episode));
    }

    /**
     * 회차 행을 잠그고(편집과 같은 잠금) 검증 → 공개. 잠금을 잡은 채 검증하므로 검증한 그래프가 그대로 공개됨.
     * 첫 회차가 공개되면 작품도 공개
     */
    public PublishResponse publish(Long episodeId, LocalDateTime now) {
        Episode episode = episodeRepository.findByIdForUpdate(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));
        if (episode.getStatus() == PublishStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.EPISODE_PUBLISHED, "이미 공개된 회차입니다.");
        }
        ValidationResult result = graphValidator.validate(episode);
        if (!result.valid()) {
            throw new BusinessException(ErrorCode.GRAPH_INVALID).with("checks", result.checks());
        }
        episode.publish(result.choiceCount(), result.endingCount(), now);
        Story story = episode.getStory();
        if (story.getStatus() == PublishStatus.DRAFT) {
            story.publish();
        }
        return PublishResponse.from(episode);
    }
}
