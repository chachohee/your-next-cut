package com.yournextcut.genre;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 장르는 enum이 아니라 테이블: 관리자 화면에서 배포 없이 추가 (Notion P-11) */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Genre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;

    private String name;

    private int sortOrder;

    public Genre(String code, String name, int sortOrder) {
        this.code = code;
        this.name = name;
        this.sortOrder = sortOrder;
    }

    /** code는 바꾸지 않음: 사용자 API 필터(?genre=ROMANCE)와 프론트 테마가 code를 기준으로 함 */
    public void change(String name, int sortOrder) {
        this.name = name;
        this.sortOrder = sortOrder;
    }
}
