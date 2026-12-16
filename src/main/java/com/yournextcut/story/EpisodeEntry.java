package com.yournextcut.story;

import com.yournextcut.global.entity.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이어지는 회차 (Notion P-22): 앞 화의 회차 결말 → 다음 화의 시작 장면.
 * 결말 하나에 시작 장면 하나(UNIQUE prev_end_scene_id), 여러 결말이 같은 시작 장면을 가리켜도 됨
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EpisodeEntry extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 다음 화 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "episode_id")
    private Episode episode;

    /** 앞 화의 회차 결말 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prev_end_scene_id")
    private Scene prevEndScene;

    /** 그 결말로 왔을 때 다음 화가 시작할 장면 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "start_scene_id")
    private Scene startScene;

    public EpisodeEntry(Episode episode, Scene prevEndScene, Scene startScene) {
        this.episode = episode;
        this.prevEndScene = prevEndScene;
        this.startScene = startScene;
    }
}
