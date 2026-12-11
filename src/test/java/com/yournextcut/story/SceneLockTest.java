package com.yournextcut.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.api.Test;

class SceneLockTest {

    @Test
    void 숫자_자물쇠는_공백을_무시하고_숫자_외_글자가_있으면_오답() {
        SceneLock lock = lock(AnswerType.DIGITS, "7211");
        assertThat(lock.matches("7211")).isTrue();
        assertThat(lock.matches(" 72 11 ")).isTrue();
        assertThat(lock.matches("1127")).isFalse();
        assertThat(lock.matches("7211a")).isFalse();
        assertThat(lock.matches("")).isFalse();
        assertThat(lock.answerLength()).isEqualTo(4);
    }

    @Test
    void 글자_자물쇠는_띄어쓰기_대소문자_한글_조합_방식이_달라도_같은_답() {
        SceneLock lock = lock(AnswerType.TEXT, "밤부엉이");
        assertThat(lock.matches("밤 부엉이")).isTrue();
        // 자모가 따로 오는 입력(NFD, 일부 맥·아이폰 붙여넣기)도 같은 글자로
        assertThat(lock.matches(Normalizer.normalize("밤부엉이", Normalizer.Form.NFD))).isTrue();
        assertThat(lock.matches("부부")).isFalse();
        assertThat(lock.answerLength()).isEqualTo(4);

        assertThat(lock(AnswerType.TEXT, "Owl").matches("owl")).isTrue();
    }

    private static SceneLock lock(AnswerType type, String answer) {
        return new SceneLock(type, answer, "안내", 40, 20, 18, 12, List.of("힌트"));
    }
}
