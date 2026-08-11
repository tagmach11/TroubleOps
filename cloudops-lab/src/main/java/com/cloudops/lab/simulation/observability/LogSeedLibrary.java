package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.ServerState;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Initial log events per engine and log group (Phase 3 seed data).
 */
public final class LogSeedLibrary {

    public static final String GROUP_APP = "/aws/ec2/cloudops-app";
    public static final String GROUP_NGINX_ACCESS = "/aws/nginx/access";
    public static final String GROUP_NGINX_ERROR = "/aws/nginx/error";
    public static final String GROUP_RDS = "/aws/rds/error";

    public static final String STREAM_APP = "i-0cloudops01/application.log";
    public static final String STREAM_NGINX_ACCESS = "prod-alb/access.log";
    public static final String STREAM_NGINX_ERROR = "prod-alb/error.log";
    public static final String STREAM_RDS = "db-prod-01/error.log";

    private static final Instant BASE = Instant.parse("2026-08-07T14:00:00Z");

    private LogSeedLibrary() {
    }

    public static Map<String, Map<String, List<LogEventRecord>>> seed(int engineId, ServerState state, long startId) {
        Map<String, Map<String, List<LogEventRecord>>> store = new LinkedHashMap<>();
        long id = startId;

        id = put(store, GROUP_APP, STREAM_APP, id, appMessages(engineId, state));
        id = put(store, GROUP_NGINX_ERROR, STREAM_NGINX_ERROR, id, nginxErrorMessages(engineId, state));
        id = put(store, GROUP_NGINX_ACCESS, STREAM_NGINX_ACCESS, id, nginxAccessMessages());
        if (hasRds(engineId)) {
            put(store, GROUP_RDS, STREAM_RDS, id, rdsMessages(engineId, state));
        }
        return store;
    }

    private static boolean hasRds(int engineId) {
        return engineId == 6 || engineId == 7 || engineId == 15 || engineId == 4;
    }

    private static long put(Map<String, Map<String, List<LogEventRecord>>> store,
                            String group, String stream, long id, List<String> messages) {
        List<LogEventRecord> events = new ArrayList<>();
        int offset = -messages.size();
        for (String msg : messages) {
            long ts = BASE.plusSeconds((offset + messages.size()) * 60L).toEpochMilli();
            events.add(new LogEventRecord(id++, ts, ts + 120, msg));
            offset++;
        }
        store.computeIfAbsent(group, g -> new LinkedHashMap<>()).put(stream, events);
        return id;
    }

    private static List<String> appMessages(int engineId, ServerState state) {
        List<String> lines = new ArrayList<>(switch (engineId) {
            case 1 -> List.of(
                    "[INFO]  2026-08-07 14:00:01 Nginx listening on 0.0.0.0:80",
                    "[INFO]  2026-08-07 14:00:02 App health OK on 127.0.0.1:8080",
                    "[INFO]  2026-08-07 14:01:00 Health endpoint 200 OK",
                    "[INFO]  2026-08-07 14:02:10 Localhost curl checks succeed",
                    "[WARN]  2026-08-07 14:02:55 ELB health probe latency elevated",
                    "[ERROR] 2026-08-07 14:03:21 Connection refused: 0.0.0.0:80 (ELB → EC2)",
                    "[WARN]  2026-08-07 14:03:22 Health check failed: target port 80 timeout",
                    "[WARN]  2026-08-07 14:03:23 Inbound traffic to instance appears blocked",
                    "[WARN]  2026-08-07 14:03:24 Path from load balancer to instance may be blocked",
                    "[WARN]  2026-08-07 14:03:25 Instance cannot reach internet gateway route",
                    "[WARN]  2026-08-07 14:03:26 External clients cannot reach instance on HTTP");
            case 2 -> List.of(
                    "[INFO]  2026-08-07 14:00:05 Spring Boot started on port 8080",
                    "[INFO]  2026-08-07 14:01:12 GET /health 200",
                    "[WARN]  2026-08-07 14:02:40 GC pause 450ms",
                    "[ERROR] 2026-08-07 14:03:05 upstream prematurely closed connection",
                    "[ERROR] 2026-08-07 14:03:06 Application process terminated unexpectedly",
                    "[WARN]  2026-08-07 14:03:07 Nginx proxy to 127.0.0.1:8080 failed",
                    "[ERROR] 2026-08-07 14:03:08 systemd: app.service entered failed state",
                    "[INFO]  2026-08-07 14:03:09 Last successful request 14:02:58",
                    "[ERROR] 2026-08-07 14:03:10 POST /api/orders 502",
                    "[WARN]  2026-08-07 14:03:11 Retry scheduler backing off");
            case 3 -> diskFullLines();
            case 4 -> poolCpuLines();
            case 5 -> List.of(
                    "[INFO]  2026-08-07 14:00:00 Order sync job scheduled",
                    "[WARN]  2026-08-07 14:02:30 External API latency elevated",
                    "[ERROR] 2026-08-07 14:03:01 API connection failed: " + state.getApiBaseUrl(),
                    "[ERROR] 2026-08-07 14:03:04 Order sync job failed",
                    "[WARN]  2026-08-07 14:03:06 Retries exhausted for /api/orders",
                    "[ERROR] 2026-08-07 14:03:08 GET /api/orders 500",
                    "[INFO]  2026-08-07 14:03:09 Env API_BASE_URL=" + state.getApiBaseUrl(),
                    "[WARN]  2026-08-07 14:03:10 Circuit breaker half-open",
                    "[ERROR] 2026-08-07 14:03:11 Checkout flow aborted",
                    "[INFO]  2026-08-07 14:03:12 Awaiting operator intervention");
            case 6 -> dbTimeoutLines();
            case 7 -> dbAuthLines();
            case 8 -> dnsLines();
            case 9 -> nginxUpstreamLines(state);
            case 10 -> albHealthLines(state);
            case 11, 12 -> s3Lines(engineId);
            case 13 -> natLines();
            case 14 -> dockerLines(state);
            case 15 -> poolDeployLines();
            case 16 -> nginxDownLines();
            case 17 -> sgLines();
            case 18 -> httpsSgLines();
            case 19 -> appDownLines();
            case 20 -> diskAppLines();
            default -> genericLines();
        });
        return lines;
    }

    private static List<String> diskFullLines() {
        return List.of(
                "[INFO]  2026-08-07 14:00:02 Log rotation scheduled",
                "[WARN]  2026-08-07 14:01:40 Disk usage 92%",
                "[ERROR] 2026-08-07 14:02:01 Write failed: No space left on device",
                "[ERROR] 2026-08-07 14:02:02 Failed to rotate /var/log/application.log",
                "[WARN]  2026-08-07 14:02:05 DiskUtilization 100% (CloudWatch)",
                "[ERROR] 2026-08-07 14:02:50 Cannot create temp file",
                "[ERROR] 2026-08-07 14:03:02 nginx error log write failed",
                "[ERROR] 2026-08-07 14:03:04 app.service stop-sigterm",
                "[ERROR] 2026-08-07 14:03:06 500 on POST /api/checkout",
                "[WARN]  2026-08-07 14:03:08 Checkout queue stalled");
    }

    private static List<String> poolCpuLines() {
        return List.of(
                "[INFO]  2026-08-07 14:00:00 HikariPool started (max=5)",
                "[WARN]  2026-08-07 14:01:10 GC pause 1200ms",
                "[WARN]  2026-08-07 14:01:55 Thread pool queue depth high",
                "[WARN]  2026-08-07 14:02:40 Request latency p99 > 4s",
                "[INFO]  2026-08-07 14:03:01 PID 1234 java consuming 98% CPU",
                "[ERROR] 2026-08-07 14:03:05 Timeout waiting for connection from pool",
                "[WARN]  2026-08-07 14:03:07 Active threads: 198",
                "[ERROR] 2026-08-07 14:03:09 GET /api/search 504",
                "[WARN]  2026-08-07 14:03:10 config max_pool_size=5",
                "[ERROR] 2026-08-07 14:03:11 Pool exhausted — consider increasing max_pool_size");
    }

    private static List<String> dbTimeoutLines() {
        return List.of(
                "[INFO]  2026-08-07 14:00:00 DB pool idle connections: 8",
                "[WARN]  2026-08-07 14:02:20 Slow query on orders table",
                "[ERROR] 2026-08-07 14:03:11 Connection timed out to database:3306",
                "[WARN]  2026-08-07 14:03:12 HikariPool — connection is not available",
                "[ERROR] 2026-08-07 14:03:15 GET /api/orders 500",
                "[ERROR] 2026-08-07 14:03:16 Communications link failure",
                "[WARN]  2026-08-07 14:03:17 SG may block mysql from app tier",
                "[INFO]  2026-08-07 14:03:18 Retrying connection (attempt 3)",
                "[ERROR] 2026-08-07 14:03:19 Checkout rollback initiated",
                "[WARN]  2026-08-07 14:03:20 ALB 5xx rate increasing");
    }

    private static List<String> dbAuthLines() {
        return List.of(
                "[INFO]  2026-08-07 14:00:00 Auth filter initialized",
                "[ERROR] 2026-08-07 14:03:11 Access denied for user 'appuser'@'10.0.1.50'",
                "[WARN]  2026-08-07 14:03:12 Dashboard data load failed after login",
                "[ERROR] 2026-08-07 14:03:13 SQLException: Access denied",
                "[WARN]  2026-08-07 14:03:14 Password in config may be stale",
                "[INFO]  2026-08-07 14:03:15 JVM did not reload db_password",
                "[ERROR] 2026-08-07 14:03:16 Session invalidate storm",
                "[WARN]  2026-08-07 14:03:17 Login failure rate 34%",
                "[ERROR] 2026-08-07 14:03:18 POST /login 500",
                "[INFO]  2026-08-07 14:03:19 Awaiting credential rotation");
    }

    private static List<String> dnsLines() {
        return List.of(
                "[ERROR] 2026-08-07 14:03:01 DNS resolution failed for cloudops.local",
                "[WARN]  2026-08-07 14:03:02 Route53 record points to stale IP",
                "[INFO]  2026-08-07 14:03:03 Expected A record → 54.239.100.42",
                "[ERROR] 2026-08-07 14:03:04 Health check NXDOMAIN",
                "[WARN]  2026-08-07 14:03:05 CDN origin lookup failed",
                "[INFO]  2026-08-07 14:03:06 Last deploy changed public IP",
                "[ERROR] 2026-08-07 14:03:07 External monitor probe failed",
                "[WARN]  2026-08-07 14:03:08 TTL not yet expired on old record",
                "[ERROR] 2026-08-07 14:03:09 Mobile clients report DNS failure",
                "[INFO]  2026-08-07 14:03:10 Run dig + trace for confirmation");
    }

    private static List<String> nginxUpstreamLines(ServerState state) {
        return List.of(
                "[ERROR] 2026-08-07 14:03:05 connect() failed (111: Connection refused) upstream",
                "[ERROR] 2026-08-07 14:03:06 nginx: upstream http://127.0.0.1:" + state.getNginxUpstreamPort(),
                "[WARN]  2026-08-07 14:03:07 App listening on 8080 but proxy targets wrong port",
                "[INFO]  2026-08-07 14:03:08 ss shows java on :8080",
                "[ERROR] 2026-08-07 14:03:09 GET / 502",
                "[WARN]  2026-08-07 14:03:10 reload required after upstream change",
                "[INFO]  2026-08-07 14:03:11 cat sites-enabled/app.conf for upstream",
                "[ERROR] 2026-08-07 14:03:12 POST /api/cart 502",
                "[WARN]  2026-08-07 14:03:13 ELB target unhealthy",
                "[INFO]  2026-08-07 14:03:14 Fix upstream then systemctl restart nginx");
    }

    private static List<String> albHealthLines(ServerState state) {
        return List.of(
                "[WARN]  2026-08-07 14:03:01 Target.FailedHealthChecks",
                "[ERROR] 2026-08-07 14:03:02 ELB health check GET " + state.getHealthCheckPath() + " → 404",
                "[INFO]  2026-08-07 14:03:03 Registered path /health returns 200 locally",
                "[WARN]  2026-08-07 14:03:04 Target group health check path mismatch",
                "[ERROR] 2026-08-07 14:03:05 nginx upstream port may be wrong",
                "[INFO]  2026-08-07 14:03:06 describe-target-health shows unhealthy",
                "[ERROR] 2026-08-07 14:03:07 503 from ALB",
                "[WARN]  2026-08-07 14:03:08 Intermittent recovery on wrong path",
                "[ERROR] 2026-08-07 14:03:09 Checkout success rate dropped",
                "[INFO]  2026-08-07 14:03:10 Align health path and upstream");
    }

    private static List<String> s3Lines(int engineId) {
        String extra = engineId == 12 ? "bucket policy Deny" : "IAM role missing S3 policy";
        return List.of(
                "[ERROR] 2026-08-07 14:03:11 S3 GetObject: AccessDenied",
                "[WARN]  2026-08-07 14:03:12 " + extra,
                "[ERROR] 2026-08-07 14:03:13 Static asset fetch failed",
                "[WARN]  2026-08-07 14:03:14 CDN origin 403 elevated",
                "[INFO]  2026-08-07 14:03:15 Role app-role in use",
                "[ERROR] 2026-08-07 14:03:16 SDK error Code: AccessDenied",
                "[WARN]  2026-08-07 14:03:17 Check iam list-attached-role-policies",
                "[ERROR] 2026-08-07 14:03:18 GET /assets/logo.png 500",
                "[INFO]  2026-08-07 14:03:19 Verify bucket policy + IAM",
                "[WARN]  2026-08-07 14:03:20 User-facing 403 on static bundle");
    }

    private static List<String> natLines() {
        return List.of(
                "[ERROR] 2026-08-07 14:03:11 Package install failed: network unreachable",
                "[WARN]  2026-08-07 14:03:12 Private subnet missing NAT route",
                "[INFO]  2026-08-07 14:03:13 apt/yum cannot reach repos",
                "[ERROR] 2026-08-07 14:03:14 HTTPS egress blocked",
                "[WARN]  2026-08-07 14:03:15 NACL outbound 443 DENY suspected",
                "[INFO]  2026-08-07 14:03:16 NAT gateway route missing in RTB",
                "[ERROR] 2026-08-07 14:03:17 Patch pipeline stalled",
                "[WARN]  2026-08-07 14:03:18 Security scanner offline",
                "[ERROR] 2026-08-07 14:03:19 External API unreachable from private tier",
                "[INFO]  2026-08-07 14:03:20 Check route tables and NACL egress");
    }

    private static List<String> dockerLines(ServerState state) {
        return List.of(
                "[WARN]  2026-08-07 14:03:01 docker-proxy listening on :" + state.getDockerHostPort(),
                "[ERROR] 2026-08-07 14:03:05 Connection timed out to host port 8080",
                "[INFO]  2026-08-07 14:03:06 Container app published on wrong host port",
                "[WARN]  2026-08-07 14:03:07 Expected publish 8080:8080",
                "[ERROR] 2026-08-07 14:03:08 curl localhost:8080 failed",
                "[INFO]  2026-08-07 14:03:09 docker ps shows PORTS mismatch",
                "[ERROR] 2026-08-07 14:03:10 ELB target timeout",
                "[WARN]  2026-08-07 14:03:11 Remap port mapping",
                "[ERROR] 2026-08-07 14:03:12 Health check failed",
                "[INFO]  2026-08-07 14:03:13 Restart app after docker remap");
    }

    private static List<String> poolDeployLines() {
        return List.of(
                "[INFO]  2026-08-07 14:02:50 Deploy api-service v2.4.1 started",
                "[ERROR] 2026-08-07 14:03:11 Connection pool exhausted",
                "[ERROR] 2026-08-07 14:03:12 Timeout waiting for database connection",
                "[WARN]  2026-08-07 14:03:13 CPU 78% after deployment",
                "[ERROR] 2026-08-07 14:03:15 502 from ALB",
                "[WARN]  2026-08-07 14:03:16 max_pool_size=5 in new build",
                "[ERROR] 2026-08-07 14:03:17 Threads blocked on pool.acquire",
                "[INFO]  2026-08-07 14:03:18 Consider rollback or increase pool",
                "[ERROR] 2026-08-07 14:03:19 POST /checkout 502",
                "[WARN]  2026-08-07 14:03:20 DB connections pegged at max");
    }

    private static List<String> nginxDownLines() {
        return List.of(
                "[INFO]  2026-08-07 14:00:01 App listening on 8080",
                "[ERROR] 2026-08-07 14:03:01 nginx.service inactive (dead)",
                "[WARN]  2026-08-07 14:03:02 ELB cannot reach :80",
                "[ERROR] 2026-08-07 14:03:03 Connection refused on 0.0.0.0:80",
                "[INFO]  2026-08-07 14:03:04 curl localhost:8080 returns 200",
                "[ERROR] 2026-08-07 14:03:05 GET / 502 from ALB",
                "[WARN]  2026-08-07 14:03:06 systemctl status nginx failed",
                "[INFO]  2026-08-07 14:03:07 App healthy — proxy layer down",
                "[ERROR] 2026-08-07 14:03:08 Health check via nginx failing",
                "[WARN]  2026-08-07 14:03:09 systemctl restart nginx required");
    }

    private static List<String> sgLines() {
        return List.of(
                "[WARN]  2026-08-07 14:03:01 ELB health probe timeout",
                "[ERROR] 2026-08-07 14:03:02 Connection timed out on port 80",
                "[INFO]  2026-08-07 14:03:03 Instance running, nginx active",
                "[WARN]  2026-08-07 14:03:04 No inbound tcp/80 on web-server-sg",
                "[ERROR] 2026-08-07 14:03:05 TargetConnectionErrorCount rising",
                "[INFO]  2026-08-07 14:03:06 curl from bastion to :80 fails",
                "[WARN]  2026-08-07 14:03:07 NACL and route OK",
                "[ERROR] 2026-08-07 14:03:08 Public IP assigned",
                "[INFO]  2026-08-07 14:03:09 check-sg for missing rule",
                "[WARN]  2026-08-07 14:03:10 Single SG rule omission");
    }

    private static List<String> httpsSgLines() {
        return List.of(
                "[ERROR] 2026-08-07 14:03:01 TLS handshake timeout on :443",
                "[WARN]  2026-08-07 14:03:02 HTTPS listener unhealthy",
                "[INFO]  2026-08-07 14:03:03 Certificate valid",
                "[ERROR] 2026-08-07 14:03:04 SG missing tcp/443",
                "[WARN]  2026-08-07 14:03:05 HTTP :80 OK, HTTPS failing",
                "[INFO]  2026-08-07 14:03:06 Mobile app uses HTTPS only",
                "[ERROR] 2026-08-07 14:03:07 503 on https://cloudops.local/",
                "[WARN]  2026-08-07 14:03:08 ALB listener 443 target timeout",
                "[INFO]  2026-08-07 14:03:09 Open SG 443 from 0.0.0.0/0",
                "[ERROR] 2026-08-07 14:03:10 Checkout redirect to HTTPS fails");
    }

    private static List<String> appDownLines() {
        return List.of(
                "[INFO]  2026-08-07 14:00:00 nginx active on :80",
                "[ERROR] 2026-08-07 14:03:05 upstream prematurely closed",
                "[ERROR] 2026-08-07 14:03:06 Application process not running",
                "[WARN]  2026-08-07 14:03:07 ps shows no java PID",
                "[ERROR] 2026-08-07 14:03:08 GET / 502",
                "[INFO]  2026-08-07 14:03:09 Last exit code 137",
                "[WARN]  2026-08-07 14:03:10 systemctl status app inactive",
                "[ERROR] 2026-08-07 14:03:11 ELB HTTPCode_ELB_502_Count",
                "[INFO]  2026-08-07 14:03:12 systemctl restart app",
                "[WARN]  2026-08-07 14:03:13 No OOM in dmesg");
    }

    private static List<String> diskAppLines() {
        return List.of(
                "[WARN]  2026-08-07 14:01:50 Disk 96% on /var/log",
                "[ERROR] 2026-08-07 14:02:01 Write failed: No space left on device",
                "[ERROR] 2026-08-07 14:02:02 Failed to rotate application.log",
                "[WARN]  2026-08-07 14:02:40 App stderr: cannot flush buffer",
                "[ERROR] 2026-08-07 14:03:01 app.service stop — disk full",
                "[INFO]  2026-08-07 14:03:02 nginx still running",
                "[ERROR] 2026-08-07 14:03:03 POST /api/write 500",
                "[WARN]  2026-08-07 14:03:04 truncate log or expand volume",
                "[ERROR] 2026-08-07 14:03:05 Checkout persistence failed",
                "[INFO]  2026-08-07 14:03:06 df -h shows 100% on /var");
    }

    private static List<String> genericLines() {
        return List.of(
                "[INFO]  2026-08-07 14:00:00 Service bootstrap complete",
                "[WARN]  2026-08-07 14:02:00 Latency SLO warning",
                "[ERROR] 2026-08-07 14:03:11 Request processing failed",
                "[WARN]  2026-08-07 14:03:12 Retrying downstream dependency",
                "[ERROR] 2026-08-07 14:03:13 GET /api/status 500",
                "[INFO]  2026-08-07 14:03:14 Investigate logs and metrics",
                "[WARN]  2026-08-07 14:03:15 Error budget burn",
                "[ERROR] 2026-08-07 14:03:16 ALB 5xx elevated",
                "[INFO]  2026-08-07 14:03:17 Correlate recent changes",
                "[WARN]  2026-08-07 14:03:18 On-call paged");
    }

    private static List<String> nginxErrorMessages(int engineId, ServerState state) {
        return List.of(
                "2026/08/07 14:00:10 [notice] nginx/1.24.0 start",
                "2026/08/07 14:02:55 [warn] upstream response delayed",
                "2026/08/07 14:03:05 [error] upstream connect failed, upstream: \"http://127.0.0.1:"
                        + state.getNginxUpstreamPort() + "/\"",
                "2026/08/07 14:03:06 [error] connect() failed (111: Connection refused)",
                "2026/08/07 14:03:07 [warn] server: cloudops.local, request: GET /",
                "2026/08/07 14:03:08 [error] upstream prematurely closed",
                "2026/08/07 14:03:09 [warn] *1024 upstream timed out",
                "2026/08/07 14:03:10 [error] ELB health check path failed",
                "2026/08/07 14:03:11 [warn] worker process exited",
                "2026/08/07 14:03:12 [error] rewrite or internal redirection cycle");
    }

    private static List<String> nginxAccessMessages() {
        return List.of(
                "127.0.0.1 - - [07/Aug/2026:14:00:05 +0000] \"GET /health HTTP/1.1\" 200 12",
                "10.0.1.22 - - [07/Aug/2026:14:01:12 +0000] \"GET / HTTP/1.1\" 200 4521",
                "10.0.2.15 - - [07/Aug/2026:14:02:01 +0000] \"POST /api/orders HTTP/1.1\" 500 88",
                "10.0.2.15 - - [07/Aug/2026:14:02:45 +0000] \"GET /api/orders HTTP/1.1\" 500 88",
                "10.0.1.22 - - [07/Aug/2026:14:03:01 +0000] \"GET /checkout HTTP/1.1\" 502 150",
                "10.0.1.22 - - [07/Aug/2026:14:03:03 +0000] \"GET /favicon.ico HTTP/1.1\" 502 150",
                "10.0.3.8 - - [07/Aug/2026:14:03:05 +0000] \"POST /api/cart HTTP/1.1\" 502 150",
                "10.0.3.8 - - [07/Aug/2026:14:03:07 +0000] \"GET /health HTTP/1.1\" 499 0",
                "127.0.0.1 - - [07/Aug/2026:14:03:09 +0000] \"GET /health HTTP/1.1\" 200 12",
                "10.0.1.22 - - [07/Aug/2026:14:03:11 +0000] \"GET / HTTP/1.1\" 502 150");
    }

    private static List<String> rdsMessages(int engineId, ServerState state) {
        if (engineId == 7) {
            return List.of(
                    "[ERROR] 2026-08-07 14:03:11 Access denied for user 'appuser'@'10.0.1.50' (using password: YES)",
                    "[WARN]  2026-08-07 14:03:12 Aborted connection to db",
                    "[ERROR] 2026-08-07 14:03:13 Auth plugin mismatch",
                    "[INFO]  2026-08-07 14:03:14 Secrets rotation at 13:55 UTC",
                    "[ERROR] 2026-08-07 14:03:15 Too many authentication failures",
                    "[WARN]  2026-08-07 14:03:16 App still using old password",
                    "[ERROR] 2026-08-07 14:03:17 Connection count dropped",
                    "[INFO]  2026-08-07 14:03:18 Restart app after config set",
                    "[ERROR] 2026-08-07 14:03:19 Slow query log disabled",
                    "[WARN]  2026-08-07 14:03:20 CPU 22% — load is app-side");
        }
        return List.of(
                "[ERROR] 2026-08-07 14:03:11 Connection timed out waiting for connection from pool",
                "[WARN]  2026-08-07 14:03:12 Too many connections from 10.0.1.50",
                "[ERROR] 2026-08-07 14:03:13 Lock wait timeout exceeded",
                "[INFO]  2026-08-07 14:03:14 InnoDB buffer pool OK",
                "[ERROR] 2026-08-07 14:03:15 SG may block 3306",
                "[WARN]  2026-08-07 14:03:16 Threads_running: 64",
                "[ERROR] 2026-08-07 14:03:17 Replica lag N/A (single-AZ)",
                "[INFO]  2026-08-07 14:03:18 Check security groups",
                "[ERROR] 2026-08-07 14:03:19 Query cache disabled",
                "[WARN]  2026-08-07 14:03:20 DB load average stable");
    }
}
