package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AWS CLI v2 shaped JSON for CloudWatch Logs observability commands (Phase 6).
 */
@Service
public class AwsObservabilityCliService {

    private static final Instant INCIDENT_EPOCH = Instant.parse("2026-08-07T14:00:00Z");
    private static final String ACCOUNT = "123456789012";
    private static final String REGION = "us-east-1";

    private final CloudWatchAlarmService cloudWatchAlarmService;
    private final MetricTimeSeriesService metricTimeSeriesService;
    private final CloudWatchLogsService cloudWatchLogsService;

    public AwsObservabilityCliService(CloudWatchAlarmService cloudWatchAlarmService,
                                      MetricTimeSeriesService metricTimeSeriesService,
                                      CloudWatchLogsService cloudWatchLogsService) {
        this.cloudWatchAlarmService = cloudWatchAlarmService;
        this.metricTimeSeriesService = metricTimeSeriesService;
        this.cloudWatchLogsService = cloudWatchLogsService;
    }

    public String describeAlarms(GameStateService.SessionState session) {
        List<Map<String, Object>> alarms = cloudWatchAlarmService.evaluateAlarms(session);
        List<Map<String, Object>> metricAlarms = new ArrayList<>();
        for (Map<String, Object> a : alarms) {
            metricAlarms.add(toDescribeAlarmRow(a));
        }
        return AwsCliJsonWriter.write(Map.of("MetricAlarms", metricAlarms));
    }

    public String listMetrics(GameStateService.SessionState session, String namespaceFilter) {
        List<Map<String, Object>> metrics = new ArrayList<>();
        for (MetricCatalog.MetricDefinition def : MetricCatalog.forEngine(session.engineId)) {
            if (namespaceFilter != null && !namespaceFilter.isBlank()
                    && !def.namespace().equals(namespaceFilter)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("Namespace", def.namespace());
            row.put("MetricName", def.metricName());
            row.put("Dimensions", dimensionsList(def.dimensions()));
            metrics.add(row);
        }
        return AwsCliJsonWriter.write(Map.of("Metrics", metrics));
    }

    public String getMetricData(GameStateService.SessionState session, ParsedCommand cmd) {
        String namespace = awsFlag(cmd, "--namespace");
        String metricName = awsFlag(cmd, "--metric-name");
        if ((namespace == null || metricName == null) && awsFlag(cmd, "--metric-data-queries") != null) {
            ParsedMetricQuery parsed = parseMetricDataQueries(awsFlag(cmd, "--metric-data-queries"));
            namespace = parsed.namespace();
            metricName = parsed.metricName();
        }
        if (namespace == null || metricName == null) {
            return "aws cloudwatch get-metric-data: require --namespace and --metric-name "
                    + "(or --metric-data-queries JSON)";
        }
        int period = parseIntFlag(cmd, "--period", 60);
        int range = 15;
        String stat = awsFlag(cmd, "--stat") != null ? awsFlag(cmd, "--stat") : "Average";
        if (awsFlag(cmd, "--statistics") != null) {
            stat = awsFlag(cmd, "--statistics");
        }

        Map<String, Object> data = metricTimeSeriesService.getMetricData(
                session, namespace, metricName, period >= 300 ? 5 : 1, range, stat);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> results = (List<Map<String, Object>>) data.get("MetricDataResults");
        if (results == null || results.isEmpty()) {
            return AwsCliJsonWriter.write(Map.of("MetricDataResults", List.of(), "Messages", List.of()));
        }
        Map<String, Object> row = results.get(0);
        List<String> hhmm = (List<String>) row.get("Timestamps");
        List<Number> values = (List<Number>) row.get("Values");
        List<String> isoTs = isoTimestamps(hhmm);

        Map<String, Object> cliRow = new LinkedHashMap<>();
        cliRow.put("Id", row.getOrDefault("Id", "m1"));
        cliRow.put("Label", row.getOrDefault("Label", metricName));
        cliRow.put("Timestamps", isoTs);
        cliRow.put("Values", values != null ? values : List.of());
        cliRow.put("StatusCode", row.getOrDefault("StatusCode", "Complete"));

        return AwsCliJsonWriter.write(Map.of(
                "MetricDataResults", List.of(cliRow),
                "Messages", List.of()));
    }

    public String describeLogGroups(GameStateService.SessionState session) {
        Map<String, Object> groups = cloudWatchLogsService.listGroups(session);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> source = (List<Map<String, Object>>) groups.get("logGroups");
        List<Map<String, Object>> logGroups = new ArrayList<>();
        for (Map<String, Object> g : source) {
            String name = (String) g.get("logGroupName");
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("logGroupName", name);
            row.put("creationTime", INCIDENT_EPOCH.toEpochMilli());
            row.put("metricFilterCount", g.get("metricFilterCount"));
            row.put("storedBytes", g.get("storedBytes"));
            row.put("logGroupArn", "arn:aws:logs:" + REGION + ":" + ACCOUNT + ":log-group:" + name + ":*");
            logGroups.add(row);
        }
        return AwsCliJsonWriter.write(Map.of("logGroups", logGroups));
    }

    public String filterLogEvents(GameStateService.SessionState session, ParsedCommand cmd) {
        String logGroup = awsFlag(cmd, "--log-group-name");
        String logStream = awsFlag(cmd, "--log-stream-name");
        String filter = awsFlag(cmd, "--filter-pattern");
        int limit = parseIntFlag(cmd, "--limit", 100);
        Map<String, Object> events = cloudWatchLogsService.filterEvents(
                session, logGroup, logStream, filter, limit);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> source = (List<Map<String, Object>>) events.get("events");
        List<Map<String, Object>> cliEvents = new ArrayList<>();
        for (Map<String, Object> e : source) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("logStreamName", events.get("logStream"));
            row.put("timestamp", e.get("timestamp"));
            row.put("ingestionTime", e.get("ingestionTime"));
            row.put("message", e.get("message"));
            row.put("eventId", String.valueOf(e.get("eventId")));
            cliEvents.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("events", cliEvents);
        body.put("searchedLogStreams", events.get("searchedLogStreams"));
        body.put("nextToken", null);
        return AwsCliJsonWriter.write(body);
    }

    private Map<String, Object> toDescribeAlarmRow(Map<String, Object> a) {
        String name = (String) a.get("alarmName");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("AlarmName", name);
        row.put("AlarmArn", "arn:aws:cloudwatch:" + REGION + ":" + ACCOUNT + ":alarm:" + name);
        row.put("AlarmDescription", "CloudOps Lab simulated alarm");
        row.put("StateValue", a.get("state"));
        row.put("StateReason", a.get("stateReason"));
        row.put("StateUpdatedTimestamp", isoAtMinute(parseMinuteFromClock((String) a.get("stateUpdatedAt"))));
        row.put("MetricName", a.get("metricName"));
        row.put("Namespace", a.get("metricNamespace"));
        row.put("Statistic", "Maximum");
        row.put("Period", 60);
        row.put("EvaluationPeriods", a.get("evaluationPeriods"));
        row.put("Threshold", a.get("threshold"));
        row.put("ComparisonOperator", a.get("comparisonOperator"));
        row.put("Dimensions", dimensionsList(castDimensions(a.get("dimensions"))));
        return row;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> castDimensions(Object dims) {
        if (dims instanceof Map<?, ?> map) {
            Map<String, String> out = new LinkedHashMap<>();
            map.forEach((k, v) -> out.put(String.valueOf(k), String.valueOf(v)));
            return out;
        }
        return Map.of();
    }

    private static List<Map<String, String>> dimensionsList(Map<String, String> dims) {
        List<Map<String, String>> list = new ArrayList<>();
        if (dims == null) {
            return list;
        }
        for (Map.Entry<String, String> e : dims.entrySet()) {
            list.add(Map.of("Name", e.getKey(), "Value", e.getValue()));
        }
        return list;
    }

    private static List<String> isoTimestamps(List<String> hhmmLabels) {
        if (hhmmLabels == null || hhmmLabels.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>(hhmmLabels.size());
        for (String label : hhmmLabels) {
            out.add(isoAtMinute(parseMinuteFromClock(label)));
        }
        return out;
    }

    private static String isoAtMinute(int minute) {
        return INCIDENT_EPOCH.plusSeconds(minute * 60L).toString();
    }

    private static int parseMinuteFromClock(String clock) {
        if (clock == null || !clock.contains(":")) {
            return 0;
        }
        String[] parts = clock.split(":");
        try {
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim());
            return h * 60 + m - 14 * 60;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static ParsedMetricQuery parseMetricDataQueries(String json) {
        if (json == null) {
            return new ParsedMetricQuery(null, null);
        }
        String ns = extractJsonField(json, "Namespace");
        String metric = extractJsonField(json, "MetricName");
        return new ParsedMetricQuery(ns, metric);
    }

    private static String extractJsonField(String json, String field) {
        String needle = "\"" + field + "\":\"";
        int idx = json.indexOf(needle);
        if (idx < 0) {
            return null;
        }
        int start = idx + needle.length();
        int end = json.indexOf('"', start);
        if (end < 0) {
            return null;
        }
        return json.substring(start, end);
    }

    public static String awsFlag(ParsedCommand cmd, String flag) {
        List<String> tail = cmd.awsTail();
        for (int i = 0; i < tail.size() - 1; i++) {
            if (tail.get(i).equals(flag)) {
                String value = tail.get(i + 1);
                if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
                    return value.substring(1, value.length() - 1);
                }
                return value;
            }
        }
        return null;
    }

    private static int parseIntFlag(ParsedCommand cmd, String flag, int fallback) {
        String raw = awsFlag(cmd, flag);
        if (raw == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private record ParsedMetricQuery(String namespace, String metricName) {
    }
}
