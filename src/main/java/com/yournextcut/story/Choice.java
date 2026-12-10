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

/** 스토리 그래프의 간선: fromScene에서 이 선택지를 고르면 toScene으로 감 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Choice extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_scene_id")
    private Scene fromScene;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_scene_id")
    private Scene toScene;

    /** 선택 버튼의 A/B 표시 (DB는 CHAR(1), Hibernate는 VARCHAR와 호환으로 봄) */
    private String choiceKey;

    private String label;

    private int sortOrder;

    public Choice(Scene fromScene, Scene toScene, String choiceKey, String label, int sortOrder) {
        this.fromScene = fromScene;
        this.toScene = toScene;
        this.choiceKey = choiceKey;
        this.label = label;
        this.sortOrder = sortOrder;
    }

    /** 문구: 공개 뒤에도 바꿀 수 있음 */
    public void changeLabel(String label) {
        this.label = label;
    }

    public void changeTarget(Scene toScene) {
        this.toScene = toScene;
    }

    /** 순서가 바뀌면 버튼 글자(A, B)도 순서대로 다시 매김 */
    public void reorder(String choiceKey, int sortOrder) {
        this.choiceKey = choiceKey;
        this.sortOrder = sortOrder;
    }
}
