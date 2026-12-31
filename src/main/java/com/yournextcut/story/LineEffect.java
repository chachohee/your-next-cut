package com.yournextcut.story;

/**
 * 대사 한 줄을 대사 카드 대신 보여줄 연출 (2026-12-31). 없으면(null) 보통 대사 카드.
 * 이름이 scene.dialogue JSON에 그대로 저장되므로 바꾸지 않음
 */
public enum LineEffect {
    /** 그림만. text는 화면에 보이지 않고 그림의 대체 텍스트로 씀 */
    CUT,
    /** 위에서 내려오는 메시지 알림. speaker = 보낸 사람 */
    ALERT,
    /** 그림 위 큰 글자 */
    STAMP,
    /** 제목 화면: 작품 제목 + text(부제) */
    TITLE,
    /** 검색창에 한 글자씩 입력 */
    SEARCH
}
