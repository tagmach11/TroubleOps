package com.cloudops.lab.simulation.observability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CloudWatch-style metric definitions mapped to internal simulation keys.
 */
public final class MetricCatalog {

    public record MetricDefinition(
            String namespace,
            String metricName,
            String unit,
            String defaultStatistic,
            int defaultPeriodSeconds,
            Map<String, String> dimensions,
            String internalKey
    ) {
        public String label() {
            return namespace + " · " + metricName;
        }
    }

    private static final Map<String, String> EC2 = Map.of("InstanceId", "i-0cloudops01");
    private static final Map<String, String> ELB = Map.of(
            "LoadBalancer", "app/prod-alb/abc123",
            "TargetGroup", "targetgroup/prod-tg/xyz789");
    private static final Map<String, String> RDS = Map.of("DBInstanceIdentifier", "db-prod-01");
    private static final Map<String, String> APP = Map.of("LogGroup", "/aws/nginx/access");
    private static final Map<String, String> NAT = Map.of("NatGatewayId", "nat-0cloudops");

    private static final List<MetricDefinition> CORE = List.of(
            def("AWS/EC2", "CPUUtilization", "Percent", "Average", 60, EC2, "cpu"),
            def("AWS/EC2", "NetworkIn", "Bytes", "Sum", 60, EC2, "networkIn"),
            def("AWS/EC2", "NetworkOut", "Bytes", "Sum", 60, EC2, "networkOut"),
            def("AWS/EC2", "DiskUtilization", "Percent", "Average", 60, EC2, "disk"),
            def("CWAgent", "mem_used_percent", "Percent", "Average", 60, EC2, "memory"),
            def("AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", "Count", "Sum", 60, ELB, "http5xx"),
            def("AWS/ApplicationELB", "RequestCount", "Count", "Sum", 60, ELB, "requestCount"),
            def("AWS/ApplicationELB", "TargetResponseTime", "Seconds", "Average", 60, ELB, "responseTimeMs"),
            def("AWS/ApplicationELB", "UnHealthyHostCount", "Count", "Maximum", 60, ELB, "unhealthyHostCount"),
            def("AWS/ApplicationELB", "HealthyHostCount", "Count", "Minimum", 60, ELB, "healthyHostCount"),
            def("AWS/RDS", "DatabaseConnections", "Count", "Average", 60, RDS, "dbConnections"),
            def("AWS/RDS", "CPUUtilization", "Percent", "Average", 60, RDS, "rdsCpu"),
            def("AWS/RDS", "FreeStorageSpace", "Bytes", "Average", 60, RDS, "freeStorageSpace"),
            def("AWS/NATGateway", "BytesOutToDestination", "Bytes", "Sum", 60, NAT, "natBytesOut"),
            def("AWS/NATGateway", "ErrorPortAllocation", "Count", "Sum", 60, NAT, "natErrorPortAllocation"),
            def("CloudOps/Application", "Application5xxCount", "Count", "Sum", 60, APP, "application5xxCount")
    );

    private MetricCatalog() {
    }

    public static List<MetricDefinition> all() {
        return CORE;
    }

    public static List<MetricDefinition> forEngine(int engineId) {
        return switch (engineId) {
            case 1, 17, 18 -> filter("cpu", "networkIn", "networkOut", "http5xx", "responseTimeMs");
            case 2, 9, 10, 16, 19 -> filter("cpu", "http5xx", "responseTimeMs", "memory", "application5xxCount",
                    "requestCount", "unhealthyHostCount", "healthyHostCount");
            case 3, 20 -> filter("disk", "http5xx", "responseTimeMs", "memory", "cpu", "application5xxCount");
            case 4, 15 -> filter("cpu", "memory", "http5xx", "responseTimeMs", "dbConnections", "application5xxCount",
                    "rdsCpu", "requestCount");
            case 5, 6, 7, 13 -> filter("http5xx", "responseTimeMs", "dbConnections", "cpu", "requestCount", "rdsCpu",
                    "natBytesOut", "natErrorPortAllocation");
            case 8 -> filter("http5xx", "responseTimeMs", "networkIn");
            case 11, 12 -> filter("http5xx", "responseTimeMs", "cpu");
            case 14 -> filter("cpu", "http5xx", "responseTimeMs", "networkIn");
            default -> filter("cpu", "memory", "disk", "http5xx", "responseTimeMs", "dbConnections");
        };
    }

    public static MetricDefinition find(String namespace, String metricName) {
        return all().stream()
                .filter(d -> d.namespace().equals(namespace) && d.metricName().equals(metricName))
                .findFirst()
                .orElse(null);
    }

    public static List<MetricDefinition> dashboardMetrics(int engineId) {
        return switch (engineId) {
            case 1, 17, 18 -> filter("cpu", "memory", "http5xx", "responseTimeMs", "networkIn", "networkOut");
            case 3, 20 -> filter("disk", "cpu", "memory", "http5xx", "responseTimeMs", "dbConnections");
            case 4, 15 -> filter("cpu", "memory", "http5xx", "responseTimeMs", "dbConnections");
            default -> filter("cpu", "memory", "disk", "http5xx", "responseTimeMs", "dbConnections");
        };
    }

    private static List<MetricDefinition> filter(String... keys) {
        Map<String, MetricDefinition> byKey = new LinkedHashMap<>();
        for (MetricDefinition d : CORE) {
            byKey.putIfAbsent(d.internalKey(), d);
        }
        return java.util.Arrays.stream(keys)
                .map(byKey::get)
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private static MetricDefinition def(String ns, String name, String unit, String stat, int period,
                                        Map<String, String> dims, String key) {
        return new MetricDefinition(ns, name, unit, stat, period, dims, key);
    }
}
