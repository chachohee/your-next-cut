package com.yournextcut.play;

import com.yournextcut.story.Episode;
import com.yournextcut.story.Scene;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 한 번의 플레이. 엔딩에 도달하면 finishedAt, endingScene이 채워짐 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaySession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visitor_id")
    private Visitor visitor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "episode_id")
    private Episode episode;

    private LocalDateTime startedAt;

    /** 선택 API에서 "현재 장면의 선택지인지" 바로 확인하려고 둠 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "current_scene_id")
    private Scene currentScene;

    private LocalDateTime finishedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ending_scene_id")
    private Scene endingScene;

    /** 다음 화 세션이 이어받은 앞 화 세션 (P-22). 1화·단편은 null, 앞 세션이 지워지면 DB가 null로 바꿈 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prev_session_id")
    private PlaySession prevSession;

    /** 같은 세션에 선택이 동시에 두 번 들어오면(더블 클릭) 두 번째를 실패시킴 → 409 CONCURRENT_CHOICE */
    @Version
    private int version;

    public PlaySession(Visitor visitor, Episode episode, Scene startScene, LocalDateTime startedAt) {
        this.visitor = visitor;
        this.episode = episode;
        this.currentScene = startScene;
        this.startedAt = startedAt;
    }

    /** 앞 화 결말을 이어받아 다음 화를 시작 (시작 장면은 episode_entry로 서버가 정함) */
    public PlaySession(Visitor visitor, Episode episode, Scene startScene, PlaySession prevSession,
                       LocalDateTime startedAt) {
        this(visitor, episode, startScene, startedAt);
        this.prevSession = prevSession;
    }

    /** 다음 장면으로 이동. 엔딩 장면이면 세션이 끝남 */
    public void moveTo(Scene next, LocalDateTime now) {
        this.currentScene = next;
        if (next.isEnding()) {
            finish(next, now);
        }
    }

    /** 엔딩 장면에 도달 */
    public void finish(Scene endingScene, LocalDateTime now) {
        this.currentScene = endingScene;
        this.endingScene = endingScene;
        this.finishedAt = now;
    }

    public boolean isFinished() {
        return finishedAt != null;
    }

    /** 프록시를 초기화하지 않고 FK 값으로만 비교 */
    public boolean isOwnedBy(UUID visitorId) {
        return visitor.getId().equals(visitorId);
    }
}
