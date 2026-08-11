package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Limited CloudWatch Logs Insights subset: fields, filter, sort, limit, stats count() by …
 */
@Component
public class LogsInsightsQueryEngine {

    private static final Instant BASE = Instant.parse("2026-08-07T14:00:00Z");
    private static final Pattern LIKE_FILTER =
            Pattern.compile("@message\\s+like\\s+/([^/]+)/", Pattern.CASE_INSENSITIVE);
    private static final Pattern STATS_BY =
            Pattern.compile("stats\\s+count\\(\\)\\s+by\\s+(@\\w+)", Pattern.CASE_INSENSITIVE);

    private final CloudWatchLogsService cloudWatchLogsService;

    public LogsInsightsQueryEngine(CloudWatchLogsService cloudWatchLogsService) {
        this.cloudWatchLogsService = cloudWatchLogsService;
    }

    public Map<String, Object> execute(GameStateService.SessionState session,
                                       String logGroup,
                                       String queryString,
                                       Long startTimeMillis,
                                       Long endTimeMillis) {
        String group = logGroup != null && !logGroup.isBlank() ? logGroup : LogSeedLibrary.GROUP_APP;
        cloudWatchLogsService.ensureInitialized(session);
        long endMs = endTimeMillis != null ? endTimeMillis : eventTime(session.simulationMinute);
        long startMs = startTimeMillis != null ? startTimeMillis : endMs - 15 * 60_000L;

        List<LogEventRecord> source = collectEvents(session, group, startMs, endMs);
        long scanned = source.size();

        QueryPlan plan = parseQuery(queryString);
        List<Map<String, Object>> rows = applyPlan(plan, source);
        long matched = rows.stream()
                .filter(r -> !Boolean.TRUE.equals(r.get("_stats")))
                .count();
        if (plan.stats) {
            matched = rows.size();
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "Complete");
        body.put("logGroup", group);
        body.put("query", queryString);
        body.put("results", rows);
        body.put("statistics", Map.of(
                "recordsScanned", scanned,
                "recordsMatched", matched,
                "bytesScanned", source.stream().mapToInt(e -> e.message().length()).sum()));
        return body;
    }

    private List<LogEventRecord> collectEvents(GameStateService.SessionState session,
                                               String group,
                                               long startMs,
                                               long endMs) {
        Map<String, List<LogEventRecord>> streams = session.logStore.get(group);
        if (streams == null) {
            return List.of();
        }
        return streams.values().stream()
                .flatMap(List::stream)
                .filter(e -> e.timestamp() >= startMs && e.timestamp() <= endMs)
                .sorted(Comparator.comparingLong(LogEventRecord::timestamp))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private QueryPlan parseQuery(String queryString) {
        QueryPlan plan = new QueryPlan();
        if (queryString == null || queryString.isBlank()) {
            plan.fields = List.of("@timestamp", "@message");
            plan.limit = 100;
            return plan;
        }
        for (String part : queryString.split("\\s\\|\\s")) {
            String clause = part.trim();
            if (clause.isEmpty()) {
                continue;
            }
            String lower = clause.toLowerCase(Locale.ROOT);
            if (lower.startsWith("fields ")) {
                plan.fields = parseFields(clause.substring(7));
            } else if (lower.startsWith("filter ")) {
                Matcher m = LIKE_FILTER.matcher(clause);
                if (m.find()) {
                    plan.filterRegex = m.group(1);
                } else if (lower.contains("@message")) {
                    int idx = lower.indexOf("like");
                    if (idx > 0) {
                        plan.filterTerm = clause.substring(idx + 4).trim().replace("\"", "");
                    }
                }
            } else if (lower.startsWith("sort ")) {
                plan.sortDesc = lower.contains("desc");
                plan.sortField = lower.contains("@timestamp") ? "@timestamp" : "@message";
            } else if (lower.startsWith("limit ")) {
                plan.limit = parseIntSafe(clause.substring(6).trim(), 100);
            } else if (lower.startsWith("stats ")) {
                Matcher m = STATS_BY.matcher(clause);
                if (m.find()) {
                    plan.stats = true;
                    plan.statsBy = m.group(1);
                }
            }
        }
        if (plan.fields.isEmpty()) {
            plan.fields = plan.stats ? List.of(plan.statsBy, "count") : List.of("@timestamp", "@message");
        }
        if (plan.limit <= 0) {
            plan.limit = 100;
        }
        return plan;
    }

    private List<Map<String, Object>> applyPlan(QueryPlan plan, List<LogEventRecord> source) {
        List<LogEventRecord> working = new ArrayList<>(source);
        if (plan.filterRegex != null) {
            Pattern p = Pattern.compile(plan.filterRegex, Pattern.CASE_INSENSITIVE);
            working.removeIf(e -> !p.matcher(e.message()).find());
        } else if (plan.filterTerm != null && !plan.filterTerm.isBlank()) {
            String term = plan.filterTerm.toLowerCase(Locale.ROOT);
            working.removeIf(e -> !e.message().toLowerCase(Locale.ROOT).contains(term));
        }

        if (plan.stats) {
            Map<String, Long> counts = new LinkedHashMap<>();
            for (LogEventRecord e : working) {
                String key = "@message".equals(plan.statsBy) ? e.message() : fieldValue(plan.statsBy, e);
                counts.merge(key, 1L, Long::sum);
            }
            return counts.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .limit(plan.limit)
                    .map(entry -> {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put(plan.statsBy, entry.getKey());
                        row.put("count", entry.getValue());
                        row.put("_stats", true);
                        return row;
                    })
                    .collect(Collectors.toCollection(ArrayList::new));
        }

        Comparator<LogEventRecord> cmp = "@message".equals(plan.sortField)
                ? Comparator.comparing(LogEventRecord::message)
                : Comparator.comparingLong(LogEventRecord::timestamp);
        if (plan.sortDesc) {
            cmp = cmp.reversed();
        }
        working.sort(cmp);

        return working.stream()
                .limit(plan.limit)
                .map(e -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (String field : plan.fields) {
                        row.put(field, fieldValue(field, e));
                    }
                    if (row.isEmpty()) {
                        row.put("@timestamp", e.timestamp());
                        row.put("@message", e.message());
                    }
                    return row;
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static String fieldValue(String field, LogEventRecord e) {
        if ("@timestamp".equals(field)) {
            return Instant.ofEpochMilli(e.timestamp()).toString();
        }
        if ("@message".equals(field)) {
            return e.message();
        }
        if ("@logStream".equals(field)) {
            return "";
        }
        return e.message();
    }

    private static List<String> parseFields(String raw) {
        List<String> out = new ArrayList<>();
        for (String token : raw.split(",")) {
            String t = token.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    private static int parseIntSafe(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static long eventTime(int simulationMinute) {
        return BASE.plusSeconds(simulationMinute * 60L).toEpochMilli();
    }

    private static final class QueryPlan {
        List<String> fields = List.of();
        String filterRegex;
        String filterTerm;
        boolean sortDesc = true;
        String sortField = "@timestamp";
        int limit = 100;
        boolean stats;
        String statsBy = "@message";
    }
}
