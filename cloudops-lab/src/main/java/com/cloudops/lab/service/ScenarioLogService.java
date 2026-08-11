package com.cloudops.lab.service;

import com.cloudops.lab.model.ServerState;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ScenarioLogService {

    public List<String> linesForScenario(int scenarioId, ServerState state) {
        if (state.isResolved()) {
            return List.of(
                    "[INFO]  2026-08-07 14:10:01 Incident recovery verified — SLO restored",
                    "[INFO]  2026-08-07 14:10:02 Health checks passing on all targets",
                    "[INFO]  2026-08-07 14:10:03 Traffic normalized (CloudWatch OK)");
        }
        List<String> lines = new ArrayList<>(baseLogs(scenarioId, state));
        if (scenarioId == 1 && !state.isExternalHttpPathOpen()) {
            lines.add(0, "[ERROR] 2026-08-07 10:03:21 Connection refused: 0.0.0.0:80 (ELB → EC2)");
            lines.add(1, "[WARN]  2026-08-07 10:03:22 Health check failed: target port 80 timeout after 30s");
            if (!state.isPort80Open()) {
                lines.add("[WARN]  2026-08-07 10:03:23 Security group has no inbound rule for tcp/80");
            }
            if (!state.isNaclAllowsInbound80()) {
                lines.add("[WARN]  2026-08-07 10:03:24 NACL acl-pub-1a DENY rule blocking HTTP");
            }
            if (!state.isPublicSubnetRouteViaIgw()) {
                lines.add("[WARN]  2026-08-07 10:03:25 Route table missing 0.0.0.0/0 → IGW");
            }
            if (!state.isEc2HasPublicIp()) {
                lines.add("[WARN]  2026-08-07 10:03:26 EC2 instance has no public IP in public subnet");
            }
        }
        return lines;
    }

    private List<String> baseLogs(int scenarioId, ServerState state) {
        return switch (scenarioId) {
            case 1 -> List.of(
                    "[INFO]  2026-08-07 14:00:01 Nginx listening on 0.0.0.0:80",
                    "[INFO]  2026-08-07 14:00:02 App health OK on 127.0.0.1:8080",
                    "[INFO]  2026-08-07 14:02:10 Localhost curl checks succeed");
            case 2 -> List.of(
                    "[ERROR] 2026-08-07 14:03:05 upstream prematurely closed connection",
                    "[ERROR] 2026-08-07 14:03:06 Application process terminated unexpectedly",
                    "[WARN]  2026-08-07 14:03:07 Nginx proxy to 127.0.0.1:8080 failed");
            case 3 -> List.of(
                    "[ERROR] 2026-08-07 14:02:01 Write failed: No space left on device",
                    "[ERROR] 2026-08-07 14:02:02 Failed to rotate /var/log/application.log",
                    "[WARN]  2026-08-07 14:02:05 DiskUtilization 100% (CloudWatch)",
                    "[ERROR] 2026-08-07 14:03:06 500 on POST /api/checkout");
            case 4 -> List.of(
                    "[WARN]  2026-08-07 14:01:10 GC pause 1200ms",
                    "[WARN]  2026-08-07 14:01:55 Thread pool queue depth high",
                    "[WARN]  2026-08-07 14:02:40 Request latency p99 > 4s",
                    "[INFO]  2026-08-07 14:03:01 PID 1234 java consuming 98% CPU");
            case 5 -> List.of(
                    "[WARN]  2026-08-07 14:03:01 External API latency elevated",
                    "[ERROR] 2026-08-07 14:03:04 API connection failed: " + state.getApiBaseUrl(),
                    "[ERROR] 2026-08-07 14:03:06 Order sync job failed",
                    "[WARN]  2026-08-07 14:03:08 Retries exhausted for /api/orders");
            case 6 -> List.of(
                    "[ERROR] 2026-08-07 14:03:11 Connection timed out to database:3306",
                    "[WARN]  2026-08-07 14:03:12 HikariPool — connection is not available",
                    "[ERROR] 2026-08-07 14:03:15 GET /api/orders 500");
            case 7 -> List.of(
                    "[ERROR] 2026-08-07 14:03:11 Access denied for user 'appuser'@'10.0.1.50'",
                    "[WARN]  2026-08-07 14:03:12 Dashboard data load failed after login");
            case 8 -> List.of(
                    "[ERROR] 2026-08-07 14:03:01 DNS resolution failed for cloudops.local",
                    "[WARN]  2026-08-07 14:03:02 Route53 record points to stale IP");
            case 9 -> List.of(
                    "[ERROR] 2026-08-07 14:03:05 connect() failed (111: Connection refused) upstream",
                    "[ERROR] 2026-08-07 14:03:06 nginx: upstream http://127.0.0.1:" + state.getNginxUpstreamPort());
            case 10 -> List.of(
                    "[WARN]  2026-08-07 14:03:01 Target.FailedHealthChecks",
                    "[ERROR] 2026-08-07 14:03:02 ELB health check GET " + state.getHealthCheckPath() + " → 404");
            case 11 -> List.of(
                    "[ERROR] 2026-08-07 14:03:11 S3 GetObject: AccessDenied",
                    "[WARN]  2026-08-07 14:03:12 IAM role app-role missing S3 policy");
            case 12 -> List.of(
                    "[ERROR] 2026-08-07 14:03:11 403 Forbidden — bucket policy Deny app-role",
                    "[WARN]  2026-08-07 14:03:12 Static asset CDN miss rate elevated");
            case 13 -> List.of(
                    "[ERROR] 2026-08-07 14:03:11 Package install failed: network unreachable",
                    "[WARN]  2026-08-07 14:03:12 Private subnet missing NAT route");
            case 14 -> List.of(
                    "[WARN]  2026-08-07 14:03:01 docker-proxy listening on :" + state.getDockerHostPort(),
                    "[ERROR] 2026-08-07 14:03:05 Connection timed out to host port 8080");
            case 15 -> List.of(
                    "[ERROR] 2026-08-07 14:03:11 Connection pool exhausted",
                    "[ERROR] 2026-08-07 14:03:12 Timeout waiting for database connection",
                    "[WARN]  2026-08-07 14:03:13 CPU 78% after deployment",
                    "[ERROR] 2026-08-07 14:03:15 502 from ALB");
            default -> List.of(
                    "[ERROR] 2026-08-07 14:03:11 Request processing failed",
                    "[WARN]  2026-08-07 14:03:12 Retrying downstream dependency");
        };
    }
}
