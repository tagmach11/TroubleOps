package com.cloudops.lab.simulation.observability;

import java.util.List;
import java.util.Map;

/** Async CloudWatch Logs Insights query job (session-scoped). */
public record InsightsQueryJob(
        String queryId,
        String status,
        String logGroup,
        String queryString,
        List<Map<String, Object>> results,
        long statisticsRecordsScanned,
        long statisticsRecordsMatched,
        long createdAtMillis
) {
}
