package com.cloudops.lab.service;

import com.cloudops.lab.model.ServerState;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class MonitoringService {

    private final ScenarioStateEngine scenarioStateEngine;

    public MonitoringService(ScenarioStateEngine scenarioStateEngine) {
        this.scenarioStateEngine = scenarioStateEngine;
    }

    /** Metrics at incident onset (engine initial state), for historical chart interpolation. */
    public Map<String, Object> computeIncidentMetrics(int engineId) {
        ServerState incident = scenarioStateEngine.createInitialState(engineId);
        return computeMetrics(engineId, incident);
    }
    /** CloudWatch-style meta (browser, ALB, summary) without time series. */
    public Map<String, Object> buildMonitoringMeta(int scenarioId, ServerState state) {
        Map<String, Object> body = new HashMap<>();
        body.put("browserStatus", state.getBrowserStatus());
        body.put("resolved", state.isResolved());
        body.put("albState", state.isResolved() ? "healthy" : albState(scenarioId, state));
        body.put("monitoringSummary", monitoringSummary(scenarioId, state, computeMetrics(scenarioId, state)));
        return body;
    }

    /** @deprecated use {@link com.cloudops.lab.simulation.observability.MetricTimeSeriesService} via API */
    @Deprecated
    public Map<String, Object> buildSnapshot(int scenarioId, ServerState state) {
        Map<String, Object> body = new HashMap<>(buildMonitoringMeta(scenarioId, state));
        Map<String, Object> metrics = computeMetrics(scenarioId, state);
        body.put("metrics", metrics);
        body.put("series", legacySeries(metrics));
        return body;
    }

    private Map<String, java.util.List<Number>> legacySeries(Map<String, Object> current) {
        Map<String, java.util.List<Number>> series = new HashMap<>();
        for (String key : new String[] {"cpu", "memory", "disk", "http5xx", "responseTimeMs", "dbConnections"}) {
            int end = intVal(current.get(key));
            series.put(key, trendSeries(end, 0.08));
        }
        return series;
    }

    /** Healthy baseline values per engine (pre-incident / post-recovery). */
    public Map<String, Object> computeBaselineMetrics(int engineId) {
        Map<String, Object> m = new HashMap<>();
        m.put("cpu", 22);
        m.put("memory", 54);
        m.put("disk", 48);
        m.put("http5xx", 0);
        m.put("responseTimeMs", 95);
        m.put("dbConnections", 7);
        m.put("networkIn", 1100);
        m.put("networkOut", 980);
        m.put("requestCount", 1180);
        m.put("healthyHostCount", 2);
        m.put("unhealthyHostCount", 0);
        m.put("rdsCpu", 22);
        m.put("freeStorageSpace", 88);
        m.put("natBytesOut", 920);
        m.put("natErrorPortAllocation", 0);
        return switch (engineId) {
            case 1, 17, 18 -> {
                m.put("networkIn", 1180);
                m.put("networkOut", 920);
                yield m;
            }
            case 4, 15 -> {
                m.put("cpu", 28);
                m.put("dbConnections", 12);
                yield m;
            }
            default -> m;
        };
    }

    public Map<String, Object> computeMetrics(int scenarioId, ServerState state) {
        if (state.isResolved()) {
            Map<String, Object> m = new HashMap<>(computeBaselineMetrics(scenarioId));
            m.put("cpu", Math.min(intVal(state.getCpuUsagePercent()), 28));
            m.put("disk", Math.min(state.getDiskUsagePercent(), 52));
            enrichServiceMetrics(scenarioId, state, m);
            return m;
        }

        Map<String, Object> m = new HashMap<>();
        int cpu = state.getCpuUsagePercent();
        int disk = state.getDiskUsagePercent();
        int memory = 58;
        int http5xx = 0;
        int latency = 140;
        int dbConn = 8;
        int netIn = 900;
        int netOut = 750;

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
                dbConn = state.getDbConnectionPoolMax() <= 5 ? 18 : 8;
            }
            case 5 -> {
                http5xx = state.isApiBaseUrlProduction() ? 2 : 45;
                latency = state.isApiBaseUrlProduction() ? 120 : 640;
            }
            case 6 -> {
                http5xx = 52;
                latency = 780;
                dbConn = 2;
            }
            case 7 -> {
                http5xx = 38;
                latency = 520;
                dbConn = 4;
            }
            case 8 -> {
                http5xx = 22;
                latency = 1200;
                netIn = 420;
            }
            case 9 -> {
                http5xx = 72;
                latency = 310;
            }
            case 10 -> {
                http5xx = state.isScenario10AlbHealthy() ? 1 : 48;
                latency = state.isScenario10AlbHealthy() ? 110 : 890;
            }
            case 11, 12 -> {
                http5xx = 34;
                latency = 280;
            }
            case 13 -> {
                http5xx = 41;
                latency = 950;
                netOut = 120;
            }
            case 14 -> {
                http5xx = state.isScenario14DockerPublished() ? 0 : 55;
                latency = state.isScenario14DockerPublished() ? 100 : 6000;
                netIn = 680;
            }
            case 15 -> {
                http5xx = state.isScenario15Stable() ? 2 : 62;
                latency = state.isScenario15Stable() ? 120 : 2100;
                cpu = state.getCpuUsagePercent();
                dbConn = state.getDbConnectionPoolMax() <= 5 ? 20 : 9;
            }
            case 16 -> {
                http5xx = state.isScenario16NginxUp() ? 0 : 78;
                latency = state.isScenario16NginxUp() ? 95 : 240;
                cpu = 20;
            }
            case 17 -> {
                http5xx = state.isScenario17HttpSgOpen() ? 0 : 32;
                latency = state.isScenario17HttpSgOpen() ? 90 : 8000;
                netIn = state.isScenario17HttpSgOpen() ? 1050 : 40;
                netOut = state.isScenario17HttpSgOpen() ? 880 : 15;
                cpu = 18;
            }
            case 18 -> {
                http5xx = state.isScenario18HttpsSgOpen() ? 0 : 44;
                latency = state.isScenario18HttpsSgOpen() ? 92 : 7500;
                netIn = state.isScenario18HttpsSgOpen() ? 1020 : 38;
                cpu = 17;
            }
            case 19 -> {
                http5xx = state.isScenario19AppRunning() ? 0 : 88;
                latency = state.isScenario19AppRunning() ? 98 : 260;
                cpu = 19;
            }
            case 20 -> {
                disk = state.getDiskUsagePercent();
                http5xx = state.isScenario20DiskAndAppOk() ? 0 : 95;
                latency = state.isScenario20DiskAndAppOk() ? 100 : 720;
                memory = disk >= 95 ? 86 : 60;
                cpu = 24;
            }
            default -> applyBrowserFallback(state, m);
        }

        if (!m.containsKey("cpu")) {
            m.put("cpu", cpu);
            m.put("memory", memory);
            m.put("disk", disk);
            m.put("http5xx", http5xx);
            m.put("responseTimeMs", Math.min(latency, 8000));
            m.put("dbConnections", dbConn);
            m.put("networkIn", netIn);
            m.put("networkOut", netOut);
        }
        enrichServiceMetrics(scenarioId, state, m);
        return m;
    }

    private void enrichServiceMetrics(int scenarioId, ServerState state, Map<String, Object> m) {
        int http5xx = intVal(m.get("http5xx"));
        m.putIfAbsent("requestCount", Math.max(80, 1150 - http5xx * 4));
        if (scenarioId == 10) {
            boolean healthy = state.isScenario10AlbHealthy();
            m.put("healthyHostCount", healthy ? 2 : 0);
            m.put("unhealthyHostCount", healthy ? 0 : 1);
        } else {
            m.putIfAbsent("healthyHostCount", http5xx > 8 ? 0 : 2);
            m.putIfAbsent("unhealthyHostCount", http5xx > 8 ? 1 : 0);
        }
        if (scenarioId == 4 || scenarioId == 6 || scenarioId == 7 || scenarioId == 15) {
            int rdsCpu = scenarioId == 15 && state.getDbConnectionPoolMax() <= 5 ? 78 : 38;
            if (scenarioId == 4 && state.getCpuUsagePercent() >= 90) {
                rdsCpu = 55;
            }
            m.putIfAbsent("rdsCpu", rdsCpu);
            m.putIfAbsent("freeStorageSpace", scenarioId == 15 ? 76 : 84);
        }
        if (scenarioId == 13) {
            m.putIfAbsent("natBytesOut", state.isNatGatewayRoute() ? 880 : 110);
            m.putIfAbsent("natErrorPortAllocation", state.isNatGatewayRoute() ? 0 : 18);
        }
    }

    private void applyBrowserFallback(ServerState state, Map<String, Object> m) {
        int http5xx = switch (state.getBrowserStatus()) {
            case "502", "500" -> 42;
            case "503" -> 28;
            default -> 0;
        };
        int latency = "slow".equals(state.getBrowserStatus()) ? 4200 : 180;
        m.put("cpu", state.getCpuUsagePercent());
        m.put("memory", 58);
        m.put("disk", state.getDiskUsagePercent());
        m.put("http5xx", http5xx);
        m.put("responseTimeMs", Math.min(latency, 8000));
        m.put("dbConnections", 8);
        m.put("networkIn", 900);
        m.put("networkOut", 750);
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
            case 16 -> "HTTPCode_ELB_502_Count elevated — verify nginx and upstream :8080.";
            case 17 -> "TargetConnectionErrorCount — SG or network path blocking HTTP.";
            case 18 -> "HTTPS listener errors — check SG tcp/443 and certificate path.";
            case 19 -> "502 from ALB — application process not listening on :8080.";
            case 20 -> "DiskUtilization " + metrics.get("disk") + "% — app write failures likely.";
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

    private java.util.List<Number> trendSeries(int endValue, double volatility) {
        java.util.List<Number> points = new java.util.ArrayList<>(12);
        double start = endValue * (1.0 - volatility * 4);
        for (int i = 0; i < 12; i++) {
            double t = (double) i / 11;
            double v = start + (endValue - start) * t;
            points.add((int) Math.max(0, Math.round(v)));
        }
        points.set(11, endValue);
        return points;
    }

    private int intVal(Object o) {
        if (o instanceof Number n) {
            return n.intValue();
        }
        return 0;
    }
}
