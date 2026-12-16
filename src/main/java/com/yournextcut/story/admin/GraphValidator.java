package com.yournextcut.story.admin;

import com.yournextcut.story.Episode;
import com.yournextcut.story.Hotspot;
import com.yournextcut.story.PublishStatus;
import com.yournextcut.story.SceneLock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * 공개 전 그래프 검증 (api.md 4.2, T-04). 쿼리 3번: 장면 정보, 도달 가능한 장면(재귀 CTE), 경로 요약(재귀 CTE).
 * 2화부터는 다음 화 연결 확인에 2~3번 더 (연결, 앞 화, 앞 화 결말)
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

    /** 휴대폰(약 9:19.5)에서 9:16 그림을 cover로 채우면 좌우가 약 9%씩 잘림. 아래 14%는 조사 모드 막대 */
    static final double SAFE_LEFT = 10;
    static final double SAFE_RIGHT = 90;
    static final double SAFE_BOTTOM = 86;

    private static final TypeReference<List<Hotspot>> HOTSPOTS = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public ValidationResult validate(Episode episode) {
        Map<String, Object> params = Map.of("episodeId", episode.getId());
        List<SceneRow> scenes = jdbc.query("""
                SELECT s.id, s.code, s.is_ending, s.media_key, s.next_scene_id, s.hotspots, s.scene_lock,
                       COUNT(c.id) AS choice_count
                FROM scene s LEFT JOIN choice c ON c.from_scene_id = s.id
                WHERE s.episode_id = :episodeId
                GROUP BY s.id  -- PK라 나머지 칸은 함수 종속 (JSON 칸으로 묶지 않음)
                ORDER BY s.id
                """, params, (rs, i) -> new SceneRow(rs.getLong("id"), rs.getString("code"), rs.getBoolean("is_ending"),
                rs.getString("media_key"), (Long) rs.getObject("next_scene_id"), rs.getInt("choice_count"),
                read(rs.getString("hotspots"), HOTSPOTS), read(rs.getString("scene_lock"), SceneLock.class)));

        // 2화부터는 앞 화 결말마다 연결된 시작 장면들에서 출발 (P-22). 연결이 없으면 회차의 시작 장면
        @Nullable EntryCheck entries = episode.getEpisodeNo() > 1 ? entries(episode) : null;
        Long startId = episode.getStartScene() == null ? null : episode.getStartScene().getId();
        List<Long> roots = entries != null && !entries.startSceneIds().isEmpty() ? entries.startSceneIds()
                : startId == null ? List.of() : List.of(startId);
        if (scenes.isEmpty() || roots.isEmpty()) {
            String reason = scenes.isEmpty() ? "장면이 없음" : "시작 장면이 지정되지 않음";
            return ValidationResult.of(withEntries(entries, withInvestigation(scenes, List.of(
                    Check.fail(Rule.ALL_REACHABLE, reason),
                    Check.fail(Rule.ALL_PATHS_END, reason),
                    Check.fail(Rule.CHOICE_COUNT_EQUAL, reason),
                    media(scenes)))), 0, 0);
        }

        Map<String, Object> rootParams = with(params, "roots", roots);
        PathSummary paths = paths(rootParams, scenes.size());
        Check choiceCount = choiceCount(paths);
        int endingCount = (int) scenes.stream().filter(SceneRow::ending).count();
        return ValidationResult.of(withEntries(entries, withInvestigation(scenes,
                List.of(reachable(rootParams, scenes), allPathsEnd(scenes, paths), choiceCount, media(scenes)))),
                paths.minChoices() == null ? 0 : paths.minChoices(), endingCount);
    }

    /**
     * 2화부터 (P-22): 앞 화가 공개돼 있고, 앞 화의 회차 결말마다 이 회차의 시작 장면이 연결돼 있어야 함.
     * 앞 화 결말이 하나도 없으면(모두 최종 엔딩) 이어질 수 없음 → 단편으로 끝난 작품에는 2화를 공개할 수 없음
     */
    private EntryCheck entries(Episode episode) {
        List<EntryRow> rows = jdbc.query("""
                SELECT prev_end_scene_id, start_scene_id FROM episode_entry WHERE episode_id = :episodeId
                ORDER BY id
                """, Map.of("episodeId", episode.getId()),
                (rs, i) -> new EntryRow(rs.getLong("prev_end_scene_id"), rs.getLong("start_scene_id")));
        List<Long> starts = rows.stream().map(EntryRow::startSceneId).distinct().toList();
        int prevNo = episode.getEpisodeNo() - 1;

        List<Map<String, Object>> prev = jdbc.queryForList("""
                SELECT id, status FROM episode WHERE story_id = :storyId AND episode_no = :episodeNo
                """, Map.of("storyId", episode.getStory().getId(), "episodeNo", prevNo));
        if (prev.isEmpty()) {
            return new EntryCheck(starts, Check.fail(Rule.ENTRIES_CONNECTED, "%d화가 없음".formatted(prevNo)));
        }
        if (!PublishStatus.PUBLISHED.name().equals(prev.getFirst().get("status"))) {
            return new EntryCheck(starts,
                    Check.fail(Rule.ENTRIES_CONNECTED, "%d화를 먼저 공개해야 함".formatted(prevNo)));
        }
        Map<Long, String> ends = new LinkedHashMap<>();
        jdbc.query("""
                SELECT id, code FROM scene
                WHERE episode_id = :prevId AND is_ending = TRUE AND is_episode_end = TRUE
                ORDER BY code
                """, Map.of("prevId", prev.getFirst().get("id")),
                (RowCallbackHandler) rs -> ends.put(rs.getLong("id"), rs.getString("code")));
        if (ends.isEmpty()) {
            return new EntryCheck(starts, Check.fail(Rule.ENTRIES_CONNECTED,
                    "%d화에 다음 화로 이어지는 회차 결말이 없음".formatted(prevNo)));
        }
        Set<Long> connected = rows.stream().map(EntryRow::prevEndSceneId).collect(Collectors.toSet());
        String missing = ends.entrySet().stream().filter(e -> !connected.contains(e.getKey()))
                .map(Map.Entry::getValue).collect(Collectors.joining(", "));
        long stale = connected.stream().filter(id -> !ends.containsKey(id)).count();
        if (!missing.isEmpty() || stale > 0) {
            List<String> problems = new ArrayList<>();
            if (!missing.isEmpty()) {
                problems.add("시작 장면이 연결되지 않은 %d화 결말: %s".formatted(prevNo, missing));
            }
            if (stale > 0) {
                problems.add("회차 결말이 아닌 장면에 걸린 연결 %d개".formatted(stale));
            }
            return new EntryCheck(starts, Check.fail(Rule.ENTRIES_CONNECTED, String.join(" / ", problems)));
        }
        return new EntryCheck(starts, Check.pass(Rule.ENTRIES_CONNECTED,
                "%d화 결말 %d개 모두 연결".formatted(prevNo, ends.size())));
    }

    private static List<Check> withEntries(@Nullable EntryCheck entries, List<Check> checks) {
        if (entries == null) {
            return checks;
        }
        List<Check> all = new ArrayList<>(checks);
        all.add(entries.check());
        return all;
    }

    /** 조사 장면(investigation.md 8장) 규칙은 단서·자물쇠가 있는 회차에만 붙임 → 다른 회차의 검증 패널은 그대로 */
    private static List<Check> withInvestigation(List<SceneRow> scenes, List<Check> checks) {
        if (scenes.stream().noneMatch(s -> s.lock() != null || !s.hotspots().isEmpty())) {
            return checks;
        }
        List<Check> all = new ArrayList<>(checks);
        all.add(lockHasNext(scenes));
        all.add(safeArea(scenes));
        all.add(lockHasHint(scenes));
        return all;
    }

    /** 자물쇠는 "막힌 자동 진행"이라 다음 장면이 있어야 하고, 선택지·엔딩 장면에는 붙일 수 없음 */
    private static Check lockHasNext(List<SceneRow> scenes) {
        String codes = scenes.stream()
                .filter(s -> s.lock() != null && (s.nextSceneId() == null || s.choiceCount() > 0 || s.ending()))
                .map(SceneRow::code).collect(Collectors.joining(", "));
        return codes.isEmpty()
                ? Check.pass(Rule.LOCK_HAS_NEXT, "자물쇠 장면 %d개 모두 다음 장면 있음"
                        .formatted(scenes.stream().filter(s -> s.lock() != null).count()))
                : Check.fail(Rule.LOCK_HAS_NEXT, "다음 장면이 없거나 선택지·엔딩에 붙은 자물쇠: " + codes);
    }

    private static Check safeArea(List<SceneRow> scenes) {
        List<String> outside = new ArrayList<>();
        for (SceneRow s : scenes) {
            s.hotspots().stream().filter(h -> !inSafeArea(h.x(), h.y(), h.width(), h.height()))
                    .forEach(h -> outside.add(s.code() + " " + h.label()));
            if (s.lock() != null && !inSafeArea(s.lock().x(), s.lock().y(), s.lock().width(), s.lock().height())) {
                outside.add(s.code() + " 자물쇠");
            }
        }
        return outside.isEmpty()
                ? Check.pass(Rule.HOTSPOT_IN_SAFE_AREA, "모든 영역이 안전 영역 안")
                : Check.fail(Rule.HOTSPOT_IN_SAFE_AREA, "휴대폰에서 잘리거나 막대에 가릴 수 있는 영역: "
                        + String.join(", ", outside));
    }

    static boolean inSafeArea(double x, double y, double width, double height) {
        return x >= SAFE_LEFT && x + width <= SAFE_RIGHT && y + height <= SAFE_BOTTOM;
    }

    /** 힌트가 없으면 막힌 사람이 그만둘 수밖에 없음 */
    private static Check lockHasHint(List<SceneRow> scenes) {
        String codes = scenes.stream()
                .filter(s -> s.lock() != null && (s.lock().hints() == null || s.lock().hints().isEmpty()))
                .map(SceneRow::code).collect(Collectors.joining(", "));
        return codes.isEmpty()
                ? Check.pass(Rule.LOCK_HAS_HINT, "모든 자물쇠에 힌트 있음")
                : Check.fail(Rule.LOCK_HAS_HINT, "힌트 없는 자물쇠: " + codes);
    }

    private <T> @Nullable T read(@Nullable String json, Class<T> type) {
        return json == null ? null : objectMapper.readValue(json, type);
    }

    private <T> @Nullable T read(@Nullable String json, TypeReference<T> type) {
        return json == null ? null : objectMapper.readValue(json, type);
    }

    /** 시작 장면(2화부터는 연결된 시작 장면들)에서 간선을 따라 갈 수 있는 장면. UNION(중복 제거)이라 순환이 있어도 끝남 */
    private Check reachable(Map<String, Object> params, List<SceneRow> scenes) {
        Set<Long> reached = new HashSet<>(jdbc.queryForList("WITH RECURSIVE " + EDGES + """
                , reach (scene_id) AS (
                    SELECT s.id FROM scene s WHERE s.id IN (:roots)
                    UNION
                    SELECT e.to_id FROM reach r JOIN edges e ON e.from_id = r.scene_id
                )
                SELECT scene_id FROM reach
                """, params, Long.class));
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
    private PathSummary paths(Map<String, Object> params, int sceneCount) {
        return jdbc.queryForObject("WITH RECURSIVE " + EDGES + """
                , paths (scene_id, choices, depth) AS (
                    SELECT s.id, 0, 0 FROM scene s WHERE s.id IN (:roots)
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
                """, with(params, "limit", sceneCount),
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
                            @Nullable Long nextSceneId, int choiceCount, @Nullable List<Hotspot> hotspots,
                            @Nullable SceneLock lock) {

        SceneRow {
            hotspots = hotspots == null ? List.of() : hotspots;
        }
    }

    private record EntryRow(long prevEndSceneId, long startSceneId) {
    }

    private record EntryCheck(List<Long> startSceneIds, Check check) {
    }

    private record PathSummary(long pathCount, @Nullable Integer minChoices, @Nullable Integer maxChoices,
                               boolean cycle) {
    }

    public enum Rule {
        ALL_REACHABLE,
        ALL_PATHS_END,
        CHOICE_COUNT_EQUAL,
        MEDIA_PRESENT,
        LOCK_HAS_NEXT,
        HOTSPOT_IN_SAFE_AREA,
        LOCK_HAS_HINT,
        ENTRIES_CONNECTED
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
