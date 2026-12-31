package com.yournextcut.play;

import com.yournextcut.event.EventService;
import com.yournextcut.event.EventType;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.play.dto.ChooseResponse;
import com.yournextcut.play.dto.ChooseResponse.Option;
import com.yournextcut.play.dto.ChooseResponse.Result;
import com.yournextcut.play.dto.CurrentSessionResponse;
import com.yournextcut.play.dto.PlayEpisode;
import com.yournextcut.play.dto.PlayResponse;
import com.yournextcut.play.dto.Progress;
import com.yournextcut.play.dto.UnlockResponse;
import com.yournextcut.purchase.PurchaseQuery;
import com.yournextcut.stat.ChoiceStatQuery;
import com.yournextcut.stat.Percentages;
import com.yournextcut.story.Choice;
import com.yournextcut.story.ChoiceRepository;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeEntry;
import com.yournextcut.story.EpisodeEntryRepository;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Scene;
import com.yournextcut.visitor.VisitorRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 플레이 진행. 세션의 현재 장면(current_scene_id)을 기준으로 다음에 갈 수 있는 곳만 허용함.
 * 클라이언트는 "무엇을 골랐는지(choiceId)"만 보내고, 다음 장면·엔딩·기록은 서버가 DB 기준으로 정함
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PlayService {

    private final EpisodeRepository episodeRepository;
    private final EpisodeEntryRepository episodeEntryRepository;
    private final PlaySessionRepository playSessionRepository;
    private final ChoiceRepository choiceRepository;
    private final ChoiceLogRepository choiceLogRepository;
    private final VisitorRepository visitorRepository;
    private final ChoiceStatQuery choiceStatQuery;
    private final EventService eventService;
    private final SceneAssembler sceneAssembler;
    private final PurchaseQuery purchaseQuery;

    /** 플레이 시작: 새 세션 + 시작 장면 (api.md 3.7). 유료 회차는 포인트로 연 회원만, 2화부터는 앞 화를 끝낸 사람만 */
    public PlayResponse start(Long episodeId, UUID visitorId) {
        Episode episode = episodeRepository.findPlayable(episodeId, PublishStatus.PUBLISHED)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));
        if (!episode.isFree() && !purchaseQuery.isPurchased(visitorId, episodeId)) {
            throw new BusinessException(ErrorCode.EPISODE_NOT_PURCHASED);
        }
        PlaySession session = playSessionRepository.save(episode.getEpisodeNo() == 1
                ? firstEpisodeSession(episode, visitorId)
                : continuedSession(episode, visitorId));
        Scene startScene = session.getCurrentScene();
        eventService.record(visitorId, EventType.START, null,
                Map.of("episodeId", episodeId, "sessionId", session.getId()));
        return new PlayResponse(session.getId(), PlayEpisode.from(episode),
                sceneAssembler.toResponse(session, startScene), new Progress(0, episode.getChoiceCount()));
    }

    private PlaySession firstEpisodeSession(Episode episode, UUID visitorId) {
        Scene startScene = episode.getStartScene();
        if (startScene == null) {
            throw new IllegalStateException("공개된 회차에 시작 장면이 없음: episodeId=" + episode.getId());
        }
        return new PlaySession(visitorRepository.getReferenceById(visitorId), episode, startScene, LocalDateTime.now());
    }

    /**
     * 2화부터 (P-22): 앞 화에서 가장 최근에 끝낸 내 세션의 결말로 시작 장면을 정함 (episode_entry).
     * 앞 화를 끝내지 않았거나 그 결말이 이 회차로 이어지지 않으면(최종 엔딩 등) 시작을 막음
     */
    private PlaySession continuedSession(Episode episode, UUID visitorId) {
        Continuation from = continuation(episode, visitorId);
        return new PlaySession(visitorRepository.getReferenceById(visitorId), episode, from.startScene(), from.prev(),
                LocalDateTime.now());
    }

    /** 이 회차를 지금 시작할 수 있는지만 확인 (포인트로 열기 전에). 아니면 409 PREVIOUS_EPISODE_NOT_FINISHED */
    @Transactional(readOnly = true)
    public void requirePreviousFinished(Episode episode, UUID visitorId) {
        continuation(episode, visitorId);
    }

    private record Continuation(PlaySession prev, Scene startScene) {
    }

    private Continuation continuation(Episode episode, UUID visitorId) {
        PlaySession prev = episodeRepository
                .findByStoryIdAndEpisodeNo(episode.getStory().getId(), episode.getEpisodeNo() - 1)
                .flatMap(prevEpisode -> playSessionRepository
                        .findFirstByVisitorIdAndEpisodeIdAndFinishedAtIsNotNullOrderByFinishedAtDescIdDesc(
                                visitorId, prevEpisode.getId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.PREVIOUS_EPISODE_NOT_FINISHED));
        Scene startScene = episodeEntryRepository.findEntry(episode.getId(), prev.getEndingScene().getId())
                .map(EpisodeEntry::getStartScene)
                .orElseThrow(() -> new BusinessException(ErrorCode.PREVIOUS_EPISODE_NOT_FINISHED,
                        "앞 화를 이 회차로 이어지는 결말로 끝내야 시작할 수 있습니다."));
        return new Continuation(prev, startScene);
    }

    /** 이어보기: 끝나지 않은 내 최근 세션 (api.md 3.6) */
    @Transactional(readOnly = true)
    public Optional<CurrentSessionResponse> findCurrent(Long episodeId, UUID visitorId) {
        return playSessionRepository
                .findFirstByVisitorIdAndEpisodeIdAndFinishedAtIsNullOrderByIdDesc(visitorId, episodeId)
                .map(session -> new CurrentSessionResponse(
                        session.getId(),
                        session.getCurrentScene().getCode(),
                        choiceLogRepository.countBySessionId(session.getId())));
    }

    /** 세션 조회: 새로고침·이어보기 (api.md 3.8) */
    @Transactional(readOnly = true)
    public PlayResponse get(Long sessionId, UUID visitorId) {
        PlaySession session = loadOwned(sessionId, visitorId);
        return toPlayResponse(session);
    }

    /**
     * 선택하기 (api.md 3.9). 한 트랜잭션에서 확인 → 세션 이동 → 선택 기록 → 이벤트 기록.
     * 같은 세션에 선택이 동시에 두 번 오면 낙관적 락(@Version)으로 두 번째를 409 CONCURRENT_CHOICE로 막음
     */
    public ChooseResponse choose(Long sessionId, UUID visitorId, Long choiceId) {
        PlaySession session = loadOwned(sessionId, visitorId);
        if (session.isFinished()) {
            throw new BusinessException(ErrorCode.SESSION_FINISHED);
        }
        Long currentSceneId = session.getCurrentScene().getId();
        Choice choice = choiceRepository.findWithToScene(choiceId)
                .filter(c -> c.getFromScene().getId().equals(currentSceneId))
                .orElseThrow(() -> new BusinessException(ErrorCode.CHOICE_NOT_IN_CURRENT_SCENE));
        LocalDateTime now = LocalDateTime.now();

        Scene next = choice.getToScene();
        session.moveTo(next, now);
        flushSessionFirst();
        choiceLogRepository.save(new ChoiceLog(session, choice, now));
        eventService.record(visitorId, EventType.CHOICE, null, Map.of("sessionId", sessionId, "choiceId", choiceId));
        recordEndingIfFinished(session, visitorId);

        return new ChooseResponse(
                result(currentSceneId, choiceId),
                path(session),
                sceneAssembler.toResponse(session, next),
                progress(session));
    }

    /** 자동 진행: 선택지 없이 다음 장면으로 (합류 장면 등). 선택이 아니라 선택 기록·비율에는 들어가지 않음 */
    public PlayResponse advance(Long sessionId, UUID visitorId) {
        PlaySession session = loadOwned(sessionId, visitorId);
        if (session.isFinished()) {
            throw new BusinessException(ErrorCode.SESSION_FINISHED);
        }
        Scene current = session.getCurrentScene();
        if (current.isLocked()) {
            throw new BusinessException(ErrorCode.SCENE_LOCKED);
        }
        Scene next = current.getNextScene();
        if (next == null) {
            throw new BusinessException(ErrorCode.SCENE_NOT_AUTO_ADVANCE);
        }
        return moveToNext(session, visitorId, next);
    }

    /**
     * 자물쇠 풀기 (api.md 3.9-2, investigation.md 6장). 맞으면 자동 진행처럼 next_scene으로, 틀리면 세션 그대로.
     * 시도마다 UNLOCK 이벤트(정답 여부만, 입력한 답은 남기지 않음). 시도 횟수 제한 없음: 계정·다른 사람 데이터와 무관
     */
    public UnlockResponse unlock(Long sessionId, UUID visitorId, String answer) {
        PlaySession session = loadOwned(sessionId, visitorId);
        if (session.isFinished()) {
            throw new BusinessException(ErrorCode.SESSION_FINISHED);
        }
        Scene current = session.getCurrentScene();
        if (!current.isLocked()) {
            throw new BusinessException(ErrorCode.SCENE_NOT_LOCKED);
        }
        boolean correct = current.getSceneLock().matches(answer);
        eventService.record(visitorId, EventType.UNLOCK, null,
                Map.of("sessionId", sessionId, "sceneId", current.getId(), "correct", correct));
        if (!correct) {
            return UnlockResponse.wrong();
        }
        Scene next = current.getNextScene();
        if (next == null) {
            throw new IllegalStateException("자물쇠 장면에 다음 장면이 없음 (검증 LOCK_HAS_NEXT): sceneId=" + current.getId());
        }
        return UnlockResponse.opened(moveToNext(session, visitorId, next));
    }

    private PlayResponse moveToNext(PlaySession session, UUID visitorId, Scene next) {
        session.moveTo(next, LocalDateTime.now());
        flushSessionFirst();
        recordEndingIfFinished(session, visitorId);
        return toPlayResponse(session);
    }

    /** 남의 세션이면 403 (보안 체크리스트 2번). 세션 id는 순번이라 바꿔서 요청할 수 있음 */
    private PlaySession loadOwned(Long sessionId, UUID visitorId) {
        PlaySession session = playSessionRepository.findWithCurrentScene(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
        if (!session.isOwnedBy(visitorId)) {
            throw new BusinessException(ErrorCode.SESSION_NOT_OWNED);
        }
        return session;
    }

    /**
     * 세션 UPDATE(버전 확인)를 다른 INSERT보다 먼저 DB에 보냄.
     * <ul>
     *   <li>낙관적 락 실패를 커밋 시점(컨트롤러 밖)이 아니라 여기서 잡아 409로 바꿈</li>
     *   <li>Hibernate는 flush할 때 INSERT를 UPDATE보다 먼저 보냄. choice_log INSERT가 FK 때문에 세션 행에 공유 락을 잡은 뒤
     *       두 요청이 서로 세션 UPDATE(배타 락)를 기다리면 데드락이 남. UPDATE를 먼저 보내면 두 번째 요청은 기다렸다가
     *       버전이 바뀐 걸 보고 실패함</li>
     * </ul>
     */
    private void flushSessionFirst() {
        try {
            playSessionRepository.flush();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new BusinessException(ErrorCode.CONCURRENT_CHOICE);
        }
    }

    private void recordEndingIfFinished(PlaySession session, UUID visitorId) {
        if (session.isFinished()) {
            eventService.record(visitorId, EventType.ENDING, null,
                    Map.of("sessionId", session.getId(), "endingSceneId", session.getEndingScene().getId()));
        }
    }

    /**
     * 선택 비율. choice_stat은 1분마다 집계돼 방금 고른 선택이 아직 없으므로 내 선택 1표를 더해서 보여줌
     * → 첫 플레이어도 0%가 아니라 "나 100%"를 봄
     */
    private Result result(Long sceneId, Long myChoiceId) {
        List<Choice> options = choiceRepository.findByFromSceneIdOrderBySortOrder(sceneId);
        Map<Long, Long> picks = choiceStatQuery.pickCounts(options.stream().map(Choice::getId).toList());
        List<Long> counts = options.stream()
                .map(c -> picks.getOrDefault(c.getId(), 0L) + (c.getId().equals(myChoiceId) ? 1 : 0))
                .toList();
        List<Integer> percents = Percentages.of(counts);
        List<Option> optionResults = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) {
            Choice option = options.get(i);
            optionResults.add(new Option(option.getId(), option.getLabel(), percents.get(i),
                    option.getId().equals(myChoiceId)));
        }
        return new Result(counts.stream().mapToLong(Long::longValue).sum(), optionResults);
    }

    /** 지나온 장면: 시작 장면 → (자동 진행 장면) → 고른 선택지의 도착 장면 … → 현재 장면 */
    private List<String> path(PlaySession session) {
        List<String> path = new ArrayList<>();
        path.add(session.getEpisode().getStartScene().getCode());
        for (ChoiceLog log : choiceLogRepository.findPath(session.getId())) {
            addIfNotLast(path, log.getChoice().getFromScene().getCode());
            addIfNotLast(path, log.getChoice().getToScene().getCode());
        }
        addIfNotLast(path, session.getCurrentScene().getCode());
        return path;
    }

    private static void addIfNotLast(List<String> path, String code) {
        if (!path.getLast().equals(code)) {
            path.add(code);
        }
    }

    private PlayResponse toPlayResponse(PlaySession session) {
        return new PlayResponse(session.getId(), PlayEpisode.from(session.getEpisode()),
                sceneAssembler.toResponse(session, session.getCurrentScene()), progress(session));
    }

    private Progress progress(PlaySession session) {
        return new Progress(choiceLogRepository.countBySessionId(session.getId()),
                session.getEpisode().getChoiceCount());
    }
}
