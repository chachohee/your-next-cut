package com.yournextcut.stat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * 비율을 정수 %로 바꿀 때 합이 항상 100이 되게 함 (최대 나머지 방식).
 * 그냥 반올림하면 50.5% / 49.5% → 51 + 50 = 101%처럼 합이 어긋남
 */
public final class Percentages {

    private Percentages() {
    }

    public static List<Integer> of(List<Long> counts) {
        long total = counts.stream().mapToLong(Long::longValue).sum();
        if (total == 0) {
            return counts.stream().map(c -> 0).toList();
        }
        List<Integer> floors = new ArrayList<>();
        int remaining = 100;
        for (long count : counts) {
            int floor = (int) (count * 100 / total);
            floors.add(floor);
            remaining -= floor;
        }
        // 버린 소수점이 큰 순서대로 1%씩 나눠 줌
        List<Integer> byRemainder = IntStream.range(0, counts.size()).boxed()
                .sorted(Comparator.comparingLong((Integer i) -> counts.get(i) * 100 % total).reversed())
                .toList();
        for (int i = 0; i < remaining; i++) {
            int index = byRemainder.get(i);
            floors.set(index, floors.get(index) + 1);
        }
        return floors;
    }

    public static int of(long count, long total) {
        return total == 0 ? 0 : (int) Math.round(count * 100.0 / total);
    }
}
