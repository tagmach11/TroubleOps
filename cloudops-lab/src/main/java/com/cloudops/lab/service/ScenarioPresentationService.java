package com.cloudops.lab.service;

import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.service.GameStateService.SessionState;
import com.cloudops.lab.simulation.observability.CloudWatchAlarmService;
import com.cloudops.lab.simulation.observability.DashboardDefinitionRegistry;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scenario-aware UI presentation (architecture health, AWS console tiles). Does not expose root-cause text.
 */
@Service
public class ScenarioPresentationService {

    private final CloudWatchAlarmService cloudWatchAlarmService;

    public ScenarioPresentationService(CloudWatchAlarmService cloudWatchAlarmService) {
        this.cloudWatchAlarmService = cloudWatchAlarmService;
    }

    public Map<String, Object> buildUiState(SessionState session) {
        return buildUiState(session, cloudWatchAlarmService.buildAlarmSnapshot(session));
    }

    public Map<String, Object> buildUiState(SessionState session, Map<String, Object> alarmSnap) {
        return buildUiState(session, alarmSnap, null);
    }

    public Map<String, Object> buildUiState(SessionState session,
                                            Map<String, Object> alarmSnap,
                                            Map<String, Object> metrics) {
        int scenarioId = session.engineId;
        ServerState state = session.serverState;
        Map<String, Object> ui = new LinkedHashMap<>();
        ui.put("layers", computeLayers(scenarioId, state));
        ui.put("aws", computeAwsTiles(scenarioId, state));
        ui.put("cloudWatchAlarm", alarmSnap.get("cloudWatchAlarm"));
        ui.put("alarms", alarmSnap.get("alarms"));
        ui.put("alarmHistory", alarmSnap.get("alarmHistory"));
        ui.put("browserUrl", browserUrl(scenarioId, state));
        ui.put("dashboardWidgets", dashboardWidgetStates(session, alarmSnap, metrics));
        if (state.isResolved()) {
            ui.put("rootCauseLayer", rootCauseLayer(scenarioId));
        }
        return ui;
    }

    private List<Map<String, Object>> dashboardWidgetStates(SessionState session,
                                                             Map<String, Object> alarmSnap,
                                                             Map<String, Object> metrics) {
        DashboardDefinitionRegistry.DashboardDefinition def =
                DashboardDefinitionRegistry.forEngine(session.engineId);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> alarms = (List<Map<String, Object>>) alarmSnap.getOrDefault("alarms", List.of());
        List<Map<String, Object>> rows = new java.util.ArrayList<>();
        for (DashboardDefinitionRegistry.DashboardWidget w : def.widgets()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", w.id());
            row.put("type", w.type());
            row.put("title", w.title());
            if ("alarm".equals(w.type())) {
                alarms.stream()
                        .filter(a -> w.alarmName().equals(a.get("alarmName")))
                        .findFirst()
                        .ifPresent(a -> {
                            row.put("state", a.get("state"));
                            row.put("awsTileSync", tileForAlarmState((String) a.get("state")));
                        });
            } else if ("metric".equals(w.type()) && metrics != null) {
                row.put("currentValue", metrics.get(w.internalKey()));
                row.put("awsTileSync", syncTileForMetric(w.internalKey(), session.engineId));
            } else if ("logs".equals(w.type())) {
                row.put("logGroup", w.logGroup());
                row.put("logsPreset", w.logsPreset());
            }
            rows.add(row);
        }
        return rows;
    }

    private static String tileForAlarmState(String state) {
        if ("ALARM".equals(state)) {
            return "In alarm";
        }
        if ("INSUFFICIENT_DATA".equals(state)) {
            return "Pending";
        }
        return "OK";
    }

    private static String syncTileForMetric(String key, int engineId) {
        return switch (key) {
            case "cpu", "disk" -> "ec2";
            case "dbConnections", "rdsCpu", "freeStorageSpace" -> "rds";
            case "http5xx", "responseTimeMs", "requestCount", "unhealthyHostCount", "healthyHostCount" -> "elb";
            case "natBytesOut", "natErrorPortAllocation" -> "ec2";
            default -> "cloudwatch";
        };
    }

    /** @deprecated use {@link #buildUiState(SessionState)} */
    @Deprecated
    public Map<String, Object> buildUiState(int scenarioId, ServerState state) {
        SessionState stub = new SessionState();
        stub.engineId = scenarioId;
        stub.serverState = state;
        return buildUiState(stub);
    }

    private String browserUrl(int scenarioId, ServerState state) {
        if (scenarioId == 8 && !state.isDnsPointsToCurrentIp()) {
            return "https://cloudops.local/";
        }
        return "https://cloudops.local/";
    }

    private Map<String, String> computeAwsTiles(int scenarioId, ServerState state) {
        Map<String, String> t = new LinkedHashMap<>();
        t.put("ec2", ec2Tile(scenarioId, state));
        t.put("rds", rdsTile(scenarioId, state));
        t.put("elb", elbTile(scenarioId, state));
        t.put("cloudwatch", state.isResolved() ? "OK" : "In alarm");
        return t;
    }

    private String ec2Tile(int scenarioId, ServerState state) {
        if (!state.isEc2Running()) {
            return "Stopped";
        }
        if (scenarioId == 3 && state.getDiskUsagePercent() >= 95) {
            return "Running · Disk critical";
        }
        if (scenarioId == 4 && state.getCpuUsagePercent() >= 90) {
            return "Running · CPU high";
        }
        if (!state.isApplicationRunning() && (scenarioId == 2 || scenarioId == 3)) {
            return "Running · App unhealthy";
        }
        return state.isResolved() ? "Running · OK" : "Running";
    }

    private String rdsTile(int scenarioId, ServerState state) {
        if (scenarioId == 6 && !state.isDatabasePortOpen()) {
            return "Available · SG blocking 3306";
        }
        if (scenarioId == 7 && !state.isDbPasswordCorrect()) {
            return "Available · Auth errors";
        }
        if (scenarioId == 15 && state.getDbConnectionPoolMax() <= 5) {
            return "Available · Timeouts reported";
        }
        return "Available";
    }

    private String elbTile(int scenarioId, ServerState state) {
        if (state.isResolved()) {
            return "Active · Healthy targets";
        }
        return switch (state.getBrowserStatus()) {
            case "connection_timeout" -> "Active · Target timeout";
            case "502" -> "Active · 502 from targets";
            case "503" -> "Active · Unhealthy targets";
            case "slow" -> "Active · High latency";
            default -> "Active · Errors detected";
        };
    }

    private Map<String, String> computeLayers(int scenarioId, ServerState state) {
        Map<String, String> L = new LinkedHashMap<>();
        L.put("internet", "ok");
        L.put("route53", route53Layer(scenarioId, state));
        L.put("alb", albLayer(scenarioId, state));
        L.put("nat", natLayer(scenarioId, state));
        L.put("nacl", naclLayer(scenarioId, state));
        L.put("route", routePublicLayer(scenarioId, state));
        L.put("sg", sgLayer(scenarioId, state));
        L.put("ec2", ec2Layer(scenarioId, state));
        L.put("nginx", nginxLayer(scenarioId, state));
        L.put("app", appLayer(scenarioId, state));
        L.put("rds", rdsLayer(scenarioId, state));
        if (state.isResolved()) {
            for (String key : L.keySet()) {
                L.put(key, "ok");
            }
            L.put(rootCauseLayer(scenarioId), "fixed");
        }
        return L;
    }

    private String route53Layer(int scenarioId, ServerState state) {
        if (scenarioId == 8 && !state.isDnsPointsToCurrentIp()) {
            return "error";
        }
        return "ok";
    }

    private String albLayer(int scenarioId, ServerState state) {
        if (scenarioId == 10 && !"/health".equals(state.getHealthCheckPath())) {
            return "error";
        }
        if ("502".equals(state.getBrowserStatus()) || "503".equals(state.getBrowserStatus())) {
            return "warn";
        }
        if ("connection_timeout".equals(state.getBrowserStatus())) {
            return "warn";
        }
        return "ok";
    }

    private String natLayer(int scenarioId, ServerState state) {
        if (scenarioId == 13 && !state.isNatGatewayRoute()) {
            return "error";
        }
        return "ok";
    }

    private String naclLayer(int scenarioId, ServerState state) {
        if (scenarioId == 1 && !state.isNaclAllowsInbound80()) {
            return "error";
        }
        return "ok";
    }

    private String routePublicLayer(int scenarioId, ServerState state) {
        if (scenarioId == 1 && !state.isPublicSubnetRouteViaIgw()) {
            return "error";
        }
        return "ok";
    }

    private String sgLayer(int scenarioId, ServerState state) {
        if (state.isSecurityGroupDeleted()) {
            return "error";
        }
        if (scenarioId == 1 && !state.isPort80Open()) {
            return "error";
        }
        if (scenarioId == 6 && !state.isDatabasePortOpen()) {
            return "warn";
        }
        return "ok";
    }

    private String ec2Layer(int scenarioId, ServerState state) {
        if (scenarioId == 1 && !state.isEc2HasPublicIp()) {
            return "error";
        }
        if (scenarioId == 3 && state.getDiskUsagePercent() >= 95) {
            return "error";
        }
        if (scenarioId == 4 && state.getCpuUsagePercent() >= 90) {
            return "warn";
        }
        if (scenarioId == 13 && !state.isNatGatewayRoute()) {
            return "warn";
        }
        if (scenarioId == 14 && state.getDockerHostPort() != state.getApplicationPort()) {
            return "warn";
        }
        return "ok";
    }

    private String nginxLayer(int scenarioId, ServerState state) {
        if (scenarioId == 9 && state.getNginxUpstreamPort() != state.getApplicationPort()) {
            return "error";
        }
        if (!state.isNginxRunning()) {
            return "error";
        }
        if (scenarioId == 2 && !state.isApplicationRunning()) {
            return "warn";
        }
        return "ok";
    }

    private String appLayer(int scenarioId, ServerState state) {
        if (!state.isApplicationRunning()) {
            return "error";
        }
        if (scenarioId == 5 && !state.isApiBaseUrlProduction()) {
            return "warn";
        }
        if (scenarioId == 15 && state.getDbConnectionPoolMax() <= 5) {
            return "warn";
        }
        return "ok";
    }

    private String rdsLayer(int scenarioId, ServerState state) {
        if (scenarioId == 6 && !state.isDatabasePortOpen()) {
            return "warn";
        }
        if (scenarioId == 7 && !state.isDbPasswordCorrect()) {
            return "warn";
        }
        if (scenarioId == 15 && state.getDbConnectionPoolMax() <= 5) {
            return "warn";
        }
        return "ok";
    }

    public String rootCauseLayer(int scenarioId) {
        return switch (scenarioId) {
            case 1 -> "sg";
            case 2, 5, 15 -> "app";
            case 3 -> "ec2";
            case 4 -> "app";
            case 6 -> "sg";
            case 7 -> "app";
            case 8 -> "route53";
            case 9 -> "nginx";
            case 10 -> "alb";
            case 11, 12 -> "app";
            case 13 -> "nat";
            case 14 -> "ec2";
            default -> "app";
        };
    }
}
