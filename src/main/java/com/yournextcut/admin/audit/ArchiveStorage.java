package com.yournextcut.admin.audit;

import java.nio.file.Path;

/** 이력 보관 파일을 올릴 곳. 테스트는 메모리에 담는 가짜로 바꿔 끼움 */
public interface ArchiveStorage {

    boolean isAvailable();

    /** 같은 key면 덮어씀 */
    void upload(String key, Path file);
}
