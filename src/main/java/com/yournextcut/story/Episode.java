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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Episode extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "story_id")
    private Story story;

    private int episodeNo;

    private String title;

    /** 회차를 먼저 만들고 장면을 추가한 뒤 지정하므로 NULL 허용. 공개 검증에서 필수로 확인 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "start_scene_id")
    private Scene startScene;

    @Enumerated(EnumType.STRING)
    private PublishStatus status;

    private LocalDateTime publishedAt;

    public Episode(Story story, int episodeNo, String title) {
        this.story = story;
        this.episodeNo = episodeNo;
        this.title = title;
        this.status = PublishStatus.DRAFT;
    }

    public void changeStartScene(Scene startScene) {
        this.startScene = startScene;
    }
}
