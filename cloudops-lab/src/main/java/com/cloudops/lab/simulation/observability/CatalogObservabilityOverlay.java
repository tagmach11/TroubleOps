package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.simulation.timeline.TimelineEventDef;

import java.time.Instant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * INFRA_SCALE catalog missions (31–50) reuse engines but need distinct observability narratives.
 */
public final class CatalogObservabilityOverlay {

    public record Overlay(
            int catalogId,
            String dashboardName,
            String description,
            List<String> extraLogLines,
            List<TimelineEventDef> timelineEvents,
            String runbookNote
    ) {
    }

    private static final Map<Integer, Overlay> BY_CATALOG = new LinkedHashMap<>();

    static {
        put(31, "Shop-ALB-Partial", "3-target TG: 1 unhealthy — nginx upstream drift on i-0shop03",
                List.of("[ERROR] 2026-08-07 14:03:40 upstream 10.0.1.33:8080 refused — only checkout TG member",
                        "[WARN]  2026-08-07 14:03:41 Intermittent 503 on /checkout (1/3 targets)"),
                "Compare target health per AZ; nginx upstream must match app port on each instance.",
                timeline(1, "slack", "#shop-incidents: 결제만 간헐 503 — TG 3대 중 1 unhealthy"));
        put(32, "Ecommerce-ASG-Scale", "ASG scale-out failed — remaining instances pool exhausted",
                List.of("[ERROR] 2026-08-07 14:04:02 ASG LaunchFailure: insufficient capacity",
                        "[ERROR] 2026-08-07 14:04:05 HikariPool exhausted on surviving nodes"),
                "Verify ASG activity history + DB pool on surviving instances.",
                timeline(2, "pager", "ALERT: HealthyHostCount dropped while RequestCount rising"));
        put(33, "Peak-Traffic-5xx", "Traffic spike: 5xx 2%→18% — CPU and pool saturation",
                List.of("[ERROR] 2026-08-07 14:04:00 5xx rate 18% — p99 latency 8.2s",
                        "[WARN]  2026-08-07 14:04:01 CPU 94% on api-asg while pool wait queue > 200"),
                "Cross-graph 5xx · RT · CPU; check pool before scaling out.",
                timeline(0, "pager", "ALERT: HTTPCode_Target_5XX_Count spike at 14:04"),
                timeline(3, "change", "NOTE: No deploy — correlate 5xx cross-graph with CPU and pool metrics"));
        put(34, "Order-Mesh-Pool", "Web + worker tier share pool=5 — retry storm",
                List.of("[ERROR] 2026-08-07 14:03:55 Timeout waiting for connection from pool (worker-tier)",
                        "[ERROR] 2026-08-07 14:03:56 Order API 500 across all pods"),
                "Inspect pool config on all tiers; retry storm amplifies exhaustion.",
                timeline(1, "slack", "#order-mesh: API slow/500 — pool exhausted on web+worker"));
        put(35, "Catalog-Redis-Fallback", "Redis down — cache miss storm hits DB",
                List.of("[ERROR] 2026-08-07 14:03:30 RedisConnectionException: Connection refused",
                        "[WARN]  2026-08-07 14:03:31 Cache miss rate 99% — DB connections surging"),
                "Confirm Redis health first; DB pool spike is secondary symptom.",
                timeline(2, "pager", "ALERT: RDS DatabaseConnections approaching limit"));
        put(36, "K8s-Prod-Pods", "Multi-node host port publish drift",
                List.of("[ERROR] 2026-08-07 14:03:12 Pod sandbox: hostPort 8080 already allocated",
                        "[WARN]  2026-08-07 14:03:13 Only AZ-a nodes serving traffic"),
                "kubectl get pods -o wide; verify hostPort vs node capacity.",
                timeline(0, "slack", "#k8s-prod: partial AZ timeout — DaemonSet port conflict"));
        put(37, "Multi-AZ-NAT", "AZ-b worker subnet NAT/NACL regression",
                List.of("[ERROR] 2026-08-07 14:03:08 webhook POST failed: connection timed out (AZ-b only)",
                        "[WARN]  2026-08-07 14:03:09 NAT Gateway metrics flat in ap-northeast-2b"),
                "Compare NAT route tables and NACL between AZs.",
                timeline(1, "pager", "ALERT: ErrorPortAllocation on nat-gw-2b"));
        put(38, "Order-Queue-Lag", "Queue backlog — consumer calling staging API",
                List.of("[ERROR] 2026-08-07 14:05:00 Consumer HTTP 500 to staging-api.internal",
                        "[WARN]  2026-08-07 14:05:01 ApproximateNumberOfMessagesVisible: 84200"),
                "Check consumer env + queue depth; staging URL in prod consumer.",
                timeline(4, "change", "DEPLOY: consumer env API_BASE_URL regression ~14:02"));
        put(39, "Release-Pipeline-502", "Canary deploy → pool+CPU regression",
                List.of("[ERROR] 2026-08-07 14:04:10 502 rate 22% — 5 min post-deploy",
                        "[WARN]  2026-08-07 14:04:11 Canary v2.4.2 pool max=5 unchanged"),
                "Align deploy marker with 5xx spike; rollback vs pool fix.",
                timeline(5, "change", "DEPLOY: api-service v2.4.2 canary ~14:04"));
        put(40, "Payment-Mesh-Egress", "Payment→settlement HTTPS egress blocked",
                List.of("[ERROR] 2026-08-07 14:03:45 settlement.internal:443 connection timed out",
                        "[WARN]  2026-08-07 14:03:46 Payment svc OK — settlement tier unreachable only"),
                "Trace private tier HTTPS egress and NAT path.",
                timeline(0, "pager", "ALERT: NAT egress errors on payment subnet"));
        put(41, "Core-Disk-Cascade", "Disk full cascade — web tier 500",
                List.of("[ERROR] 2026-08-07 14:03:02 Write failed: No space left on device (/var/log)",
                        "[ERROR] 2026-08-07 14:03:06 nginx: cannot write error log — cascade to 500"),
                "df -h on app nodes; disk full triggers LB unhealthy chain.",
                timeline(1, "slack", "#core-web: region-wide 500 — disk full on app tier"));
        put(42, "Prod-DB-98pct", "CPU normal but DB connections 98%",
                List.of("[WARN]  2026-08-07 14:06:00 CloudWatch: CPUUtilization 42% (normal)",
                        "[ERROR] 2026-08-07 14:06:01 RDS DatabaseConnections 98/100"),
                "Do not scale CPU — inspect pool leaks and long transactions.",
                timeline(0, "pager", "ALERT: DatabaseConnections > 95% — CPU normal"));
        put(43, "RDS-Mesh-SG", "Multi-tier DB timeout + SG regression",
                List.of("[ERROR] 2026-08-07 14:03:11 Connection timed out to database:3306 (3 tiers)",
                        "[WARN]  2026-08-07 14:03:12 RDS SG inbound 3306 removed from app SG"),
                "RDS SG + connection count; multi-app blast radius.",
                timeline(0, "slack", "#incidents: user reports surging — DB timeout all tiers"));
        put(44, "Global-DNS-DR", "DNS DR failover — stale IP at edge PoPs",
                List.of("[ERROR] 2026-08-07 14:03:04 DNS resolution failed for api.global.example",
                        "[WARN]  2026-08-07 14:03:05 Edge PoP still resolving pre-failover A record"),
                "dig from multiple regions; compare Route53 vs resolver cache.",
                timeline(2, "change", "NOTE: Route53 failover trigger ~14:02 — TTL not expired at edge"));
        put(45, "CDN-Origin-403", "CDN origin S3/IAM chain 403",
                List.of("[ERROR] 2026-08-07 14:03:20 S3 GetObject 403 for assets-bucket",
                        "[ERROR] 2026-08-07 14:03:21 CloudFront origin error rate 100%"),
                "IAM role on origin + bucket policy; CDN origin path.",
                timeline(0, "pager", "ALERT: Origin 403 on static assets"));
        put(46, "VPC-Peering-Auth", "Peering path blocked — shared auth unreachable",
                List.of("[ERROR] 2026-08-07 14:03:33 auth.shared.internal:443 no route to host",
                        "[WARN]  2026-08-07 14:03:34 VPC peering route missing for 10.1.0.0/16"),
                "Peering routes + NACL on shared services VPC.",
                timeline(1, "pager", "ALERT: cross-VPC auth service unreachable"));
        put(47, "Incident-47-Timeline", "Production timeline: 14:03 report → 14:04 5xx 28%",
                List.of("[ERROR] 2026-08-07 14:04:00 HTTP 502 rate 28% — CPU still normal",
                        "[INFO]  2026-08-07 14:03:00 T+0 customer reports checkout failure"),
                "Follow incident timeline; correlate deploy/change markers with 5xx.",
                timeline(0, "pager", "ALERT: HTTP 5xx rate 28% at T+4m"),
                timeline(3, "slack", "#incidents: 14:03 신고 → 14:04 5xx spike — CPU 정상"));
        put(48, "Edge-AZ-Timeout", "Edge POP + public path AZ-specific timeout",
                List.of("[ERROR] 2026-08-07 14:03:21 Connection timed out to origin (region ap-northeast-2 only)",
                        "[WARN]  2026-08-07 14:03:22 ELB health OK — external path failing"),
                "Layer-by-layer public path; compare healthy internal vs external probe.",
                timeline(0, "slack", "#edge: one region connection timeout — multi-layer public path"));
        put(49, "Identity-Rotation", "Secrets rotation — multi-tier apps not restarted",
                List.of("[ERROR] 2026-08-07 14:03:16 Access denied for user 'appuser'@'10.0.2.10'",
                        "[WARN]  2026-08-07 14:03:17 Identity + API + worker tiers share stale DB secret"),
                "Rotation timestamp vs auth errors; restart all tiers using secret.",
                timeline(4, "change", "NOTE: Secrets Manager rotation completed ~14:01 — no rolling restart"));
        put(50, "Production-War-Room", "War room — public path + timeline pressure",
                List.of("[ERROR] 2026-08-07 14:05:00 External health probe timeout — executive portal",
                        "[WARN]  2026-08-07 14:05:01 On-call bridge: correlate SG/NACL/route/public IP"),
                "War-room checklist: alarm → metric → logs → network layers under time pressure.",
                timeline(0, "pager", "ALERT: Executive portal unreachable"),
                timeline(5, "slack", "#war-room: 14:05 bridge open — production cascade"));
    }

    private CatalogObservabilityOverlay() {
    }

    public static Optional<Overlay> forCatalog(int catalogId) {
        if (catalogId < 31 || catalogId > 50) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_CATALOG.get(catalogId));
    }

    public static DashboardDefinitionRegistry.DashboardDefinition applyDashboard(
            int catalogId,
            DashboardDefinitionRegistry.DashboardDefinition base) {
        return forCatalog(catalogId).map(o -> {
            List<DashboardDefinitionRegistry.DashboardWidget> widgets = new ArrayList<>();
            for (DashboardDefinitionRegistry.DashboardWidget w : base.widgets()) {
                if ("text".equals(w.type()) && o.runbookNote() != null && !o.runbookNote().isBlank()) {
                    String merged = w.text() != null && !w.text().isBlank()
                            ? w.text() + " · " + o.runbookNote()
                            : o.runbookNote();
                    widgets.add(new DashboardDefinitionRegistry.DashboardWidget(
                            w.id(), w.type(), w.title(), w.namespace(), w.metricName(), w.internalKey(),
                            w.alarmName(), w.logGroup(), w.logsPreset(), merged, w.crossKeys()));
                } else {
                    widgets.add(w);
                }
            }
            return new DashboardDefinitionRegistry.DashboardDefinition(
                    o.dashboardName(), o.description(), widgets);
        }).orElse(base);
    }

    public static void appendLogs(GameStateService.SessionState session) {
        forCatalog(session.scenarioId).ifPresent(o -> appendLines(session, o.extraLogLines()));
    }

    private static void appendLines(GameStateService.SessionState session, List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        Map<String, List<LogEventRecord>> streams = session.logStore
                .computeIfAbsent(LogSeedLibrary.GROUP_APP, g -> new LinkedHashMap<>());
        List<LogEventRecord> events = streams.computeIfAbsent(LogSeedLibrary.STREAM_APP, s -> new ArrayList<>());
        long id = session.nextLogEventId;
        int offset = 0;
        for (String msg : lines) {
            long ts = Instant.parse("2026-08-07T14:00:00Z").plusSeconds(180 + offset * 30L).toEpochMilli();
            events.add(new LogEventRecord(id++, ts, ts + 60, msg));
            offset++;
        }
        session.nextLogEventId = id;
    }

    public static List<TimelineEventDef> mergeTimeline(int catalogId, int engineId,
                                                       List<TimelineEventDef> engineEvents) {
        Optional<Overlay> overlay = forCatalog(catalogId);
        if (overlay.isEmpty()) {
            return engineEvents;
        }
        List<TimelineEventDef> merged = new ArrayList<>(engineEvents);
        merged.addAll(overlay.get().timelineEvents());
        merged.sort((a, b) -> {
            int c = Integer.compare(a.atMinute(), b.atMinute());
            return c != 0 ? c : a.channel().compareTo(b.channel());
        });
        return merged;
    }

    private static void put(int id, String dashName, String desc, List<String> logs,
                            String runbook, TimelineEventDef... timelineEvents) {
        BY_CATALOG.put(id, new Overlay(id, dashName, desc, logs, List.of(timelineEvents), runbook));
    }

    private static TimelineEventDef timeline(int min, String channel, String msg) {
        return new TimelineEventDef(min, channel, msg);
    }
}
