package com.cloudops.lab.service;

import com.cloudops.lab.model.ServerState;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class MonitoringService {

    private static final int SERIES_LEN = 12;

    public Map<String, Object> buildSnapshot(int scenarioId, ServerState state) {
        Map<String, Object> metrics = computeMetrics(scenarioId, state);
        Map<String, Object> body = new HashMap<>();
        body.put("metrics", metrics);
        body.put("series", buildSeries(scenarioId, state, metrics));
        body.put("browserStatus", state.getBrowserStatus());
        body.put("resolved", state.isResolved());
        body.put("albState", state.isResolved() ? "healthy" : albState(scenarioId, state));
        body.put("monitoringSummary", monitoringSummary(scenarioId, state, metrics));
        return body;
    }

    private String monitoringSummary(int scenarioId, ServerState state, Map<String, Object> metrics) {
        if (state.isResolved()) {
            return "All metrics returned to baseline after recovery.";
        }
        return switch (scenarioId) {
            case 1 -> state.isPort80Open()
                    ? "HTTP traffic healthy through ALB."
                    : "TargetConnectionErrorCount elevated — ALB cannot reach EC2:80. EC2 CPU "
                    + metrics.get("cpu") + "%, HTTP 5xx near zero (timeouts, not app errors).";
            case 2 -> "HTTPCode_ELB_502_Count high — Nginx up, application process down on :8080.";
            case 3 -> "DiskUtilization " + metrics.get("disk") + "%, HTTP 5xx "
                    + metrics.get("http5xx") + "/min — check /var/log on EC2.";
            case 4 -> "CPUUtilization " + metrics.get("cpu") + "%, response time "
                    + metrics.get("responseTimeMs") + "ms — suspect runaway JVM process.";
            case 5 -> "HTTP 5xx " + metrics.get("http5xx") + "/min — upstream API errors (check API_BASE_URL).";
            default -> "Metrics reflect current simulated incident state for scenario #" + scenarioId + ".";
        };
    }

    private String albState(int scenarioId, ServerState state) {
        if (scenarioId == 10 && !"/health".equals(state.getHealthCheckPath())) {
            return "unhealthy";
        }
        if (!state.isApplicationRunning() || "502".equals(state.getBrowserStatus())) {
            return "degraded";
        }
        if ("connection_timeout".equals(state.getBrowserStatus())) {
            return "unreachable";
        }
        return "healthy";
    }

    public Map<String, Object> computeMetrics(int scenarioId, ServerState state) {
        Map<String, Object> m = new HashMap<>();
        int cpu = state.getCpuUsagePercent();
        int disk = state.getDiskUsagePercent();
        int memory = 58;
        int http5xx = 0;
        int latency = 140;
        int dbConn = 8;
        int netIn = 900;
        int netOut = 750;

        if (state.isResolved()) {
            m.put("cpu", Math.min(cpu, 28));
            m.put("memory", 54);
            m.put("disk", Math.min(disk, 52));
            m.put("http5xx", 0);
            m.put("responseTimeMs", 95);
            m.put("dbConnections", 7);
            m.put("networkIn", 1100);
            m.put("networkOut", 980);
            return m;
        }

        switch (scenarioId) {
            case 1 -> {
                cpu = 16;
                disk = 42;
                memory = 52;
                latency = state.isPort80Open() ? 85 : 8000;
                http5xx = state.isPort80Open() ? 0 : 28;
                netIn = state.isPort80Open() ? 1180 : 35;
                netOut = state.isPort80Open() ? 920 : 12;
                dbConn = 6;
            }
            case 2 -> {
                http5xx = 85;
                latency = 220;
                cpu = 25;
            }
            case 3 -> {
                disk = state.getDiskUsagePercent();
                http5xx = disk >= 95 ? 120 : 10;
                latency = disk >= 95 ? 890 : 200;
                memory = disk >= 95 ? 88 : 62;
            }
            case 4 -> {
                cpu = state.getCpuUsagePercent();
                latency = cpu >= 90 ? 4200 : 180;
                memory = cpu >= 90 ? 78 : 60;
            }
            case 5 -> {
                http5xx = state.isApiBaseUrlProduction() ? 2 : 45;
                latency = state.isApiBaseUrlProduction() ? 120 : 640;
            }
            default -> {
                http5xx = switch (state.getBrowserStatus()) {
                    case "502", "500" -> 42;
                    case "503" -> 28;
                    default -> 0;
                };
                latency = "slow".equals(state.getBrowserStatus()) ? 4200 : 180;
            }
        }

        m.put("cpu", cpu);
        m.put("memory", memory);
        m.put("disk", disk);
        m.put("http5xx", http5xx);
        m.put("responseTimeMs", Math.min(latency, 8000));
        m.put("dbConnections", dbConn);
        m.put("networkIn", netIn);
        m.put("networkOut", netOut);
        return m;
    }

    @SuppressWarnings("unchecked")
    private Map<String, List<Number>> buildSeries(int scenarioId, ServerState state, Map<String, Object> current) {
        Map<String, List<Number>> series = new HashMap<>();
        series.put("cpu", trendSeries(intVal(current.get("cpu")), 0.08));
        series.put("memory", trendSeries(intVal(current.get("memory")), 0.04));
        series.put("disk", trendSeries(intVal(current.get("disk")), 0.02));
        series.put("http5xx", trendSeries(intVal(current.get("http5xx")), 0.15));
        series.put("responseTimeMs", trendSeries(intVal(current.get("responseTimeMs")), 0.12));
        series.put("dbConnections", trendSeries(intVal(current.get("dbConnections")), 0.06));
        return series;
    }

    private List<Number> trendSeries(int endValue, double volatility) {
        List<Number> points = new ArrayList<>(SERIES_LEN);
        double start = endValue * (1.0 - volatility * 4);
        for (int i = 0; i < SERIES_LEN; i++) {
            double t = (double) i / (SERIES_LEN - 1);
            double v = start + (endValue - start) * t;
            points.add((int) Math.max(0, Math.round(v)));
        }
        points.set(SERIES_LEN - 1, endValue);
        return points;
    }

    private int intVal(Object o) {
        if (o instanceof Number n) {
            return n.intValue();
        }
        return 0;
    }
}
