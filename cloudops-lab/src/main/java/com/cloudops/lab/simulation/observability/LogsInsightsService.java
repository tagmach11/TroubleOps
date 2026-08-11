package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LogsInsightsService {

    private final LogsInsightsQueryEngine queryEngine;
    private final CloudWatchLogsService cloudWatchLogsService;

    public LogsInsightsService(LogsInsightsQueryEngine queryEngine,
                               CloudWatchLogsService cloudWatchLogsService) {
        this.queryEngine = queryEngine;
        this.cloudWatchLogsService = cloudWatchLogsService;
    }

    public Map<String, Object> runQuery(GameStateService.SessionState session,
                                        String logGroup,
                                        String query,
                                        Long startTime,
                                        Long endTime) {
        cloudWatchLogsService.ensureInitialized(session);
        return queryEngine.execute(session, logGroup, query, startTime, endTime);
    }

    public Map<String, Object> startQuery(GameStateService.SessionState session,
                                          String logGroup,
                                          String query,
                                          Long startTime,
                                          Long endTime) {
        cloudWatchLogsService.ensureInitialized(session);
        if (session.insightQueries == null) {
            session.insightQueries = new LinkedHashMap<>();
        }
        String queryId = "query-" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> result = queryEngine.execute(session, logGroup, query, startTime, endTime);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("results");
        @SuppressWarnings("unchecked")
        Map<String, Object> stats = (Map<String, Object>) result.get("statistics");
        InsightsQueryJob job = new InsightsQueryJob(
                queryId,
                "Complete",
                logGroup,
                query,
                rows,
                num(stats, "recordsScanned"),
                num(stats, "recordsMatched"),
                System.currentTimeMillis());
        session.insightQueries.put(queryId, job);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("queryId", queryId);
        body.put("status", "Running");
        return body;
    }

    public Map<String, Object> getQueryResults(GameStateService.SessionState session, String queryId) {
        if (session.insightQueries == null) {
            return Map.of("status", "Failed", "error", "Unknown queryId: " + queryId);
        }
        InsightsQueryJob job = session.insightQueries.get(queryId);
        if (job == null) {
            return Map.of("status", "Failed", "error", "Unknown queryId: " + queryId);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("queryId", queryId);
        body.put("status", job.status());
        body.put("results", job.results());
        body.put("statistics", Map.of(
                "recordsScanned", job.statisticsRecordsScanned(),
                "recordsMatched", job.statisticsRecordsMatched()));
        return body;
    }

    private static long num(Map<String, Object> map, String key) {
        if (map == null) {
            return 0;
        }
        Object v = map.get(key);
        if (v instanceof Number n) {
            return n.longValue();
        }
        return 0;
    }
}
