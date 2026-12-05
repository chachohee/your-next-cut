package com.yournextcut.play;

import com.yournextcut.story.Choice;
import jakarta.persistence.Entity;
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

/**
 * 선택 원본 로그. 추가만 하고 수정·삭제하지 않음.
 * 선택 비율(choice_stat)은 이 로그를 1분마다 직접 SQL로 집계하므로 choice_stat, stat_checkpoint는 엔티티를 두지 않음 (T-05)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChoiceLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id")
    private PlaySession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "choice_id")
    private Choice choice;

    private LocalDateTime createdAt;

    public ChoiceLog(PlaySession session, Choice choice, LocalDateTime createdAt) {
        this.session = session;
        this.choice = choice;
        this.createdAt = createdAt;
    }
}
