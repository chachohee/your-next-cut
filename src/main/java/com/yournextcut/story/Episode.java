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

    /**
     * 작품마다 1~FREE_EPISODE_COUNT화는 무료 (service-plan.md 8장, Notion P-13).
     * 모든 작품에 같은 규칙이라 컬럼 대신 상수 하나로 둠. 작품·회차마다 달라지면 컬럼으로 옮김
     */
    public static final int FREE_EPISODE_COUNT = 2;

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

    /** 플레이어당 선택 횟수. 공개할 때 그래프 검증 결과로 채움 (공개 후에는 구조가 바뀌지 않음) */
    private Integer choiceCount;

    /** 엔딩 수. 공개할 때 채움 */
    private Integer endingCount;

    @Enumerated(EnumType.STRING)
    private PublishStatus status;

    private LocalDateTime publishedAt;

    public Episode(Story story, int episodeNo, String title) {
        this.story = story;
        this.episodeNo = episodeNo;
        this.title = title;
        this.status = PublishStatus.DRAFT;
    }

    /** 무료 회차인지. 유료 회차는 구매한 사람만 볼 수 있음 (F-12) */
    public boolean isFree() {
        return episodeNo <= FREE_EPISODE_COUNT;
    }

    public void changeTitle(String title) {
        this.title = title;
    }

    public void changeStartScene(Scene startScene) {
        this.startScene = startScene;
    }

    /** 그래프 검증을 통과한 뒤 호출. 검증 결과의 선택 횟수·엔딩 수를 같이 저장 */
    public void publish(int choiceCount, int endingCount, LocalDateTime now) {
        this.choiceCount = choiceCount;
        this.endingCount = endingCount;
        this.status = PublishStatus.PUBLISHED;
        this.publishedAt = now;
    }
}
