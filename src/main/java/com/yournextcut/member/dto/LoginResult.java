package com.yournextcut.member.dto;

import java.io.Serializable;
import java.util.UUID;

/**
 * 로그인·가입 결과 (api.md 3.13·3.14). 프론트는 visitorId를 localStorage에 저장해 이후 X-Visitor-Id로 보냄.
 * 카카오·구글에서 돌아온 요청에서 만들어 세션에 잠깐 두므로 Serializable
 *
 * @param newMember      이번에 가입했으면 true
 * @param mergedSessions 이 기기에서 옮겨 온 플레이 세션 수 (안내 문구용)
 */
public record LoginResult(UUID visitorId, boolean newMember, int mergedSessions) implements Serializable {
}
