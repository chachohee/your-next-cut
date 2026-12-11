package com.yournextcut.event;

public enum EventType {
    VISIT,
    START,
    CHOICE,
    ENDING,
    /** 조사 장면 자물쇠 시도 (payload: sceneId, correct). 입력한 답은 남기지 않음 */
    UNLOCK
}
