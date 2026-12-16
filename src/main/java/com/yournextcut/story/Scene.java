package com.yournextcut.story;

import com.yournextcut.global.entity.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 스토리 그래프의 노드. 엔딩 정보도 엔딩 장면에만 값이 있어 별도 테이블 없이 여기에 둠 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Scene extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "episode_id")
    private Episode episode;

    /** 선택지 없이 자동으로 넘어갈 장면 (합류 등). 선택지가 있는 장면·엔딩 장면은 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "next_scene_id")
    private Scene nextScene;

    /** 화면·에디터에 표시하는 장면 번호 (S1, S2-A, E2) */
    private String code;

    private String summary;

    /** URL이 아니라 S3 key만 저장. 응답할 때 CloudFront 주소를 붙임 */
    private String mediaKey;

    @Enumerated(EnumType.STRING)
    private MediaType mediaType;

    /** 대사 여러 줄을 JSON 배열로 저장 */
    @JdbcTypeCode(SqlTypes.JSON)
    private List<DialogueLine> dialogue = new ArrayList<>();

    /** 조사 장면의 단서 영역 (investigation.md). 없으면 null */
    @JdbcTypeCode(SqlTypes.JSON)
    private List<Hotspot> hotspots;

    /** 조사 장면의 자물쇠. 있으면 정답을 맞혀야 next_scene으로 넘어감 */
    @JdbcTypeCode(SqlTypes.JSON)
    private SceneLock sceneLock;

    private boolean isEnding;

    private String endingTitle;

    private String endingHint;

    @Enumerated(EnumType.STRING)
    private EndingResult endingResult;

    private boolean isHiddenEnding;

    /** 회차 결말(다음 화에 계속, P-22). 엔딩 장면 중 이 값이 false면 최종 엔딩 → 엔딩 도감에는 최종 엔딩만 */
    private boolean isEpisodeEnd;

    public Scene(Episode episode, String code, List<DialogueLine> dialogue) {
        this.episode = episode;
        this.code = code;
        this.dialogue = new ArrayList<>(dialogue);
    }

    /** 문구: 공개 뒤에도 바꿀 수 있음 */
    public void changeText(String summary, List<DialogueLine> dialogue, String endingTitle, String endingHint) {
        this.summary = summary;
        this.dialogue = new ArrayList<>(dialogue);
        if (isEnding) {
            this.endingTitle = endingTitle;
            this.endingHint = endingHint;
        }
    }

    /** 미디어: 공개 뒤에도 바꿀 수 있음. 종류는 key의 확장자로 서버가 정함 */
    public void changeMedia(String mediaKey, MediaType mediaType) {
        this.mediaKey = mediaKey;
        this.mediaType = mediaType;
    }

    /** 단서·자물쇠 내용: 공개 뒤에도 바꿀 수 있음. 자물쇠를 붙이거나 떼는 것은 공개 전에만 (서비스에서 확인) */
    public void changeInvestigation(List<Hotspot> hotspots, SceneLock sceneLock) {
        this.hotspots = hotspots == null || hotspots.isEmpty() ? null : new ArrayList<>(hotspots);
        this.sceneLock = sceneLock;
    }

    public boolean isLocked() {
        return sceneLock != null;
    }

    public void changeCode(String code) {
        this.code = code;
    }

    public void unmarkEnding() {
        this.isEnding = false;
        this.endingTitle = null;
        this.endingHint = null;
        this.endingResult = null;
        this.isHiddenEnding = false;
        this.isEpisodeEnd = false;
    }

    public void changeNextScene(Scene nextScene) {
        this.nextScene = nextScene;
    }

    /** 최종 엔딩으로 표시 */
    public void markAsEnding(String endingTitle, String endingHint, EndingResult endingResult, boolean hidden) {
        markAsEnding(endingTitle, endingHint, endingResult, hidden, false);
    }

    /** episodeEnd: 회차 결말(다음 화에 계속)이면 true, 최종 엔딩이면 false */
    public void markAsEnding(String endingTitle, String endingHint, EndingResult endingResult, boolean hidden,
                             boolean episodeEnd) {
        this.isEnding = true;
        this.endingTitle = endingTitle;
        this.endingHint = endingHint;
        this.endingResult = endingResult;
        this.isHiddenEnding = hidden;
        this.isEpisodeEnd = episodeEnd;
    }
}
