package com.yournextcut.story.admin;

import com.yournextcut.story.Episode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 공개 전 그래프 검증 (api.md 4.2, T-04). 쿼리 3번: 장면 정보, 도달 가능한 장면(재귀 CTE), 경로 요약(재귀 CTE)
 *
 * <p>간선은 두 종류: 선택지(choice, 선택 1회로 셈)와 자동 진행(scene.next_scene_id, 선택으로 세지 않음)
 */
@Component
@RequiredArgsConstructor
public class GraphValidator {

    /** 선택지와 자동 진행을 하나의 간선 목록으로 */
    private static final String EDGES = """
            edges (from_id, to_id, is_choice) AS (
                SELECT c.from_scene_id, c.to_scene_id, 1
                FROM choice c JOIN scene s ON s.id = c.from_scene_id
                WHERE s.episode_id = :episodeId
                UNION ALL
                SELECT s.id, s.next_scene_id, 0
                FROM scene s
                WHERE s.episode_id = :episodeId AND s.next_scene_id IS NOT NULL
            )""";

    private final NamedParameterJdbcTemplate jdbc;

    public ValidationResult validate(Episode episode) {
        Map<String, Object> params = Map.of("episodeId", episode.getId());
        List<SceneRow> scenes = jdbc.query("""
                SELECT s.id, s.code, s.is_ending, s.media_key, s.next_scene_id, COUNT(c.id) AS choice_count
                FROM scene s LEFT JOIN choice c ON c.from_scene_id = s.id
                WHERE s.episode_id = :episodeId
                GROUP BY s.id, s.code, s.is_ending, s.media_key, s.next_scene_id
                ORDER BY s.id
                """, params, (rs, i) -> new SceneRow(rs.getLong("id"), rs.getString("code"), rs.getBoolean("is_ending"),
                rs.getString("media_key"), (Long) rs.getObject("next_scene_id"), rs.getInt("choice_count")));

        Long startId = episode.getStartScene() == null ? null : episode.getStartScene().getId();
        if (scenes.isEmpty() || startId == null) {
            String reason = scenes.isEmpty() ? "장면이 없음" : "시작 장면이 지정되지 않음";
            return ValidationResult.of(List.of(
                    Check.fail(Rule.ALL_REACHABLE, reason),
                    Check.fail(Rule.ALL_PATHS_END, reason),
                    Check.fail(Rule.CHOICE_COUNT_EQUAL, reason),
                    media(scenes)), 0, 0);
        }

        PathSummary paths = paths(params, startId, scenes.size());
        Check choiceCount = choiceCount(paths);
        int endingCount = (int) scenes.stream().filter(SceneRow::ending).count();
        return ValidationResult.of(
                List.of(reachable(params, startId, scenes), allPathsEnd(scenes, paths), choiceCount, media(scenes)),
                paths.minChoices() == null ? 0 : paths.minChoices(), endingCount);
    }

    /** 시작 장면에서 간선을 따라 갈 수 있는 장면. UNION(중복 제거)이라 순환이 있어도 끝남 */
    private Check reachable(Map<String, Object> params, Long startId, List<SceneRow> scenes) {
        Set<Long> reached = new HashSet<>(jdbc.queryForList("WITH RECURSIVE " + EDGES + """
                , reach (scene_id) AS (
                    SELECT :startId
                    UNION
                    SELECT e.to_id FROM reach r JOIN edges e ON e.from_id = r.scene_id
                )
                SELECT scene_id FROM reach
                """, with(params, "startId", startId), Long.class));
        List<String> unreachable = scenes.stream().filter(s -> !reached.contains(s.id())).map(SceneRow::code).toList();
        return unreachable.isEmpty()
                ? Check.pass(Rule.ALL_REACHABLE, "%d / %d 장면 도달 가능".formatted(scenes.size(), scenes.size()))
                : Check.fail(Rule.ALL_REACHABLE, "도달할 수 없는 장면: " + String.join(", ", unreachable));
    }

    /**
     * 시작 장면에서 갈 수 있는 모든 경로를 펼쳐 엔딩까지의 선택 횟수를 셈 (UNION ALL).
     * 순환이 없으면 경로 길이는 장면 수 - 1을 넘지 못하므로, 깊이가 장면 수에 닿으면 순환으로 보고 멈춤
     * (MySQL 재귀 깊이 제한 1000에 걸려 쿼리가 실패하지 않게)
     */
    private PathSummary paths(Map<String, Object> params, Long startId, int sceneCount) {
        return jdbc.queryForObject("WITH RECURSIVE " + EDGES + """
                , paths (scene_id, choices, depth) AS (
                    SELECT :startId, 0, 0
                    UNION ALL
                    SELECT e.to_id, p.choices + e.is_choice, p.depth + 1
                    FROM paths p JOIN edges e ON e.from_id = p.scene_id
                    WHERE p.depth < :limit
                )
                SELECT COALESCE(SUM(s.is_ending), 0) AS path_count,
                       MIN(CASE WHEN s.is_ending THEN p.choices END) AS min_choices,
                       MAX(CASE WHEN s.is_ending THEN p.choices END) AS max_choices,
                       MAX(p.depth) AS max_depth
                FROM paths p JOIN scene s ON s.id = p.scene_id
                """, with(with(params, "startId", startId), "limit", sceneCount),
                (rs, i) -> new PathSummary(rs.getLong("path_count"), (Integer) intOrNull(rs.getObject("min_choices")),
                        (Integer) intOrNull(rs.getObject("max_choices")), rs.getInt("max_depth") >= sceneCount));
    }

    /** 막다른 장면·엔딩에서 나가는 간선·선택지와 자동 진행을 같이 가진 장면·순환이 없어야 함 */
    private Check allPathsEnd(List<SceneRow> scenes, PathSummary paths) {
        List<String> problems = new ArrayList<>();
        addProblem(problems, "막다른 장면", scenes.stream()
                .filter(s -> !s.ending() && s.choiceCount() == 0 && s.nextSceneId() == null));
        addProblem(problems, "선택지와 자동 진행이 모두 있음", scenes.stream()
                .filter(s -> !s.ending() && s.choiceCount() > 0 && s.nextSceneId() != null));
        addProblem(problems, "엔딩인데 다음 장면이 있음", scenes.stream()
                .filter(s -> s.ending() && (s.choiceCount() > 0 || s.nextSceneId() != null)));
        if (paths.cycle()) {
            problems.add("순환이 있음");
        }
        return problems.isEmpty()
                ? Check.pass(Rule.ALL_PATHS_END, "경로 %d개, 순환 없음".formatted(paths.pathCount()))
                : Check.fail(Rule.ALL_PATHS_END, String.join(" / ", problems));
    }

    private Check choiceCount(PathSummary paths) {
        if (paths.cycle()) {
            return Check.fail(Rule.CHOICE_COUNT_EQUAL, "순환이 있어 셀 수 없음");
        }
        if (paths.minChoices() == null) {
            return Check.fail(Rule.CHOICE_COUNT_EQUAL, "엔딩에 닿는 경로가 없음");
        }
        String detail = "플레이어당 선택 min %d · max %d".formatted(paths.minChoices(), paths.maxChoices());
        return paths.minChoices().equals(paths.maxChoices())
                ? Check.pass(Rule.CHOICE_COUNT_EQUAL, detail)
                : Check.fail(Rule.CHOICE_COUNT_EQUAL, detail);
    }

    private Check media(List<SceneRow> scenes) {
        List<String> missing = scenes.stream().filter(s -> s.mediaKey() == null).map(SceneRow::code).toList();
        return missing.isEmpty()
                ? Check.pass(Rule.MEDIA_PRESENT, "모든 장면에 미디어 있음")
                : Check.fail(Rule.MEDIA_PRESENT, "미디어 없는 장면: " + String.join(", ", missing));
    }

    private static void addProblem(List<String> problems, String label, java.util.stream.Stream<SceneRow> rows) {
        String codes = rows.map(SceneRow::code).collect(Collectors.joining(", "));
        if (!codes.isEmpty()) {
            problems.add(label + " " + codes);
        }
    }

    private static Map<String, Object> with(Map<String, Object> params, String name, Object value) {
        Map<String, Object> copy = new java.util.HashMap<>(params);
        copy.put(name, value);
        return copy;
    }

    private static @Nullable Integer intOrNull(@Nullable Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    private record SceneRow(long id, String code, boolean ending, @Nullable String mediaKey,
                            @Nullable Long nextSceneId, int choiceCount) {
    }

    private record PathSummary(long pathCount, @Nullable Integer minChoices, @Nullable Integer maxChoices,
                               boolean cycle) {
    }

    public enum Rule {
        ALL_REACHABLE,
        ALL_PATHS_END,
        CHOICE_COUNT_EQUAL,
        MEDIA_PRESENT
    }

    public record Check(Rule rule, boolean passed, String detail) {

        static Check pass(Rule rule, String detail) {
            return new Check(rule, true, detail);
        }

        static Check fail(Rule rule, String detail) {
            return new Check(rule, false, detail);
        }
    }

    /** choiceCount·endingCount는 공개할 때 회차에 저장 (V3) */
    public record ValidationResult(boolean valid, List<Check> checks, int choiceCount, int endingCount) {

        static ValidationResult of(List<Check> checks, int choiceCount, int endingCount) {
            return new ValidationResult(checks.stream().allMatch(Check::passed), checks, choiceCount, endingCount);
        }
    }
}
