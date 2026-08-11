package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CloudWatchDashboardService {

    public CloudWatchDashboardService() {
    }

    public Map<String, Object> buildDashboard(GameStateService.SessionState session,
                                              Map<String, Object> alarmSnap,
                                              Map<String, Object> metrics,
                                              Map<String, List<Number>> series) {
        int engineId = session.engineId;
        DashboardDefinitionRegistry.DashboardDefinition def = CatalogObservabilityOverlay.applyDashboard(
                session.scenarioId, DashboardDefinitionRegistry.forEngine(engineId));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> alarms = (List<Map<String, Object>>) alarmSnap.getOrDefault("alarms", List.of());

        List<Map<String, Object>> widgets = new ArrayList<>();
        for (DashboardDefinitionRegistry.DashboardWidget w : def.widgets()) {
            widgets.add(resolveWidget(w, metrics, series, alarms, session));
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("dashboardName", def.dashboardName());
        body.put("description", def.description());
        body.put("engineId", engineId);
        body.put("catalogScenarioId", session.scenarioId);
        body.put("widgets", widgets);
        return body;
    }

    private Map<String, Object> resolveWidget(DashboardDefinitionRegistry.DashboardWidget w,
                                              Map<String, Object> metrics,
                                              Map<String, List<Number>> series,
                                              List<Map<String, Object>> alarms,
                                              GameStateService.SessionState session) {
        Map<String, Object> row = new LinkedHashMap<>(w.toMap());
        switch (w.type()) {
            case "metric" -> {
                Object val = metrics.get(w.internalKey());
                row.put("currentValue", val != null ? val : 0);
                row.put("state", metricState(w.internalKey(), val));
                if (series != null && series.containsKey(w.internalKey())) {
                    row.put("sparkline", series.get(w.internalKey()));
                }
            }
            case "crossgraph" -> {
                List<Map<String, Object>> lines = new ArrayList<>();
                if (w.crossKeys() != null) {
                    for (String key : w.crossKeys()) {
                        Map<String, Object> line = new LinkedHashMap<>();
                        line.put("internalKey", key);
                        line.put("currentValue", metrics.get(key));
                        if (series != null) {
                            line.put("sparkline", series.get(key));
                        }
                        lines.add(line);
                    }
                }
                row.put("series", lines);
                row.put("state", crossState(metrics, w.crossKeys()));
            }
            case "alarm" -> {
                Map<String, Object> alarm = alarms.stream()
                        .filter(a -> w.alarmName().equals(a.get("alarmName")))
                        .findFirst()
                        .orElse(null);
                if (alarm != null) {
                    row.put("state", alarm.get("state"));
                    row.put("metricLabel", alarm.get("metricLabel"));
                    row.put("currentValue", alarm.get("currentValue"));
                    row.put("threshold", alarm.get("threshold"));
                } else {
                    row.put("state", "OK");
                }
            }
            case "logs" -> row.put("state", "ok");
            case "text" -> row.put("state", session.serverState.isResolved() ? "ok" : "info");
            default -> row.put("state", "ok");
        }
        return row;
    }

    private static String metricState(String key, Object val) {
        int n = val instanceof Number num ? num.intValue() : 0;
        return switch (key) {
            case "cpu", "memory", "disk", "rdsCpu" -> n >= 85 ? "alarm" : n >= 70 ? "warn" : "ok";
            case "http5xx", "application5xxCount" -> n >= 10 ? "alarm" : n >= 1 ? "warn" : "ok";
            case "responseTimeMs" -> n >= 2000 ? "alarm" : n >= 500 ? "warn" : "ok";
            case "unhealthyHostCount" -> n > 0 ? "alarm" : "ok";
            case "healthyHostCount" -> n < 1 ? "alarm" : "ok";
            case "natErrorPortAllocation" -> n > 0 ? "alarm" : "ok";
            case "natBytesOut" -> n < 200 ? "warn" : "ok";
            default -> "ok";
        };
    }

    private static String crossState(Map<String, Object> metrics, List<String> keys) {
        if (keys == null) {
            return "ok";
        }
        for (String key : keys) {
            String st = metricState(key, metrics.get(key));
            if ("alarm".equals(st)) {
                return "alarm";
            }
        }
        for (String key : keys) {
            if ("warn".equals(metricState(key, metrics.get(key)))) {
                return "warn";
            }
        }
        return "ok";
    }
}
