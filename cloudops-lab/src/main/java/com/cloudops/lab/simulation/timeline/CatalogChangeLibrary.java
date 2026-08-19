package com.cloudops.lab.simulation.timeline;

import com.cloudops.lab.simulation.observability.CatalogObservabilityOverlay;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Phase 8 — catalog-specific recent-change markers (deploy/config/rotation) for missions 1–30.
 */
public final class CatalogChangeLibrary {

    private static final Map<Integer, TimelineEventDef> BY_CATALOG = new LinkedHashMap<>();

    static {
        put(1, 4, "CHANGE: weekend SG hardening — inbound :80 removed from web-sg");
        put(2, 3, "NOTE: app.service entered failed state after OOM ~T+3m");
        put(3, 4, "NOTE: log rotation job failed — disk crossed 95%");
        put(4, 5, "DEPLOY: max_pool_size=5 left unchanged in prod datasource.yml");
        put(5, 4, "DEPLOY: API_BASE_URL still points at staging in manifest");
        put(6, 3, "CHANGE: RDS SG inbound 3306 removed for app tier");
        put(7, 2, "NOTE: DB password rotated 14:01 — JVM not restarted");
        put(8, 4, "CHANGE: EC2 replace — Route53 A record stale");
        put(9, 4, "DEPLOY: nginx upstream port drift to 8081");
        put(10, 3, "NOTE: application.log filled disk — cascade to nginx/app");
        put(11, 4, "CONFIG: max_pool_size=5 under peak load");
        put(12, 3, "CHANGE: RDS SG regression on web-sg egress 3306");
        put(13, 2, "NOTE: Secrets Manager rotation — app still on old secret");
        put(14, 4, "CHANGE: DNS A record not updated after instance refresh");
        put(15, 5, "DEPLOY: nginx upstream 8081 + ALB health path /healthcheck");
        put(16, 4, "CHANGE: public path regression (SG/NACL/route/public IP)");
        put(17, 3, "DEPLOY: IAM role policy removed from app-role");
        put(18, 3, "CHANGE: S3 bucket policy Deny for app-role");
        put(19, 4, "CHANGE: private subnet route missing NAT gateway");
        put(20, 5, "DEPLOY: canary v2.4.2 — pool regression");
        put(21, 4, "DEPLOY: Docker host port published as 8081");
        put(22, 3, "NOTE: nginx stopped — app unreachable via proxy");
        put(23, 4, "CHANGE: RDS SG closed after maintenance window");
        put(24, 5, "DEPLOY: blue/green cutover — new TG unhealthy");
        put(25, 4, "CHANGE: DNS failover — edge still on old IP");
        put(26, 5, "DEPLOY: peak traffic — pool+CPU saturation");
        put(27, 3, "CHANGE: S3 bucket Deny for CDN origin role");
        put(28, 4, "DEPLOY: K8s DaemonSet hostPort conflict");
        put(29, 2, "NOTE: credential rotation without rolling restart");
        put(30, 5, "CHANGE: multi-layer public path under exec pressure");
    }

    private CatalogChangeLibrary() {
    }

    public static List<TimelineEventDef> merge(int catalogId, List<TimelineEventDef> base) {
        if (catalogId >= 31) {
            return base;
        }
        Optional<TimelineEventDef> extra = Optional.ofNullable(BY_CATALOG.get(catalogId));
        if (extra.isEmpty()) {
            return base;
        }
        List<TimelineEventDef> merged = new ArrayList<>(base);
        merged.add(extra.get());
        merged.sort((a, b) -> Integer.compare(a.atMinute(), b.atMinute()));
        return merged;
    }

    public static List<Map<String, Object>> recentChangesFor(int catalogId, int simulationMinute) {
        List<Map<String, Object>> rows = new ArrayList<>();
        TimelineEventDef def = BY_CATALOG.get(catalogId);
        if (def != null && def.atMinute() <= simulationMinute) {
            rows.add(row(def));
        }
        if (catalogId >= 31) {
            CatalogObservabilityOverlay.forCatalog(catalogId).ifPresent(o ->
                    o.timelineEvents().stream()
                            .filter(e -> "change".equals(e.channel()) && e.atMinute() <= simulationMinute)
                            .map(CatalogChangeLibrary::row)
                            .forEach(rows::add));
        }
        return rows;
    }

    private static Map<String, Object> row(TimelineEventDef def) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("atMinute", def.atMinute());
        m.put("channel", def.channel());
        m.put("message", def.message());
        m.put("label", formatLabel(def));
        return m;
    }

    private static String formatLabel(TimelineEventDef def) {
        return "T+" + def.atMinute() + "m · " + def.message();
    }

    private static void put(int catalogId, int minute, String message) {
        BY_CATALOG.put(catalogId, new TimelineEventDef(minute, "change", message));
    }
}
