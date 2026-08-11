package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CloudWatchLogsService {

    private static final Instant BASE = Instant.parse("2026-08-07T14:00:00Z");
    private static final DateTimeFormatter DISPLAY =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);

    public void ensureInitialized(GameStateService.SessionState session) {
        if (session.logsInitialized) {
            return;
        }
        session.logStore = LogSeedLibrary.seed(session.engineId, session.serverState, session.nextLogEventId);
        session.nextLogEventId = maxEventId(session.logStore) + 1;
        CatalogObservabilityOverlay.appendLogs(session);
        session.nextLogEventId = maxEventId(session.logStore) + 1;
        session.logsInitialized = true;
    }

    private static long maxEventId(Map<String, Map<String, List<LogEventRecord>>> store) {
        return store.values().stream()
                .flatMap(m -> m.values().stream())
                .flatMap(List::stream)
                .mapToLong(LogEventRecord::eventId)
                .max()
                .orElse(0L);
    }

    public Map<String, Object> listGroups(GameStateService.SessionState session) {
        ensureInitialized(session);
        List<Map<String, Object>> groups = new ArrayList<>();
        for (Map.Entry<String, Map<String, List<LogEventRecord>>> group : session.logStore.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("logGroupName", group.getKey());
            row.put("storedBytes", estimateBytes(group.getValue()));
            row.put("metricFilterCount", MetricFilterService.filterCountForGroup(group.getKey()));
            List<Map<String, Object>> streams = new ArrayList<>();
            for (Map.Entry<String, List<LogEventRecord>> stream : group.getValue().entrySet()) {
                List<LogEventRecord> events = stream.getValue();
                long lastTs = events.isEmpty() ? BASE.toEpochMilli() : events.get(events.size() - 1).timestamp();
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("logStreamName", stream.getKey());
                s.put("lastEventTimestamp", lastTs);
                s.put("storedBytes", events.stream().mapToInt(e -> e.message().length()).sum());
                streams.add(s);
            }
            row.put("logStreams", streams);
            groups.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("logGroups", groups);
        body.put("defaultGroup", LogSeedLibrary.GROUP_APP);
        body.put("defaultStream", LogSeedLibrary.STREAM_APP);
        return body;
    }

    public Map<String, Object> filterEvents(GameStateService.SessionState session,
                                            String logGroup,
                                            String logStream,
                                            String filterPattern,
                                            int limit) {
        ensureInitialized(session);
        String group = logGroup != null && !logGroup.isBlank() ? logGroup : LogSeedLibrary.GROUP_APP;
        Map<String, List<LogEventRecord>> streams = session.logStore.get(group);
        if (streams == null) {
            return Map.of("events", List.of(), "logGroup", group, "logStream", logStream != null ? logStream : "");
        }
        String stream = resolveStream(streams, logStream);
        List<LogEventRecord> source = streams.getOrDefault(stream, List.of());
        List<Map<String, Object>> events = source.stream()
                .filter(e -> matchesFilter(e.message(), filterPattern))
                .sorted(Comparator.comparingLong(LogEventRecord::timestamp))
                .limit(Math.max(1, Math.min(limit, 500)))
                .map(this::toEventMap)
                .collect(Collectors.toCollection(ArrayList::new));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("logGroup", group);
        body.put("logStream", stream);
        body.put("events", events);
        body.put("searchedLogStreams", List.of(stream));
        body.put("hasErrorEvents", events.stream().anyMatch(e -> {
            Object msg = e.get("message");
            return msg != null && msg.toString().contains("[ERROR]");
        }));
        return body;
    }

    public String legacyAppLogText(GameStateService.SessionState session) {
        ensureInitialized(session);
        return tailText(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP, 50);
    }

    public String tailForPath(GameStateService.SessionState session, String path, int lines) {
        ensureInitialized(session);
        if (path.contains("nginx") && path.contains("error")) {
            return tailText(session, LogSeedLibrary.GROUP_NGINX_ERROR, LogSeedLibrary.STREAM_NGINX_ERROR, lines);
        }
        if (path.contains("nginx") && path.contains("access")) {
            return tailText(session, LogSeedLibrary.GROUP_NGINX_ACCESS, LogSeedLibrary.STREAM_NGINX_ACCESS, lines);
        }
        if (path.contains("rds") || path.contains("mysql")) {
            if (session.logStore.containsKey(LogSeedLibrary.GROUP_RDS)) {
                return tailText(session, LogSeedLibrary.GROUP_RDS, LogSeedLibrary.STREAM_RDS, lines);
            }
        }
        return tailText(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP, lines);
    }

    public void onAfterCommand(GameStateService.SessionState session,
                               ParsedCommand parsed,
                               CommandResult result) {
        ensureInitialized(session);
        if (result.isStateChanged() && session.serverState.isResolved()) {
            appendRecoveryEvents(session);
        }
        String root = parsed.getRoot();
        if ("systemctl".equals(root)) {
            String args = parsed.joinedFrom(1).toLowerCase(Locale.ROOT);
            if (args.contains("restart") && args.contains("app")) {
                append(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP,
                        "[INFO]  " + nowLabel(session) + " Started app.service — Spring Boot on :8080");
            }
            if (args.contains("restart") && args.contains("nginx")) {
                append(session, LogSeedLibrary.GROUP_NGINX_ERROR, LogSeedLibrary.STREAM_NGINX_ERROR,
                        nowLabel(session) + " [notice] nginx reload complete");
            }
        }
        if ("truncate".equals(root)) {
            append(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP,
                    "[INFO]  " + nowLabel(session) + " Truncated /var/log/application.log — disk space reclaimed");
        }
        if ("config".equals(root) && parsed.joinedFrom(1).toLowerCase(Locale.ROOT).contains("set")) {
            append(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP,
                    "[INFO]  " + nowLabel(session) + " Configuration updated on disk (restart required)");
        }
    }

    private void appendRecoveryEvents(GameStateService.SessionState session) {
        append(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP,
                "[INFO]  " + nowLabel(session) + " Incident recovery verified — SLO restored");
        append(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP,
                "[INFO]  " + nowLabel(session) + " Health checks passing on all targets");
        append(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP,
                "[INFO]  " + nowLabel(session) + " Traffic normalized (CloudWatch OK)");
    }

    public void append(GameStateService.SessionState session, String group, String stream, String message) {
        ensureInitialized(session);
        long ts = eventTimestamp(session);
        LogEventRecord event = new LogEventRecord(session.nextLogEventId++, ts, ts + 50, message);
        session.logStore
                .computeIfAbsent(group, g -> new LinkedHashMap<>())
                .computeIfAbsent(stream, s -> new ArrayList<>())
                .add(event);
    }

    private String tailText(GameStateService.SessionState session, String group, String stream, int lines) {
        Map<String, List<LogEventRecord>> streams = session.logStore.get(group);
        if (streams == null) {
            return "";
        }
        List<LogEventRecord> events = streams.getOrDefault(stream, List.of());
        int from = Math.max(0, events.size() - Math.max(1, lines));
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < events.size(); i++) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(events.get(i).message());
        }
        return sb.toString();
    }

    private Map<String, Object> toEventMap(LogEventRecord e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventId", e.eventId());
        m.put("timestamp", e.timestamp());
        m.put("ingestionTime", e.ingestionTime());
        m.put("message", e.message());
        m.put("displayTime", DISPLAY.format(Instant.ofEpochMilli(e.timestamp())));
        return m;
    }

    private static String resolveStream(Map<String, List<LogEventRecord>> streams, String requested) {
        if (requested != null && !requested.isBlank() && streams.containsKey(requested)) {
            return requested;
        }
        return streams.keySet().iterator().next();
    }

    private static boolean matchesFilter(String message, String filterPattern) {
        if (filterPattern == null || filterPattern.isBlank()) {
            return true;
        }
        String f = filterPattern.trim().toLowerCase(Locale.ROOT);
        String msg = message.toLowerCase(Locale.ROOT);
        if (f.contains("*")) {
            String term = f.replace("*", "");
            return msg.contains(term);
        }
        return msg.contains(f);
    }

    private static long eventTimestamp(GameStateService.SessionState session) {
        return BASE.plusSeconds(session.simulationMinute * 60L).toEpochMilli();
    }

    private static String nowLabel(GameStateService.SessionState session) {
        return DISPLAY.format(Instant.ofEpochMilli(eventTimestamp(session)));
    }

    private static long countEvents(Map<String, Map<String, List<LogEventRecord>>> store) {
        return store.values().stream()
                .flatMap(m -> m.values().stream())
                .mapToLong(List::size)
                .sum();
    }

    private static long estimateBytes(Map<String, List<LogEventRecord>> streams) {
        return streams.values().stream()
                .flatMap(List::stream)
                .mapToLong(e -> e.message().length())
                .sum();
    }
}
