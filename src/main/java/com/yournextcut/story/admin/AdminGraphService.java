package com.yournextcut.story.admin;

import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.global.media.MediaKeys;
import com.yournextcut.global.media.MediaUrlResolver;
import com.yournextcut.story.AnswerType;
import com.yournextcut.story.Choice;
import com.yournextcut.story.ChoiceRepository;
import com.yournextcut.story.DialogueLine;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeEntry;
import com.yournextcut.story.EpisodeEntryRepository;
import com.yournextcut.story.EpisodeRepository;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.Scene;
import com.yournextcut.story.SceneLock;
import com.yournextcut.story.SceneRepository;
import com.yournextcut.story.admin.dto.ChoiceOrderRequest;
import com.yournextcut.story.admin.dto.ChoiceRequest;
import com.yournextcut.story.admin.dto.DialogueRequest;
import com.yournextcut.story.admin.dto.EndingRequest;
import com.yournextcut.story.admin.dto.EpisodeEntriesRequest;
import com.yournextcut.story.admin.dto.EpisodeEntriesResponse;
import com.yournextcut.story.admin.dto.GraphResponse;
import com.yournextcut.story.admin.dto.InvestigationRequest;
import com.yournextcut.story.admin.dto.InvestigationRequest.HotspotRequest;
import com.yournextcut.story.admin.dto.SceneRequest;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 장면(노드)·선택지(간선) 편집 (api.md 4.1).
 *
 * <p>공개 후 수정 규칙(ERD): 공개된 회차는 문구만 바꿀 수 있고, 구조(장면·선택지 추가/삭제, 연결, 순서, 엔딩 여부)는 409.
 * 이미 쌓인 선택 기록·통계가 실제 그래프와 어긋나지 않게 하려는 규칙.
 *
 * <p>모든 편집은 회차 행을 잠그고 시작 (EpisodeRepository.findByIdForUpdate)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminGraphService {

    private final EpisodeRepository episodeRepository;
    private final SceneRepository sceneRepository;
    private final ChoiceRepository choiceRepository;
    private final EpisodeEntryRepository episodeEntryRepository;
    private final MediaUrlResolver mediaUrlResolver;

    /** 쿼리 3번: 회차, 장면, 선택지 */
    @Transactional(readOnly = true)
    public GraphResponse graph(Long episodeId) {
        Episode episode = episodeRepository.findWithStory(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));
        return GraphResponse.of(episode, sceneRepository.findByEpisodeIdOrderById(episodeId),
                choiceRepository.findByEpisodeId(episodeId), mediaUrlResolver::toUrl);
    }

    public void changeStartScene(Long episodeId, Long sceneId) {
        Episode episode = lockDraft(episodeId);
        episode.changeStartScene(sceneInEpisode(sceneId, episode));
    }

    // ---- 다음 화 시작 장면 연결 (P-22)

    /** 앞 화의 회차 결말과 지금 연결된 시작 장면. 쿼리 4번: 회차, 앞 화, 앞 화 결말, 연결 */
    @Transactional(readOnly = true)
    public EpisodeEntriesResponse entries(Long episodeId) {
        Episode episode = episodeRepository.findById(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));
        Episode prev = previousEpisode(episode);
        if (prev == null) {
            return new EpisodeEntriesResponse(null, List.of());
        }
        Map<Long, Long> startByEnd = episodeEntryRepository.findByEpisodeId(episodeId).stream()
                .collect(Collectors.toMap(e -> e.getPrevEndScene().getId(), e -> e.getStartScene().getId()));
        return new EpisodeEntriesResponse(EpisodeEntriesResponse.PrevEpisode.from(prev),
                sceneRepository.findEpisodeEnds(prev.getId()).stream()
                        .map(end -> new EpisodeEntriesResponse.EndingEntry(end.getId(), end.getCode(),
                                end.getEndingTitle(), startByEnd.get(end.getId())))
                        .toList());
    }

    /**
     * 연결을 통째로 바꿈. 공개 전 회차만. 앞 결말은 바로 앞 화의 회차 결말, 시작 장면은 이 회차의 장면만
     * (id만 바꿔 다른 작품의 장면을 잇지 못하게, security.md 2번)
     */
    public void replaceEntries(Long episodeId, EpisodeEntriesRequest request) {
        Episode episode = lockDraft(episodeId);
        Episode prev = previousEpisode(episode);
        if (prev == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "1화에는 앞 화가 없습니다.");
        }
        Map<Long, Scene> prevEnds = sceneRepository.findEpisodeEnds(prev.getId()).stream()
                .collect(Collectors.toMap(Scene::getId, Function.identity()));
        Set<Long> seen = new HashSet<>();
        List<EpisodeEntry> entries = request.entries().stream()
                .map(entry -> {
                    Scene prevEnd = prevEnds.get(entry.prevEndSceneId());
                    if (prevEnd == null) {
                        throw new BusinessException(ErrorCode.SCENE_NOT_IN_EPISODE, "앞 화의 회차 결말만 연결할 수 있습니다.");
                    }
                    if (!seen.add(prevEnd.getId())) {
                        throw new BusinessException(ErrorCode.INVALID_REQUEST, "결말 하나에는 시작 장면 하나만 연결합니다.");
                    }
                    return new EpisodeEntry(episode, prevEnd, sceneInEpisode(entry.startSceneId(), episode));
                })
                .toList();
        episodeEntryRepository.deleteByEpisodeId(episodeId);
        episodeEntryRepository.saveAll(entries);
    }

    private @Nullable Episode previousEpisode(Episode episode) {
        if (episode.getEpisodeNo() <= 1) {
            return null;
        }
        return episodeRepository.findByStoryIdAndEpisodeNo(episode.getStory().getId(), episode.getEpisodeNo() - 1)
                .orElse(null);
    }

    // ---- 장면

    public GraphResponse.SceneItem createScene(Long episodeId, SceneRequest request) {
        Episode episode = lockDraft(episodeId);
        requireUniqueCode(episode, request.code());
        Scene scene = new Scene(episode, request.code(), lines(request.dialogue()));
        applyStructure(scene, episode, request);
        applyText(scene, request);
        return GraphResponse.SceneItem.of(saveScene(scene), mediaUrlResolver::toUrl);
    }

    /**
     * 화면 값을 통째로 받음. 공개된 회차면 구조가 그대로인지 확인한 뒤 문구만 반영
     */
    public void updateScene(Long sceneId, SceneRequest request) {
        Scene scene = findScene(sceneId);
        Episode episode = lock(scene.getEpisode().getId());

        if (episode.getStatus() == PublishStatus.PUBLISHED) {
            if (structureChanged(scene, request)) {
                throw new BusinessException(ErrorCode.EPISODE_PUBLISHED);
            }
            applyText(scene, request);
            return;
        }
        if (!scene.getCode().equals(request.code())) {
            requireUniqueCode(episode, request.code());
            scene.changeCode(request.code());
        }
        applyStructure(scene, episode, request);
        applyText(scene, request);
        saveScene(scene);
    }

    /** 장면과 연결된 선택지·자동 진행·시작 장면 지정·다음 화 연결을 같이 정리하고 지움 */
    public void deleteScene(Long sceneId) {
        Scene scene = findScene(sceneId);
        Episode episode = lockDraft(scene.getEpisode().getId());

        List<Choice> connected = choiceRepository.findConnectedTo(sceneId);
        Set<Long> affectedFromScenes = connected.stream()
                .map(c -> c.getFromScene().getId())
                .filter(id -> !id.equals(sceneId))
                .collect(Collectors.toSet());
        choiceRepository.deleteAll(connected);
        sceneRepository.findByNextSceneId(sceneId).forEach(s -> s.changeNextScene(null));
        // 다음 화 연결: 이 장면이 앞 화 결말이면 연결을 지움 (시작 장면 쪽은 DB가 ON DELETE CASCADE)
        episodeEntryRepository.deleteByPrevEndSceneId(sceneId);
        if (episode.getStartScene() != null && episode.getStartScene().getId().equals(sceneId)) {
            episode.changeStartScene(null);
        }
        sceneRepository.delete(scene);
        affectedFromScenes.forEach(this::renumber);
    }

    /**
     * 조사 장면 저장 (api.md 4.1-1, investigation.md 7장). 단서·자물쇠 내용은 공개 뒤에도 바꿀 수 있지만,
     * 자물쇠를 붙이거나 떼면 "자동으로 넘어가던 장면이 막힘/풀림"이라 플레이 흐름이 바뀌어 공개 전에만
     */
    public void updateInvestigation(Long sceneId, InvestigationRequest request) {
        Scene scene = findScene(sceneId);
        Episode episode = lock(scene.getEpisode().getId());
        if (episode.getStatus() == PublishStatus.PUBLISHED && scene.isLocked() != (request.lock() != null)) {
            throw new BusinessException(ErrorCode.EPISODE_PUBLISHED);
        }
        request.hotspots().forEach(h -> requireInsideImage(h.x(), h.y(), h.width(), h.height(), h.label()));
        SceneLock lock = null;
        if (request.lock() != null) {
            lock = request.lock().toLock();
            requireInsideImage(lock.x(), lock.y(), lock.width(), lock.height(), "자물쇠");
            if (lock.answerType() == AnswerType.DIGITS && !SceneLock.normalize(lock.answer()).chars()
                    .allMatch(Character::isDigit)) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "숫자 자물쇠의 정답은 숫자만 쓸 수 있습니다.");
            }
            if (SceneLock.normalize(lock.answer()).isEmpty()) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "정답이 비어 있습니다.");
            }
        }
        scene.changeInvestigation(request.hotspots().stream().map(HotspotRequest::toHotspot).toList(), lock);
    }

    // ---- 선택지

    /** 버튼 글자는 다음 글자(A → B → C), 순서는 맨 뒤 */
    public GraphResponse.ChoiceItem createChoice(Long fromSceneId, ChoiceRequest request) {
        Scene from = findScene(fromSceneId);
        Episode episode = lockDraft(from.getEpisode().getId());
        Scene to = sceneInEpisode(request.toSceneId(), episode);

        int count = choiceRepository.findByFromSceneIdOrderBySortOrder(fromSceneId).size();
        if (count >= 26) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "선택지는 26개(A~Z)까지입니다.");
        }
        Choice choice = choiceRepository.save(new Choice(from, to, key(count), request.label(), count + 1));
        return GraphResponse.ChoiceItem.from(choice);
    }

    /** 문구는 언제나, 연결 대상은 공개 전에만 */
    public void updateChoice(Long choiceId, ChoiceRequest request) {
        Choice choice = choiceRepository.findWithFromScene(choiceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CHOICE_NOT_FOUND));
        Episode episode = lock(choice.getFromScene().getEpisode().getId());

        if (!choice.getToScene().getId().equals(request.toSceneId())) {
            requireDraft(episode);
            choice.changeTarget(sceneInEpisode(request.toSceneId(), episode));
        }
        choice.changeLabel(request.label());
    }

    public void deleteChoice(Long choiceId) {
        Choice choice = choiceRepository.findWithFromScene(choiceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CHOICE_NOT_FOUND));
        lockDraft(choice.getFromScene().getEpisode().getId());
        Long fromSceneId = choice.getFromScene().getId();
        choiceRepository.delete(choice);
        renumber(fromSceneId);
    }

    /** 장면의 선택지를 요청 순서대로. 빠지거나 다른 장면의 선택지가 섞이면 400 */
    public void reorderChoices(Long sceneId, ChoiceOrderRequest request) {
        Scene scene = findScene(sceneId);
        lockDraft(scene.getEpisode().getId());
        Map<Long, Choice> choices = choiceRepository.findByFromSceneIdOrderBySortOrder(sceneId).stream()
                .collect(Collectors.toMap(Choice::getId, Function.identity()));
        if (request.choiceIds().size() != choices.size() || !choices.keySet().equals(new HashSet<>(request.choiceIds()))) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "이 장면의 선택지 id를 빠짐없이 한 번씩 보내야 합니다.");
        }
        for (int i = 0; i < request.choiceIds().size(); i++) {
            choices.get(request.choiceIds().get(i)).reorder(key(i), i + 1);
        }
    }

    // ---- 내부

    private Episode lock(Long episodeId) {
        return episodeRepository.findByIdForUpdate(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));
    }

    private Episode lockDraft(Long episodeId) {
        Episode episode = lock(episodeId);
        requireDraft(episode);
        return episode;
    }

    private void requireDraft(Episode episode) {
        if (episode.getStatus() == PublishStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.EPISODE_PUBLISHED);
        }
    }

    private Scene findScene(Long sceneId) {
        return sceneRepository.findById(sceneId).orElseThrow(() -> new BusinessException(ErrorCode.SCENE_NOT_FOUND));
    }

    /** id만 바꿔 다른 회차(다른 작품)의 장면을 연결하지 못하게 (security.md 2번) */
    private Scene sceneInEpisode(Long sceneId, Episode episode) {
        Scene scene = findScene(sceneId);
        if (!scene.getEpisode().getId().equals(episode.getId())) {
            throw new BusinessException(ErrorCode.SCENE_NOT_IN_EPISODE);
        }
        return scene;
    }

    /** 영역이 그림 밖으로 나가지 않게. 안전 영역(휴대폰에서 잘리는 곳)은 저장은 막지 않고 공개 전 검증에서 알림 */
    private static void requireInsideImage(double x, double y, double width, double height, String label) {
        if (x + width > 100 || y + height > 100) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, label + " 영역이 그림 밖으로 나갑니다.");
        }
    }

    private void requireUniqueCode(Episode episode, String code) {
        if (sceneRepository.existsByEpisodeIdAndCode(episode.getId(), code)) {
            throw new BusinessException(ErrorCode.SCENE_CODE_DUPLICATE);
        }
    }

    /** 미리 확인했어도 동시에 같은 번호를 저장하면 UNIQUE(episode_id, code)가 막음 */
    private Scene saveScene(Scene scene) {
        try {
            return sceneRepository.saveAndFlush(scene);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.SCENE_CODE_DUPLICATE);
        }
    }

    private void applyStructure(Scene scene, Episode episode, SceneRequest request) {
        Scene next = request.nextSceneId() == null ? null : sceneInEpisode(request.nextSceneId(), episode);
        if (next != null && next == scene) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "자기 자신으로 넘어갈 수 없습니다.");
        }
        scene.changeNextScene(next);
        EndingRequest ending = request.ending();
        if (ending == null) {
            scene.unmarkEnding();
        } else {
            scene.markAsEnding(ending.title(), ending.hint(), ending.result(), ending.hidden(), ending.isEpisodeEnd());
        }
    }

    /** 문구와 미디어: 공개 뒤에도 바꿀 수 있는 것 */
    private void applyText(Scene scene, SceneRequest request) {
        EndingRequest ending = request.ending();
        scene.changeText(request.summary(), lines(request.dialogue()),
                ending == null ? null : ending.title(), ending == null ? null : ending.hint());
        scene.changeMedia(request.mediaKey(), MediaKeys.typeOf(request.mediaKey()));
    }

    private boolean structureChanged(Scene scene, SceneRequest request) {
        @Nullable Long currentNext = scene.getNextScene() == null ? null : scene.getNextScene().getId();
        EndingRequest ending = request.ending();
        return !scene.getCode().equals(request.code())
                || !Objects.equals(currentNext, request.nextSceneId())
                || scene.isEnding() != (ending != null)
                || (ending != null && (scene.getEndingResult() != ending.result()
                        || scene.isHiddenEnding() != ending.hidden()
                        || scene.isEpisodeEnd() != ending.isEpisodeEnd()));
    }

    /** 선택지를 지우거나 순서를 바꾼 뒤 A, B, C… 와 1, 2, 3…을 빈틈없이 다시 매김 */
    private void renumber(Long fromSceneId) {
        List<Choice> remaining = choiceRepository.findByFromSceneIdOrderBySortOrder(fromSceneId);
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).reorder(key(i), i + 1);
        }
    }

    private static String key(int index) {
        return String.valueOf((char) ('A' + index));
    }

    private static List<DialogueLine> lines(List<DialogueRequest> dialogue) {
        return dialogue.stream().map(DialogueRequest::toLine).toList();
    }
}
