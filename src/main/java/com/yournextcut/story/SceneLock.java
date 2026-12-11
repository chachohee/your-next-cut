package com.yournextcut.story;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * 조사 장면의 자물쇠. 맞히면 장면의 next_scene으로 넘어감 (자물쇠가 걸린 자동 진행).
 * answer는 서버에서만 비교하고 사용자 응답에 넣지 않음
 */
public record SceneLock(AnswerType answerType, String answer, String prompt,
                        double x, double y, double width, double height, List<String> hints) {

    public boolean matches(String input) {
        String given = normalize(input);
        if (answerType == AnswerType.DIGITS && !given.chars().allMatch(Character::isDigit)) {
            return false;
        }
        return !given.isEmpty() && given.equals(normalize(answer));
    }

    /** 입력 칸 수 */
    public int answerLength() {
        String normalized = normalize(answer);
        return normalized.codePointCount(0, normalized.length());
    }

    /** 공백 제거, 유니코드 NFC(한글 자모가 따로 와도 같은 글자로), 영문 소문자 */
    public static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
