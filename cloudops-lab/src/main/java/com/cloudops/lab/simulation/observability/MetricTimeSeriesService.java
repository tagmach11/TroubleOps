package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.MonitoringService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Simulated CloudWatch GetMetricData — minute buckets tied to {@code simulationMinute}.
 */
@Service
public class MetricTimeSeriesService {

    private static final Instant INCIDENT_EPOCH = Instant.parse("2026-08-07T14:00:00Z");
    private static final DateTimeFormatter CLOCK_FMT =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC);
    private static final int DEPLOY_OFFSET_MINUTES = 5;
    private static final int RECOVERY_WINDOW_MINUTES = 5;
    private static final int MAX_POINTS = 180;

    private final MonitoringService monitoringService;
    private final MetricFilterService metricFilterService;

    public MetricTimeSeriesService(MonitoringService monitoringService,
                                   MetricFilterService metricFilterService) {
        this.monitoringService = monitoringService;
        this.metricFilterService = metricFilterService;
    }

    public Map<String, Object> buildObservabilitySnapshot(
            GameStateService.SessionState session,
            int periodMinutes,
            int rangeMinutes,
            String statistic) {

        int engineId = session.engineId;
        ServerState state = session.serverState;
        int simMinute = session.simulationMinute;
        int resolvedAt = session.resolvedAtSimulationMinute;

        Map<String, Object> current = monitoringService.computeMetrics(engineId, state);
        Map<String, Object> baseline = monitoringService.computeBaselineMetrics(engineId);
        Map<String, Object> incidentPeak = monitoringService.computeIncidentMetrics(engineId);
        enrichCustomMetrics(session, current, baseline, incidentPeak);

        int safePeriod = normalizePeriod(periodMinutes);
        int safeRange = normalizeRange(rangeMinutes);
        String stat = normalizeStatistic(statistic);

        List<Integer> minuteMarks = minuteMarks(simMinute, safeRange, safePeriod);
        Map<String, List<Number>> series = buildAllSeries(
                minuteMarks, simMinute, resolvedAt, state.isResolved(), baseline, incidentPeak, current, stat);

        Map<String, List<String>> seriesTimestamps = timestampLabels(minuteMarks);

        Map<String, Object> observability = new LinkedHashMap<>();
        observability.put("period", safePeriod);
        observability.put("range", safeRange);
        observability.put("statistic", stat);
        observability.put("simulationMinute", simMinute);
        observability.put("simulationClock", formatSimClock(simMinute));
        observability.put("catalog", catalogPayload(engineId));
        observability.put("timeRange", timeRangePayload(minuteMarks));

        Map<String, Object> body = new HashMap<>();
        body.put("metrics", current);
        body.put("series", series);
        body.put("seriesTimestamps", seriesTimestamps);
        body.put("observability", observability);
        return body;
    }

    public Map<String, Object> getMetricData(
            GameStateService.SessionState session,
            String namespace,
            String metricName,
            int periodMinutes,
            int rangeMinutes,
            String statistic) {

        MetricCatalog.MetricDefinition def = MetricCatalog.find(namespace, metricName);
        if (def == null) {
            return Map.of("error", "Unknown metric: " + namespace + "/" + metricName);
        }

        int engineId = session.engineId;
        ServerState state = session.serverState;
        int simMinute = session.simulationMinute;
        int resolvedAt = session.resolvedAtSimulationMinute;

        Map<String, Object> current = monitoringService.computeMetrics(engineId, state);
        Map<String, Object> baseline = monitoringService.computeBaselineMetrics(engineId);
        Map<String, Object> incidentPeak = monitoringService.computeIncidentMetrics(engineId);
        enrichCustomMetrics(session, current, baseline, incidentPeak);

        int safePeriod = normalizePeriod(periodMinutes);
        int safeRange = normalizeRange(rangeMinutes);
        String stat = normalizeStatistic(statistic);

        List<Integer> minuteMarks = minuteMarks(simMinute, safeRange, safePeriod);
        List<Number> values = buildSeriesForKey(
                def.internalKey(), minuteMarks, simMinute, resolvedAt, state.isResolved(),
                baseline, incidentPeak, current, stat);
        List<String> timestamps = timestampLabels(minuteMarks).get("default");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("Id", "m1");
        result.put("Label", def.metricName());
        result.put("Timestamps", timestamps);
        result.put("Values", values);
        result.put("StatusCode", "Complete");
        result.put("Namespace", namespace);
        result.put("MetricName", metricName);
        result.put("Dimensions", def.dimensions());
        result.put("Unit", def.unit());
        result.put("Period", safePeriod * 60);
        result.put("Statistic", stat);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("MetricDataResults", List.of(result));
        body.put("period", safePeriod);
        body.put("range", safeRange);
        body.put("statistic", stat);
        body.put("simulationMinute", simMinute);
        body.put("timeRange", timeRangePayload(minuteMarks));
        return body;
    }

    private Map<String, List<Number>> buildAllSeries(
            List<Integer> minuteMarks,
            int simMinute,
            int resolvedAt,
            boolean resolved,
            Map<String, Object> baseline,
            Map<String, Object> incidentPeak,
            Map<String, Object> current,
            String statistic) {

        Map<String, List<Number>> out = new LinkedHashMap<>();
        for (MetricCatalog.MetricDefinition def : MetricCatalog.all()) {
            out.put(def.internalKey(), buildSeriesForKey(
                    def.internalKey(), minuteMarks, simMinute, resolvedAt, resolved,
                    baseline, incidentPeak, current, statistic));
        }
        return out;
    }

    private List<Number> buildSeriesForKey(
            String key,
            List<Integer> minuteMarks,
            int simMinute,
            int resolvedAt,
            boolean resolved,
            Map<String, Object> baseline,
            Map<String, Object> incidentPeak,
            Map<String, Object> current,
            String statistic) {

        double base = num(baseline.get(key));
        double peak = num(incidentPeak.get(key));
        double now = num(current.get(key));
        double target = resolved ? peak : now;
        int deployAt = simMinute - DEPLOY_OFFSET_MINUTES;

        List<Number> points = new ArrayList<>(minuteMarks.size());
        for (int m : minuteMarks) {
            double severity = severityAt(m, simMinute, deployAt, resolvedAt, resolved);
            double raw = base + (target - base) * severity;
            if (resolved && m == simMinute) {
                raw = now;
            }
            if ("responseTimeMs".equals(key)) {
                raw = Math.max(0, raw);
            } else {
                raw = Math.max(0, Math.min("disk".equals(key) || "cpu".equals(key) || "memory".equals(key)
                        ? 100 : 10_000, raw));
            }
            points.add(applyStatistic(raw, statForKey(key, statistic)));
        }
        return points;
    }

    private static String statForKey(String key, String requested) {
        if ("http5xx".equals(key) || "networkIn".equals(key) || "networkOut".equals(key)
                || "application5xxCount".equals(key) || "requestCount".equals(key)
                || "natBytesOut".equals(key) || "natErrorPortAllocation".equals(key)) {
            return "Sum".equalsIgnoreCase(requested) ? "Sum" : "Sum";
        }
        return requested;
    }

    private static Number applyStatistic(double raw, String statistic) {
        return switch (statistic.toUpperCase(Locale.ROOT)) {
            case "MAXIMUM" -> (int) Math.ceil(raw);
            case "SUM" -> (int) Math.round(raw);
            default -> (int) Math.round(raw);
        };
    }

    static double severityAt(int minute, int simMinute, int deployAt, int resolvedAt, boolean resolved) {
        if (minute < deployAt) {
            return 0.0;
        }
        if (resolved && resolvedAt >= 0 && minute > resolvedAt) {
            int after = minute - resolvedAt;
            if (after >= RECOVERY_WINDOW_MINUTES) {
                return 0.0;
            }
            return 1.0 - (double) after / RECOVERY_WINDOW_MINUTES;
        }
        if (minute >= simMinute) {
            if (resolved && resolvedAt >= 0) {
                int after = simMinute - resolvedAt;
                if (after >= RECOVERY_WINDOW_MINUTES) {
                    return 0.0;
                }
                if (after > 0) {
                    return 1.0 - (double) after / RECOVERY_WINDOW_MINUTES;
                }
            }
            return 1.0;
        }
        if (simMinute <= deployAt) {
            return 1.0;
        }
        return (double) (minute - deployAt) / (simMinute - deployAt);
    }

    private void enrichCustomMetrics(GameStateService.SessionState session,
                                     Map<String, Object> current,
                                     Map<String, Object> baseline,
                                     Map<String, Object> incidentPeak) {
        int sim = session.simulationMinute;
        int deployAt = Math.max(0, sim - DEPLOY_OFFSET_MINUTES);
        int nowCount = metricFilterService.count5xxUpToMinute(session, sim);
        int baseCount = metricFilterService.count5xxUpToMinute(session, Math.max(0, deployAt - 1));
        int peakCount = metricFilterService.peak5xxCount(session);
        current.put("application5xxCount", nowCount);
        baseline.put("application5xxCount", baseCount);
        incidentPeak.put("application5xxCount", peakCount);
    }

    private List<Integer> minuteMarks(int simMinute, int rangeMinutes, int periodMinutes) {
        int start = simMinute - rangeMinutes + 1;
        List<Integer> marks = new ArrayList<>();
        for (int m = start; m <= simMinute; m += periodMinutes) {
            marks.add(m);
            if (marks.size() >= MAX_POINTS) {
                break;
            }
        }
        if (marks.isEmpty() || marks.get(marks.size() - 1) != simMinute) {
            if (marks.size() >= MAX_POINTS) {
                marks.set(marks.size() - 1, simMinute);
            } else {
                marks.add(simMinute);
            }
        }
        return marks;
    }

    private Map<String, List<String>> timestampLabels(List<Integer> minuteMarks) {
        List<String> labels = minuteMarks.stream()
                .map(this::formatSimClock)
                .toList();
        Map<String, List<String>> map = new HashMap<>();
        map.put("default", labels);
        for (MetricCatalog.MetricDefinition def : MetricCatalog.all()) {
            map.put(def.internalKey(), labels);
        }
        return map;
    }

    private Map<String, String> timeRangePayload(List<Integer> minuteMarks) {
        int start = minuteMarks.get(0);
        int end = minuteMarks.get(minuteMarks.size() - 1);
        Map<String, String> range = new LinkedHashMap<>();
        range.put("start", formatSimClock(start));
        range.put("end", formatSimClock(end));
        range.put("startIso", INCIDENT_EPOCH.plusSeconds(start * 60L).toString());
        range.put("endIso", INCIDENT_EPOCH.plusSeconds(end * 60L).toString());
        return range;
    }

    private List<Map<String, Object>> catalogPayload(int engineId) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (MetricCatalog.MetricDefinition def : MetricCatalog.forEngine(engineId)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("namespace", def.namespace());
            row.put("metricName", def.metricName());
            row.put("unit", def.unit());
            row.put("defaultStatistic", def.defaultStatistic());
            row.put("defaultPeriod", def.defaultPeriodSeconds());
            row.put("dimensions", def.dimensions());
            row.put("internalKey", def.internalKey());
            row.put("label", def.label());
            list.add(row);
        }
        return list;
    }

    private String formatSimClock(int simulationMinute) {
        return CLOCK_FMT.format(INCIDENT_EPOCH.plusSeconds(simulationMinute * 60L));
    }

    static int normalizePeriod(int periodMinutes) {
        if (periodMinutes <= 1) {
            return 1;
        }
        return 5;
    }

    static int normalizeRange(int rangeMinutes) {
        if (rangeMinutes <= 15) {
            return 15;
        }
        if (rangeMinutes <= 60) {
            return 60;
        }
        return 180;
    }

    static String normalizeStatistic(String statistic) {
        if (statistic == null || statistic.isBlank()) {
            return "Average";
        }
        return switch (statistic.toLowerCase(Locale.ROOT)) {
            case "sum" -> "Sum";
            case "maximum", "max" -> "Maximum";
            default -> "Average";
        };
    }

    private static double num(Object o) {
        if (o instanceof Number n) {
            return n.doubleValue();
        }
        return 0.0;
    }
}
