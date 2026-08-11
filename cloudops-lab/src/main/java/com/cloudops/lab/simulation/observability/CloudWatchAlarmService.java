package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.MonitoringService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CloudWatchAlarmService {

    private static final int HISTORY_CAP = 20;
    private static final Instant INCIDENT_EPOCH = Instant.parse("2026-08-07T14:00:00Z");
    private static final DateTimeFormatter CLOCK_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);

    private final MonitoringService monitoringService;
    private final MetricFilterService metricFilterService;

    public CloudWatchAlarmService(MonitoringService monitoringService,
                                  MetricFilterService metricFilterService) {
        this.monitoringService = monitoringService;
        this.metricFilterService = metricFilterService;
    }

    public Map<String, Object> buildAlarmSnapshot(GameStateService.SessionState session) {
        List<Map<String, Object>> alarms = evaluateAlarms(session);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("alarms", alarms);
        body.put("cloudWatchAlarm", bannerText(alarms));
        body.put("alarmHistory", List.copyOf(session.alarmHistory));
        body.put("alarmsInAlarm", countState(alarms, "ALARM"));
        body.put("alarmsInsufficient", countState(alarms, "INSUFFICIENT_DATA"));
        return body;
    }

    public List<Map<String, Object>> evaluateAlarms(GameStateService.SessionState session) {
        int engineId = session.engineId;
        ServerState state = session.serverState;
        Map<String, Object> metrics = monitoringService.computeMetrics(engineId, state);
        enrichMetrics(engineId, state, metrics, session);

        List<Map<String, Object>> evaluated = new ArrayList<>();
        for (AlarmCatalog.AlarmDefinition def : AlarmCatalog.forEngine(engineId)) {
            Map<String, Object> row = evaluateOne(def, metrics, session);
            evaluated.add(row);
            recordTransition(session, def.alarmName(), row);
        }
        return evaluated;
    }

    public String bannerText(List<Map<String, Object>> alarms) {
        if (alarms.isEmpty()) {
            return "OK — No alarms configured";
        }
        long firing = countState(alarms, "ALARM");
        long insufficient = countState(alarms, "INSUFFICIENT_DATA");
        if (firing == 0 && insufficient == 0) {
            return "OK — All alarms cleared";
        }
        if (firing > 0) {
            String primary = alarms.stream()
                    .filter(a -> "ALARM".equals(a.get("state")))
                    .map(a -> (String) a.get("alarmName"))
                    .findFirst()
                    .orElse("unknown");
            if (firing == 1) {
                return "ALARM — 1 alarm firing · " + primary;
            }
            return "ALARM — " + firing + " alarms firing · " + primary;
        }
        return "INSUFFICIENT_DATA — " + insufficient + " alarm(s) pending datapoints";
    }

    private Map<String, Object> evaluateOne(AlarmCatalog.AlarmDefinition def,
                                             Map<String, Object> metrics,
                                             GameStateService.SessionState session) {
        String state;
        String reason;
        double value = num(metrics.get(def.internalKey()));

        if (session.simulationMinute < def.minSimulationMinutes()) {
            state = "INSUFFICIENT_DATA";
            reason = "Insufficient data: need " + def.minSimulationMinutes()
                    + " minutes of metrics (currently T+" + session.simulationMinute + "m)";
        } else if (session.serverState.isResolved()) {
            state = "OK";
            reason = "Threshold not crossed: " + formatValue(def, value) + " " + opSymbol(def) + " "
                    + formatThreshold(def);
        } else if (breaches(def, value)) {
            state = "ALARM";
            reason = "Threshold crossed: " + formatValue(def, value) + " " + opSymbol(def) + " "
                    + formatThreshold(def) + " for " + def.datapointsToAlarm() + " datapoint(s)";
        } else {
            state = "OK";
            reason = "Threshold not crossed: " + formatValue(def, value) + " " + opSymbol(def) + " "
                    + formatThreshold(def);
        }

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("alarmName", def.alarmName());
        row.put("metricNamespace", def.metricNamespace());
        row.put("metricName", def.metricName());
        row.put("metricLabel", def.metricLabel());
        row.put("dimensions", def.dimensions());
        row.put("threshold", def.threshold());
        row.put("comparisonOperator", def.comparisonOperator().name());
        row.put("evaluationPeriods", def.evaluationPeriods());
        row.put("datapointsToAlarm", def.datapointsToAlarm());
        row.put("state", state);
        row.put("stateReason", reason);
        row.put("stateUpdatedAt", CLOCK_FMT.format(INCIDENT_EPOCH.plusSeconds(session.simulationMinute * 60L)));
        row.put("currentValue", value);
        row.put("internalKey", def.internalKey());
        row.put("primary", def.primary());
        return row;
    }

    private void enrichMetrics(int engineId, ServerState state, Map<String, Object> metrics,
                               GameStateService.SessionState session) {
        if (engineId == 10) {
            boolean healthy = state.isScenario10AlbHealthy();
            metrics.put("healthyHostCount", healthy ? 2 : 0);
            metrics.put("unhealthyHostCount", healthy ? 0 : 1);
        }
        metrics.putIfAbsent("healthyHostCount", 2);
        metrics.putIfAbsent("unhealthyHostCount", 0);
        metricFilterService.enrichMetrics(session, metrics);
    }

    private void recordTransition(GameStateService.SessionState session, String alarmName, Map<String, Object> row) {
        if (session.lastAlarmStates == null) {
            session.lastAlarmStates = new LinkedHashMap<>();
        }
        if (session.alarmHistory == null) {
            session.alarmHistory = new ArrayList<>();
        }
        String state = (String) row.get("state");
        String prev = session.lastAlarmStates.get(alarmName);
        if (prev != null && prev.equals(state)) {
            return;
        }
        if (prev == null) {
            session.lastAlarmStates.put(alarmName, state);
            return;
        }
        session.lastAlarmStates.put(alarmName, state);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("alarmName", alarmName);
        entry.put("from", prev != null ? prev : "—");
        entry.put("to", state);
        entry.put("at", row.get("stateUpdatedAt"));
        entry.put("reason", row.get("stateReason"));
        session.alarmHistory.add(entry);
        while (session.alarmHistory.size() > HISTORY_CAP) {
            session.alarmHistory.remove(0);
        }
    }

    private static boolean breaches(AlarmCatalog.AlarmDefinition def, double value) {
        return switch (def.comparisonOperator()) {
            case GreaterThanThreshold -> value > def.threshold();
            case GreaterThanOrEqualToThreshold -> value >= def.threshold();
            case LessThanThreshold -> value < def.threshold();
        };
    }

    private static long countState(List<Map<String, Object>> alarms, String state) {
        return alarms.stream().filter(a -> state.equals(a.get("state"))).count();
    }

    private static String opSymbol(AlarmCatalog.AlarmDefinition def) {
        return switch (def.comparisonOperator()) {
            case LessThanThreshold -> "<";
            default -> ">";
        };
    }

    private static String formatValue(AlarmCatalog.AlarmDefinition def, double value) {
        if ("responseTimeMs".equals(def.internalKey())) {
            return (int) value + "ms";
        }
        if ("disk".equals(def.internalKey()) || "cpu".equals(def.internalKey())) {
            return (int) value + "%";
        }
        return String.valueOf((int) value);
    }

    private static String formatThreshold(AlarmCatalog.AlarmDefinition def) {
        if ("responseTimeMs".equals(def.internalKey())) {
            return (int) def.threshold() + "ms";
        }
        if ("disk".equals(def.internalKey()) || "cpu".equals(def.internalKey())) {
            return (int) def.threshold() + "%";
        }
        return String.valueOf((int) def.threshold());
    }

    private static double num(Object o) {
        if (o instanceof Number n) {
            return n.doubleValue();
        }
        return 0.0;
    }
}
