package com.cloudops.lab.simulation.observability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pre-defined CloudWatch alarms per simulation engine.
 */
public final class AlarmCatalog {

    public enum ComparisonOperator {
        GreaterThanThreshold,
        GreaterThanOrEqualToThreshold,
        LessThanThreshold
    }

    public record AlarmDefinition(
            String alarmName,
            String metricNamespace,
            String metricName,
            Map<String, String> dimensions,
            String internalKey,
            double threshold,
            ComparisonOperator comparisonOperator,
            int evaluationPeriods,
            int datapointsToAlarm,
            /** INSUFFICIENT_DATA until {@code simulationMinute >= minSimulationMinutes}. */
            int minSimulationMinutes,
            boolean primary
    ) {
        public String metricLabel() {
            return metricNamespace + "/" + metricName;
        }
    }

    private static final Map<String, String> EC2 = Map.of("InstanceId", "i-0cloudops01");
    private static final Map<String, String> ELB = Map.of(
            "LoadBalancer", "app/prod-alb/abc123",
            "TargetGroup", "targetgroup/prod-tg/xyz789");
    private static final Map<String, String> APP_LOG = Map.of("LogGroup", "/aws/nginx/access");

    private static final Map<Integer, List<AlarmDefinition>> BY_ENGINE = new LinkedHashMap<>();

    static {
        put(1, List.of(
                primary("prod-elb-target-connection-errors", "AWS/ApplicationELB",
                        "TargetConnectionErrorCount", ELB, "http5xx", 5, ComparisonOperator.GreaterThanThreshold),
                secondary("prod-ec2-status-check", "AWS/EC2", "StatusCheckFailed", EC2, "cpu", 0,
                        ComparisonOperator.GreaterThanThreshold, 2, 2, 2, false)));
        put(2, List.of(
                primary("prod-elb-http-502", "AWS/ApplicationELB", "HTTPCode_ELB_502_Count", ELB, "http5xx", 10,
                        ComparisonOperator.GreaterThanThreshold)));
        put(3, List.of(
                primary("prod-ec2-disk-critical", "AWS/EC2", "DiskUtilization", EC2, "disk", 90,
                        ComparisonOperator.GreaterThanThreshold),
                secondary("prod-app-5xx-rate", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", ELB, "http5xx", 5,
                        ComparisonOperator.GreaterThanThreshold, 2, 2, 0, false),
                secondary("prod-metric-filter-5xx", "CloudOps/Application", "Application5xxCount", APP_LOG,
                        "application5xxCount", 2, ComparisonOperator.GreaterThanThreshold, 2, 1, 0, false)));
        put(4, List.of(
                primary("prod-ec2-cpu-high", "AWS/EC2", "CPUUtilization", EC2, "cpu", 90,
                        ComparisonOperator.GreaterThanThreshold),
                secondary("prod-app-latency-p99", "AWS/ApplicationELB", "TargetResponseTime", ELB, "responseTimeMs",
                        2000, ComparisonOperator.GreaterThanThreshold, 3, 3, 3, false)));
        put(5, List.of(
                primary("prod-app-upstream-errors", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", ELB, "http5xx",
                        5, ComparisonOperator.GreaterThanThreshold)));
        put(6, List.of(
                primary("prod-rds-connection-errors", "AWS/RDS", "DatabaseConnections", Map.of("DBInstanceIdentifier", "db-prod-01"),
                        "dbConnections", 15, ComparisonOperator.LessThanThreshold)));
        put(7, List.of(
                primary("prod-app-5xx-auth", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", ELB, "http5xx", 5,
                        ComparisonOperator.GreaterThanThreshold)));
        put(8, List.of(
                primary("prod-route53-health", "AWS/Route53", "HealthCheckStatus", Map.of("HealthCheckId", "hc-cloudops"),
                        "http5xx", 1, ComparisonOperator.GreaterThanThreshold)));
        put(9, List.of(
                primary("prod-elb-http-502-upstream", "AWS/ApplicationELB", "HTTPCode_ELB_502_Count", ELB, "http5xx", 10,
                        ComparisonOperator.GreaterThanThreshold)));
        put(10, List.of(
                primary("prod-alb-unhealthy-hosts", "AWS/ApplicationELB", "UnHealthyHostCount", ELB, "unhealthyHostCount",
                        0, ComparisonOperator.GreaterThanThreshold),
                secondary("prod-alb-healthy-hosts", "AWS/ApplicationELB", "HealthyHostCount", ELB, "healthyHostCount", 1,
                        ComparisonOperator.LessThanThreshold, 2, 1, 0, false)));
        put(11, List.of(
                primary("prod-s3-access-denied", "AWS/S3", "4xxErrors", Map.of("BucketName", "cloudops-assets"),
                        "http5xx", 5, ComparisonOperator.GreaterThanThreshold)));
        put(12, List.of(
                primary("prod-s3-bucket-deny", "AWS/S3", "4xxErrors", Map.of("BucketName", "cloudops-assets"),
                        "http5xx", 5, ComparisonOperator.GreaterThanThreshold)));
        put(13, List.of(
                primary("prod-nat-packets-drop", "AWS/NATGateway", "PacketsDropCount",
                        Map.of("NatGatewayId", "nat-0cloudops"), "networkOut", 50,
                        ComparisonOperator.LessThanThreshold)));
        put(14, List.of(
                primary("prod-elb-target-timeout", "AWS/ApplicationELB", "TargetConnectionErrorCount", ELB, "http5xx", 5,
                        ComparisonOperator.GreaterThanThreshold)));
        put(15, List.of(
                primary("prod-ec2-cpu-deploy", "AWS/EC2", "CPUUtilization", EC2, "cpu", 70,
                        ComparisonOperator.GreaterThanThreshold),
                secondary("prod-rds-pool-exhausted", "AWS/RDS", "DatabaseConnections",
                        Map.of("DBInstanceIdentifier", "db-prod-01"), "dbConnections", 15,
                        ComparisonOperator.GreaterThanThreshold, 2, 2, 0, false),
                secondary("prod-metric-filter-5xx", "CloudOps/Application", "Application5xxCount", APP_LOG,
                        "application5xxCount", 2, ComparisonOperator.GreaterThanThreshold, 2, 1, 0, false)));
        put(16, List.of(
                primary("prod-elb-502-nginx", "AWS/ApplicationELB", "HTTPCode_ELB_502_Count", ELB, "http5xx", 10,
                        ComparisonOperator.GreaterThanThreshold)));
        put(17, List.of(
                primary("prod-elb-target-connection", "AWS/ApplicationELB", "TargetConnectionErrorCount", ELB, "http5xx",
                        5, ComparisonOperator.GreaterThanThreshold)));
        put(18, List.of(
                primary("prod-elb-503-https", "AWS/ApplicationELB", "HTTPCode_ELB_503_Count", ELB, "http5xx", 5,
                        ComparisonOperator.GreaterThanThreshold)));
        put(19, List.of(
                primary("prod-elb-502-app-down", "AWS/ApplicationELB", "HTTPCode_ELB_502_Count", ELB, "http5xx", 10,
                        ComparisonOperator.GreaterThanThreshold)));
        put(20, List.of(
                primary("prod-ec2-disk-full", "AWS/EC2", "DiskUtilization", EC2, "disk", 90,
                        ComparisonOperator.GreaterThanThreshold),
                secondary("prod-app-write-errors", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", ELB, "http5xx", 5,
                        ComparisonOperator.GreaterThanThreshold, 2, 2, 0, false)));
    }

    private AlarmCatalog() {
    }

    public static List<AlarmDefinition> forEngine(int engineId) {
        return BY_ENGINE.getOrDefault(engineId, List.of(
                primary("prod-service-degradation", "AWS/ApplicationELB", "HTTPCode_Target_5XX_Count", ELB, "http5xx",
                        5, ComparisonOperator.GreaterThanThreshold)));
    }

    private static void put(int engineId, List<AlarmDefinition> defs) {
        BY_ENGINE.put(engineId, defs);
    }

    private static AlarmDefinition primary(String name, String ns, String metric, Map<String, String> dims,
                                           String key, double threshold, ComparisonOperator op) {
        return new AlarmDefinition(name, ns, metric, dims, key, threshold, op, 2, 1, 0, true);
    }

    private static AlarmDefinition secondary(String name, String ns, String metric, Map<String, String> dims,
                                             String key, double threshold, ComparisonOperator op,
                                             int evalPeriods, int datapoints, int minSimMin, boolean primary) {
        return new AlarmDefinition(name, ns, metric, dims, key, threshold, op, evalPeriods, datapoints, minSimMin, primary);
    }
}
