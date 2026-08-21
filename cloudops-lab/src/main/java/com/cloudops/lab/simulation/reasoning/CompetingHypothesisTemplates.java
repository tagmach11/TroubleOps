package com.cloudops.lab.simulation.reasoning;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Phase 10 — ≥3 competing hypotheses per simulation engine (1–20).
 */
public final class CompetingHypothesisTemplates {

    private static final Map<Integer, List<CompetingHypothesis>> BY_ENGINE = build();

    private CompetingHypothesisTemplates() {
    }

    public static List<CompetingHypothesis> forEngine(int engineId) {
        return BY_ENGINE.getOrDefault(engineId, List.of());
    }

    private static Map<Integer, List<CompetingHypothesis>> build() {
        Map<Integer, List<CompetingHypothesis>> m = new LinkedHashMap<>();
        m.put(1, List.of(
                h("network", "Layered network block (SG/NACL/route/IP)", true, tags("sg", "nacl", "network"), tags("curl-app")),
                h("app-down", "Application process down", false, tags("app-service", "process"), tags("sg", "nacl", "curl-ext")),
                h("dns-stale", "Stale DNS / wrong target", false, tags("dns"), tags("sg", "nacl", "network"))));
        m.put(2, List.of(
                h("nginx-upstream", "Nginx / reverse-proxy upstream path", true, tags("nginx-conf", "nginx-log", "curl-app"), tags()),
                h("app-crash", "JVM / app crash", false, tags("app-service", "process"), tags("curl-app", "nginx-conf")),
                h("network-edge", "Edge network / SG block", false, tags("sg", "curl-ext"), tags("curl-app", "nginx-log"))));
        m.put(3, List.of(
                h("disk-full", "Disk full / log exhaustion", true, tags("disk", "app-log"), tags()),
                h("app-only", "App failure unrelated to disk", false, tags("app-service"), tags("disk")),
                h("nginx-secondary", "Nginx-only failure (not disk)", false, tags("nginx"), tags("disk", "app-log"))));
        m.put(4, List.of(
                h("pool-cpu", "Pool / CPU saturation misconfiguration", true, tags("cpu", "config"), tags()),
                h("db-downstream", "Database downstream overload", false, tags("db"), tags("cpu", "config")),
                h("bad-deploy", "Recent deploy regression", false, tags("app-log"), tags("config", "cpu"))));
        m.put(5, List.of(
                h("wrong-config", "Wrong API URL / config not reloaded", true, tags("config", "env", "app-log"), tags()),
                h("upstream-api", "External API outage", false, tags("app-log"), tags("config", "env")),
                h("app-crash", "App process crash", false, tags("app-service"), tags("config", "env"))));
        m.put(6, List.of(
                h("rds-sg", "RDS / SG network block on 3306", true, tags("db-port", "sg"), tags()),
                h("db-auth", "DB authentication failure", false, tags("db-auth"), tags("db-port")),
                h("app-layer", "App misconfiguration (not network)", false, tags("app-service"), tags("db-port", "sg"))));
        m.put(7, List.of(
                h("db-auth", "DB password / credential drift", true, tags("db-auth", "config"), tags()),
                h("network-db", "Network block to database", false, tags("db-port"), tags("db-auth")),
                h("app-restart", "App needs restart only", false, tags("app-service"), tags("db-auth", "config"))));
        m.put(8, List.of(
                h("dns-ip", "DNS / public IP mismatch", true, tags("dns", "ec2", "curl-ext"), tags()),
                h("network-path", "Network path block", false, tags("sg", "nacl"), tags("dns", "ec2")),
                h("app-down", "Application not listening", false, tags("app-service", "curl-app"), tags("dns", "ec2"))));
        m.put(9, List.of(
                h("nginx-upstream", "Nginx upstream wrong port", true, tags("nginx-conf", "nginx-log", "ports"), tags()),
                h("app-down", "App not running on 8080", false, tags("app-service", "process"), tags("nginx-conf", "ports")),
                h("sg-block", "Security group blocking traffic", false, tags("sg"), tags("nginx-conf", "curl-app"))));
        m.put(10, List.of(
                h("alb-health", "ALB health path / nginx upstream", true, tags("health", "alb", "nginx-conf"), tags()),
                h("app-down", "App process down", false, tags("app-service", "process"), tags("health", "curl-app")),
                h("cpu-spike", "CPU saturation (misleading)", false, tags("cpu"), tags("health", "alb", "nginx-conf"))));
        m.put(11, List.of(
                h("iam-s3", "IAM + S3 bucket policy", true, tags("iam", "s3", "app-log"), tags()),
                h("app-bug", "Application code bug (not IAM)", false, tags("app-service"), tags("iam", "s3")),
                h("network-egress", "Outbound network block", false, tags("egress", "network"), tags("iam", "s3"))));
        m.put(12, List.of(
                h("s3-iam", "S3 bucket + IAM dual policy", true, tags("s3", "iam"), tags()),
                h("app-role", "Wrong instance role attached", false, tags("iam"), tags("s3")),
                h("kms", "KMS / encryption policy (red herring)", false, tags("app-log"), tags("s3", "iam"))));
        m.put(13, List.of(
                h("nat-egress", "NAT route / private egress", true, tags("network", "egress"), tags()),
                h("sg-inbound", "Inbound SG mischange", false, tags("sg"), tags("network", "egress")),
                h("app-timeout", "App timeout (not egress)", false, tags("app-service"), tags("egress", "network"))));
        m.put(14, List.of(
                h("docker-port", "Docker port mapping / publish", true, tags("docker", "ports"), tags()),
                h("app-container", "Container app down", false, tags("app-service"), tags("docker", "ports")),
                h("host-nginx", "Host nginx conflict", false, tags("nginx"), tags("docker", "ports"))));
        m.put(15, List.of(
                h("pool-exhaust", "Connection pool exhaustion", true, tags("db", "app-log", "cpu"), tags()),
                h("cpu-only", "CPU spike primary cause", false, tags("cpu"), tags("db", "app-log")),
                h("bad-deploy", "Deploy regression", false, tags("app-log"), tags("db", "config"))));
        m.put(16, List.of(
                h("nginx-stopped", "Nginx / edge proxy stopped", true, tags("nginx", "curl-app"), tags()),
                h("app-down", "App JVM down", false, tags("app-service", "process"), tags("curl-app", "nginx")),
                h("network", "Network / SG block", false, tags("sg", "curl-ext"), tags("nginx", "curl-app"))));
        m.put(17, List.of(
                h("sg-http", "Security group HTTP block", true, tags("sg", "curl-ext"), tags()),
                h("nacl", "NACL block (not SG)", false, tags("nacl"), tags("sg")),
                h("app-down", "App not listening", false, tags("app-service"), tags("sg", "curl-ext"))));
        m.put(18, List.of(
                h("sg-regression", "SG rule regression", true, tags("sg", "curl-ext"), tags()),
                h("nacl", "NACL misconfiguration", false, tags("nacl"), tags("sg")),
                h("app-down", "Application failure", false, tags("app-service"), tags("sg"))));
        m.put(19, List.of(
                h("app-stopped", "App service stopped / crashed", true, tags("app-service", "curl-app"), tags()),
                h("nginx", "Nginx edge failure", false, tags("nginx"), tags("app-service", "curl-app")),
                h("disk", "Disk pressure secondary", false, tags("disk"), tags("app-service"))));
        m.put(20, List.of(
                h("disk-pressure", "Disk / log pressure", true, tags("disk", "app-log"), tags()),
                h("app-only", "App failure without disk", false, tags("app-service"), tags("disk")),
                h("deploy", "Bad deployment", false, tags("app-log"), tags("disk", "app-log"))));
        return m;
    }

    private static CompetingHypothesis h(String id, String label, boolean root,
                                         Set<String> support, Set<String> refute) {
        return new CompetingHypothesis(id, label, support, refute, root);
    }

    private static Set<String> tags(String... t) {
        return Set.of(t);
    }
}
