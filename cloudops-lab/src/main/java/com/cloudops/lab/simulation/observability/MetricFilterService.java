package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Metric filters on log groups — nginx access 5xx → {@code Application5xxCount}.
 */
@Service
public class MetricFilterService {

    private static final Pattern NGINX_STATUS =
            Pattern.compile("\"\\s+(\\d{3})\\s+\\d+\\s*$");

    private final CloudWatchLogsService cloudWatchLogsService;

    public MetricFilterService(CloudWatchLogsService cloudWatchLogsService) {
        this.cloudWatchLogsService = cloudWatchLogsService;
    }

    public void ensureDefaults(GameStateService.SessionState session) {
        cloudWatchLogsService.ensureInitialized(session);
    }

    public int count5xxUpToMinute(GameStateService.SessionState session, int minute) {
        ensureDefaults(session);
        long endMs = LogsInsightsQueryEngine.eventTime(Math.max(0, minute));
        return count5xxInWindow(session, 0, endMs);
    }

    public int current5xxCount(GameStateService.SessionState session) {
        return count5xxUpToMinute(session, session.simulationMinute);
    }

    public int peak5xxCount(GameStateService.SessionState session) {
        ensureDefaults(session);
        return count5xxInWindow(session, 0, Long.MAX_VALUE);
    }

    public void enrichMetrics(GameStateService.SessionState session, Map<String, Object> metrics) {
        metrics.put("application5xxCount", current5xxCount(session));
    }

    public Map<String, Object> listMetricFilters(GameStateService.SessionState session) {
        ensureDefaults(session);
        List<Map<String, Object>> filters = new ArrayList<>();
        filters.add(filterDef(
                LogSeedLibrary.GROUP_NGINX_ACCESS,
                "nginx-5xx-filter",
                "{ $.status = 5* }",
                "CloudOps/Application",
                "Application5xxCount",
                current5xxCount(session)));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("metricFilters", filters);
        return body;
    }

    public static int filterCountForGroup(String logGroup) {
        if (LogSeedLibrary.GROUP_NGINX_ACCESS.equals(logGroup)) {
            return 1;
        }
        return 0;
    }

    private int count5xxInWindow(GameStateService.SessionState session, long startMs, long endMs) {
        Map<String, List<LogEventRecord>> streams =
                session.logStore.get(LogSeedLibrary.GROUP_NGINX_ACCESS);
        if (streams == null) {
            return 0;
        }
        int count = 0;
        for (List<LogEventRecord> events : streams.values()) {
            for (LogEventRecord e : events) {
                if (e.timestamp() < startMs || e.timestamp() > endMs) {
                    continue;
                }
                Integer status = parseNginxStatus(e.message());
                if (status != null && status >= 500 && status < 600) {
                    count++;
                }
            }
        }
        return count;
    }

    static Integer parseNginxStatus(String message) {
        Matcher m = NGINX_STATUS.matcher(message.trim());
        if (m.find()) {
            return Integer.parseInt(m.group(1));
        }
        return null;
    }

    private static Map<String, Object> filterDef(String logGroup,
                                                 String filterName,
                                                 String filterPattern,
                                                 String metricNamespace,
                                                 String metricName,
                                                 int currentValue) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("logGroupName", logGroup);
        row.put("filterName", filterName);
        row.put("filterPattern", filterPattern);
        row.put("metricNamespace", metricNamespace);
        row.put("metricName", metricName);
        row.put("metricValue", currentValue);
        return row;
    }
}
