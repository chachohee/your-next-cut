package com.yournextcut.story;

/** 회차는 DRAFT → PUBLISHED. 작품은 공개 뒤 HIDDEN(비공개)으로 내렸다가 다시 PUBLISHED로 올릴 수 있음 */
public enum PublishStatus {
    DRAFT,
    PUBLISHED,
    /** 작품만 씀. 사용자 화면에서 빠지지만 회차·플레이 기록·엔딩 도감은 그대로 */
    HIDDEN
}
