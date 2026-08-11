package com.cloudops.lab.simulation.observability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CloudWatch Dashboard definitions per simulation engine (Phase 5).
 */
public final class DashboardDefinitionRegistry {

    public record DashboardWidget(
            String id,
            String type,
            String title,
            String namespace,
            String metricName,
            String internalKey,
            String alarmName,
            String logGroup,
            String logsPreset,
            String text,
            List<String> crossKeys
    ) {
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("type", type);
            m.put("title", title);
            if (namespace != null) m.put("namespace", namespace);
            if (metricName != null) m.put("metricName", metricName);
            if (internalKey != null) m.put("internalKey", internalKey);
            if (alarmName != null) m.put("alarmName", alarmName);
            if (logGroup != null) m.put("logGroup", logGroup);
            if (logsPreset != null) m.put("logsPreset", logsPreset);
            if (text != null) m.put("text", text);
            if (crossKeys != null && !crossKeys.isEmpty()) m.put("crossKeys", crossKeys);
            return m;
        }
    }

    public record DashboardDefinition(String dashboardName, String description, List<DashboardWidget> widgets) {
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("dashboardName", dashboardName);
            m.put("description", description);
            m.put("widgets", widgets.stream().map(DashboardWidget::toMap).toList());
            return m;
        }
    }

    private static final Map<Integer, DashboardDefinition> BY_ENGINE = new LinkedHashMap<>();

    static {
        for (int e = 1; e <= 20; e++) {
            BY_ENGINE.put(e, defineForEngine(e));
        }
    }

    private DashboardDefinitionRegistry() {
    }

    public static DashboardDefinition forEngine(int engineId) {
        return BY_ENGINE.getOrDefault(engineId, BY_ENGINE.get(1));
    }

    private static DashboardDefinition defineForEngine(int e) {
        return switch (e) {
            case 1 -> ops("Network path to targets", List.of(
                    metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("net-in", "Network In", "AWS/EC2", "NetworkIn", "networkIn"),
                    metric("http", "Target errors", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    alarm("alarm", "Primary alarm", "prod-elb-target-connection-errors"),
                    logs("logs", "Application logs", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", "Check SG :80, NACL, route table, public IP on EC2.")));
            case 2, 9, 16, 19 -> ops("App / proxy stack", List.of(
                    metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("http", "ELB 5xx", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    metric("lat", "Target RT", "AWS/ApplicationELB", "TargetResponseTime", "responseTimeMs"),
                    alarm("alarm", "Primary alarm", primaryAlarm(e)),
                    logs("logs", "App log tail", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", runbook(e))));
            case 3, 20 -> ops("Disk & write path", List.of(
                    metric("disk", "Disk usage", "AWS/EC2", "DiskUtilization", "disk"),
                    metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("http", "Checkout 5xx", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    alarm("alarm", "Disk alarm", primaryAlarm(e)),
                    logs("logs", "Disk errors in logs", LogSeedLibrary.GROUP_APP, "disk"),
                    text("runbook", "Runbook", "df -h, truncate logs, verify write errors cleared.")));
            case 4, 15 -> ops("Compute & DB pool", crossGraph(e));
            case 5 -> ops("Upstream API", List.of(
                    metric("http", "5xx rate", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    metric("lat", "Latency", "AWS/ApplicationELB", "TargetResponseTime", "responseTimeMs"),
                    metric("req", "Request count", "AWS/ApplicationELB", "RequestCount", "requestCount"),
                    alarm("alarm", "Primary alarm", "prod-app-upstream-errors"),
                    logs("logs", "API errors", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", "printenv API_BASE_URL, curl upstream, fix config.")));
            case 6, 7 -> ops("Database path", List.of(
                    metric("db", "DB connections", "AWS/RDS", "DatabaseConnections", "dbConnections"),
                    metric("rds-cpu", "RDS CPU", "AWS/RDS", "CPUUtilization", "rdsCpu"),
                    metric("http", "App 5xx", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    alarm("alarm", "Primary alarm", primaryAlarm(e)),
                    logs("logs", "RDS error log", LogSeedLibrary.GROUP_RDS, "errors"),
                    text("runbook", "Runbook", runbook(e))));
            case 8 -> ops("DNS & routing", List.of(
                    metric("http", "5xx", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    metric("lat", "Latency", "AWS/ApplicationELB", "TargetResponseTime", "responseTimeMs"),
                    metric("net", "Network In", "AWS/EC2", "NetworkIn", "networkIn"),
                    alarm("alarm", "Health check", "prod-route53-health"),
                    logs("logs", "App logs", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", "nslookup cloudops.local, verify Route53 record.")));
            case 10 -> ops("ALB target health", List.of(
                    cross("cross", "5xx · RT · CPU", List.of("http5xx", "responseTimeMs", "cpu")),
                    metric("unhealthy", "Unhealthy hosts", "AWS/ApplicationELB", "UnHealthyHostCount", "unhealthyHostCount"),
                    metric("healthy", "Healthy hosts", "AWS/ApplicationELB", "HealthyHostCount", "healthyHostCount"),
                    alarm("alarm", "Unhealthy alarm", "prod-alb-unhealthy-hosts"),
                    logs("logs", "Nginx error log", LogSeedLibrary.GROUP_NGINX_ERROR, "errors"),
                    text("runbook", "Runbook", "describe-target-health, fix health check path.")));
            case 11, 12 -> ops("S3 access", List.of(
                    metric("http", "S3 4xx proxy", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("req", "Requests", "AWS/ApplicationELB", "RequestCount", "requestCount"),
                    alarm("alarm", "S3 alarm", primaryAlarm(e)),
                    logs("logs", "App logs", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", "iam list-attached-role-policies, s3api get-bucket-policy.")));
            case 13 -> ops("NAT egress", List.of(
                    metric("nat-out", "NAT bytes out", "AWS/NATGateway", "BytesOutToDestination", "natBytesOut"),
                    metric("nat-err", "Port allocation errors", "AWS/NATGateway", "ErrorPortAllocation", "natErrorPortAllocation"),
                    metric("http", "App 5xx", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    alarm("alarm", "NAT alarm", "prod-nat-packets-drop"),
                    logs("logs", "App logs", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", "Verify private subnet route via NAT gateway.")));
            case 14 -> ops("Container publish", List.of(
                    metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("http", "ELB errors", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    metric("lat", "Target RT", "AWS/ApplicationELB", "TargetResponseTime", "responseTimeMs"),
                    alarm("alarm", "Timeout alarm", "prod-elb-target-timeout"),
                    logs("logs", "Docker/app logs", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", "docker ps, verify host port mapping.")));
            case 17, 18 -> ops("Security groups", List.of(
                    metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("http", "Connection errors", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    metric("net", "Network In", "AWS/EC2", "NetworkIn", "networkIn"),
                    alarm("alarm", "Primary alarm", primaryAlarm(e)),
                    logs("logs", "App logs", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", runbook(e))));
            default -> ops("Operations overview", List.of(
                    metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("http", "HTTP 5xx", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "http5xx"),
                    metric("lat", "Response time", "AWS/ApplicationELB", "TargetResponseTime", "responseTimeMs"),
                    alarm("alarm", "Service alarm", "prod-service-degradation"),
                    logs("logs", "Application logs", LogSeedLibrary.GROUP_APP, "errors"),
                    text("runbook", "Runbook", "Dashboard → alarm → metric → Logs.")));
        };
    }

    private static List<DashboardWidget> crossGraph(int engineId) {
        if (engineId == 15) {
            return List.of(
                    cross("cross", "5xx · RT · CPU", List.of("http5xx", "responseTimeMs", "cpu")),
                    metric("cpu", "Deploy CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                    metric("db", "DB connections", "AWS/RDS", "DatabaseConnections", "dbConnections"),
                    metric("rds-cpu", "RDS CPU", "AWS/RDS", "CPUUtilization", "rdsCpu"),
                    alarm("alarm", "Pool alarm", "prod-rds-pool-exhausted"),
                    logs("logs", "Pool errors", LogSeedLibrary.GROUP_APP, "pool"));
        }
        return List.of(
                cross("cross", "5xx · RT · CPU", List.of("http5xx", "responseTimeMs", "cpu")),
                metric("cpu", "EC2 CPU", "AWS/EC2", "CPUUtilization", "cpu"),
                metric("mem", "Memory", "CWAgent", "mem_used_percent", "memory"),
                alarm("alarm", "CPU alarm", "prod-ec2-cpu-high"),
                logs("logs", "App logs", LogSeedLibrary.GROUP_APP, "errors"),
                text("runbook", "Runbook", "top/ps for runaway JVM, restart if needed."));
    }

    private static DashboardDefinition ops(String description, List<DashboardWidget> widgets) {
        return new DashboardDefinition("Operations", description, widgets);
    }

    private static DashboardWidget metric(String id, String title, String ns, String name, String key) {
        return new DashboardWidget(id, "metric", title, ns, name, key, null, null, null, null, null);
    }

    private static DashboardWidget alarm(String id, String title, String alarmName) {
        return new DashboardWidget(id, "alarm", title, null, null, null, alarmName, null, null, null, null);
    }

    private static DashboardWidget logs(String id, String title, String group, String preset) {
        return new DashboardWidget(id, "logs", title, null, null, null, null, group, preset, null, null);
    }

    private static DashboardWidget text(String id, String title, String text) {
        return new DashboardWidget(id, "text", title, null, null, null, null, null, null, text, null);
    }

    private static DashboardWidget cross(String id, String title, List<String> keys) {
        return new DashboardWidget(id, "crossgraph", title, null, null, null, null, null, null, null, keys);
    }

    private static String primaryAlarm(int engineId) {
        return AlarmCatalog.forEngine(engineId).stream()
                .filter(AlarmCatalog.AlarmDefinition::primary)
                .map(AlarmCatalog.AlarmDefinition::alarmName)
                .findFirst()
                .orElse("prod-service-degradation");
    }

    private static String runbook(int engineId) {
        return switch (engineId) {
            case 2 -> "systemctl status app, tail application.log, restart app.";
            case 6 -> "Check RDS SG for 3306, nc db-server 3306.";
            case 7 -> "Verify DB credentials / secrets rotation.";
            case 9 -> "nginx -t, upstream port vs app port.";
            case 16 -> "systemctl status nginx, curl localhost:8080.";
            case 17 -> "aws ec2 describe-security-groups — inbound :80.";
            case 18 -> "Verify SG :443 and certificate path.";
            case 19 -> "systemctl restart app, verify :8080 listening.";
            default -> "Follow alarm → metric → Logs drill-down.";
        };
    }
}
