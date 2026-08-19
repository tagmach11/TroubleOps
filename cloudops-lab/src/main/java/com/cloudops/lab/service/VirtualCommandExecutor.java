package com.cloudops.lab.service;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.model.ServerState;
import com.cloudops.lab.training.DangerousCommandService;
import com.cloudops.lab.training.InvestigationGateService;
import com.cloudops.lab.training.VerificationGateService;
import com.cloudops.lab.simulation.observability.CloudWatchLogsService;
import com.cloudops.lab.simulation.observability.AwsObservabilityCliService;
import com.cloudops.lab.simulation.observability.LogsInsightsService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Whitelist-only virtual Linux/AWS/game commands. Never invokes a real shell.
 */
@Service
public class VirtualCommandExecutor {

    private static final Set<String> ROOT_WHITELIST = Set.of(
            "help", "whoami", "hostname", "date", "echo",
            "ping", "curl", "ps", "top", "df", "du", "ss", "systemctl", "tail", "cat", "grep", "ls",
            "printenv", "nslookup", "dig", "nc", "traceroute",
            "aws", "sg", "rds", "dns", "config", "nginx", "alb", "iam", "s3", "route", "docker",
            "deployment", "network", "db", "mysql-connect-test", "truncate", "nacl", "ec2",
            "check-sg", "check-nacl", "check-route-table", "curl-test", "delete-sg", "reboot-instance"
    );

    private final ScenarioStateEngine scenarioStateEngine;
    private final InvestigationGateService investigationGateService;
    private final VerificationGateService verificationGateService;
    private final DangerousCommandService dangerousCommandService;
    private final CloudWatchLogsService cloudWatchLogsService;
    private final LogsInsightsService logsInsightsService;
    private final AwsObservabilityCliService awsObservabilityCliService;

    public VirtualCommandExecutor(ScenarioStateEngine scenarioStateEngine,
                                    InvestigationGateService investigationGateService,
                                    VerificationGateService verificationGateService,
                                    DangerousCommandService dangerousCommandService,
                                    CloudWatchLogsService cloudWatchLogsService,
                                    LogsInsightsService logsInsightsService,
                                    AwsObservabilityCliService awsObservabilityCliService) {
        this.scenarioStateEngine = scenarioStateEngine;
        this.investigationGateService = investigationGateService;
        this.verificationGateService = verificationGateService;
        this.dangerousCommandService = dangerousCommandService;
        this.cloudWatchLogsService = cloudWatchLogsService;
        this.logsInsightsService = logsInsightsService;
        this.awsObservabilityCliService = awsObservabilityCliService;
    }

    public boolean isWhitelisted(ParsedCommand cmd) {
        if (cmd.isEmpty()) {
            return true;
        }
        return ROOT_WHITELIST.contains(cmd.getRoot());
    }

    public CommandResult executeVirtualCommand(ParsedCommand cmd, GameStateService.SessionState session) {
        Optional<CommandResult> dangerous = dangerousCommandService.evaluate(cmd, session);
        if (dangerous.isPresent()) {
            scenarioStateEngine.refreshDerivedState(session.engineId, session.serverState);
            return dangerous.get();
        }

        ServerState st = session.serverState;
        int engineId = session.engineId;

        return switch (cmd.getRoot()) {
            case "check-sg" -> checkSg(st, engineId);
            case "check-nacl" -> checkNacl(st, engineId);
            case "check-route-table" -> checkRouteTable(st, engineId);
            case "curl-test" -> curlTest(st, engineId);
            case "delete-sg" -> deleteSg(session);
            case "reboot-instance" -> dangerousCommandService.evaluate(cmd, session).orElse(
                    CommandResult.output("reboot failed"));
            case "nacl" -> nacl(cmd, st, session);
            case "ec2" -> ec2Game(cmd, st, session);
            case "ping" -> ping(cmd, st);
            case "curl" -> curl(cmd, st, engineId);
            case "ps" -> ps(cmd, st);
            case "top" -> top(st);
            case "df" -> df(st);
            case "du" -> du(cmd, st);
            case "ss" -> ss(st);
            case "systemctl" -> systemctl(cmd, st, engineId, session);
            case "tail", "cat" -> readLog(cmd, st, session);
            case "ls" -> ls(cmd, st);
            case "grep" -> CommandResult.output("(grep simulated) use tail/cat on log files");
            case "printenv" -> printenv(st);
            case "nslookup", "dig" -> dnsLookup(cmd, st);
            case "nc" -> netcat(cmd, st, engineId);
            case "traceroute" -> tagged("network",
                    "traceroute to external-api (simulated)\n 1  10.0.1.1  0.4 ms\n 2  * * *");
            case "aws" -> aws(cmd, st, engineId, session);
            case "sg" -> sg(cmd, st, session);
            case "rds" -> rds(cmd, st, session);
            case "dns" -> dnsGame(cmd, st, session);
            case "config" -> config(cmd, st, session);
            case "nginx" -> nginx(cmd, st, session);
            case "alb" -> alb(cmd, st, session);
            case "iam" -> iam(cmd, st, session);
            case "s3" -> s3Game(cmd, st, session);
            case "route" -> route(cmd, st, session);
            case "docker" -> docker(cmd, st, session);
            case "deployment" -> deployment(cmd, st, session);
            case "network" -> network(cmd, st, engineId);
            case "db" -> db(cmd, st);
            case "mysql-connect-test" -> mysqlTest(st, engineId);
            case "truncate" -> truncate(cmd, st, session);
            default -> CommandResult.unknown("bash: " + cmd.getRoot() + ": command not found", 0);
        };
    }

    private CommandResult ping(ParsedCommand cmd, ServerState st) {
        String target = cmd.arg(0).orElse("web-server");
        if (target.contains("web") || target.contains("cloudops")) {
            return tagged("ping-ok",
                    "PING " + target + " (10.0.1.50) 56(84) bytes of data.\n"
                            + "64 bytes from " + target + ": icmp_seq=1 ttl=64 time=0.4 ms\n--- ping statistics ---\n1 packets transmitted, 1 received, 0% packet loss");
        }
        return CommandResult.output("PING " + target + ": Name or service not known");
    }

    private CommandResult curl(ParsedCommand cmd, ServerState st, int engineId) {
        String target = cmd.joinedFrom(1).toLowerCase(Locale.ROOT);
        if (target.isBlank()) {
            target = "localhost";
        }
        if (target.contains("localhost:8080") || target.contains("127.0.0.1:8080")) {
            if (!st.isApplicationRunning()) {
                return tagged("curl-app", "curl: (7) Failed to connect to localhost port 8080: Connection refused");
            }
            return tagged("curl-app", "HTTP/1.1 200 OK\nContent-Type: text/html\n\nOK");
        }
        if (target.contains("localhost") || target.contains("127.0.0.1")) {
            if (target.contains("/health")) {
                return tagged("health", st.isApplicationRunning()
                        ? "HTTP/1.1 200 OK\nbody: {\"status\":\"UP\"}"
                        : "HTTP/1.1 404 Not Found (wrong health check path configured on ALB)");
            }
            if (!st.isNginxRunning()) {
                return tagged("curl-local", "curl: (7) Connection refused");
            }
            if (st.isApplicationRunning() && st.getNginxUpstreamPort() == st.getApplicationPort()) {
                if (engineId == 1 && !st.isPort80Open()) {
                    return tagged("curl-local",
                            "HTTP/1.1 200 OK\n\n(localhost OK — external path still broken)\n"
                                    + "Hint: curl http://cloudops.local/ times out until SG allows TCP/80.\n"
                                    + "Fix: sg allow 80");
                }
                return tagged("curl-app", "HTTP/1.1 200 OK\n\nWelcome to CloudOps");
            }
            return tagged("curl-app", "HTTP/1.1 502 Bad Gateway");
        }
        if (target.contains("/health")) {
            return tagged("health", st.isApplicationRunning()
                    ? "HTTP/1.1 200 OK\nbody: {\"status\":\"UP\"}"
                    : "HTTP/1.1 503 Service Unavailable");
        }
        if (target.contains("external-api")) {
            if (!st.isNatGatewayRoute()) {
                return tagged("egress", "curl: (28) Connection timed out after 30000 ms");
            }
            return tagged("egress", "HTTP/1.1 200 OK");
        }
        if (target.contains("cloudops.local")) {
            if (engineId == 8 && !st.isScenario8PublicDnsCorrect()) {
                if (!st.isDnsPointsToCurrentIp()) {
                    return tagged("curl-ext", "curl: (6) Could not resolve host: cloudops.local");
                }
                return tagged("curl-ext", "curl: (28) Connection timed out (DNS OK — EC2 has no public IP)");
            }
            if (engineId == 1 && !st.isExternalHttpPathOpen()) {
                return tagged("curl-ext", "curl: (28) Connection timed out (check SG, NACL, route table, public IP)");
            }
            if (engineId == 17 && !st.isPort80Open()) {
                return tagged("curl-ext", "curl: (28) Connection timed out (SG blocks TCP/80)");
            }
            if (engineId == 18 && !st.isPort443Open()) {
                return tagged("curl-ext", "curl: (35) OpenSSL SSL_connect: Connection refused (SG blocks TCP/443)");
            }
            if ("502".equals(st.getBrowserStatus())) {
                return tagged("curl-ext", "HTTP/1.1 502 Bad Gateway");
            }
            if ("500".equals(st.getBrowserStatus())) {
                return tagged("curl-ext", "HTTP/1.1 500 Internal Server Error");
            }
            if ("503".equals(st.getBrowserStatus())) {
                return tagged("curl-ext", "HTTP/1.1 503 Service Unavailable");
            }
            if ("slow".equals(st.getBrowserStatus())) {
                return tagged("curl-ext", "HTTP/1.1 200 OK (response took 4.2s)");
            }
            if ("connection_timeout".equals(st.getBrowserStatus())) {
                return tagged("curl-ext", "curl: (28) Connection timed out");
            }
            return tagged("curl-ext", "HTTP/1.1 200 OK\n\nCloudOps Production");
        }
        if (!st.isPort80Open() && engineId == 1) {
            return tagged("curl-ext", "curl: (28) Connection timed out");
        }
        return tagged("curl", "HTTP/1.1 200 OK");
    }

    private CommandResult ps(ParsedCommand cmd, ServerState st) {
        if (cmd.joinedFrom(0).contains("java")) {
            if (st.isApplicationRunning()) {
                return tagged("process", "cloudops  1234  2.1  8.0  java -jar /opt/app/application.jar");
            }
            return tagged("process", "(no java application process found)");
        }
        return tagged("process", "USER PID %CPU %MEM CMD\ncloudops 900 nginx: master\ncloudops 901 nginx: worker");
    }

    private CommandResult top(ServerState st) {
        String cpuLine = st.getCpuUsagePercent() >= 90
                ? "1234 cloudops  98.0  java -jar /opt/app/application.jar"
                : "1234 cloudops   4.2  java -jar /opt/app/application.jar";
        return tagged("cpu", "top - 14:03:11 up 10 days\n%Cpu(s): " + st.getCpuUsagePercent() + ".0 us\n\n  PID USER  %CPU COMMAND\n" + cpuLine);
    }

    private CommandResult df(ServerState st) {
        int use = st.getDiskUsagePercent();
        String avail = use >= 100 ? "0" : "8.0G";
        return tagged("disk", "Filesystem      Size  Used Avail Use% Mounted on\n/dev/xvda1       20G   "
                + (use >= 100 ? "20G" : "11G") + "  " + avail + "  " + use + "% /");
    }

    private CommandResult du(ParsedCommand cmd, ServerState st) {
        if (cmd.joinedFrom(0).contains("/var/log")) {
            long gb = st.getApplicationLogBytes() / (1024 * 1024 * 1024);
            return tagged("disk", gb + "G\t/var/log/application.log\n120M\t/var/log/nginx");
        }
        return tagged("disk", "du: simulated summary for " + cmd.joinedFrom(0));
    }

    private CommandResult ss(ServerState st) {
        String appLine = st.isApplicationRunning()
                ? "LISTEN 0 128 *:" + st.getApplicationPort() + " *:* users:((\"java\",pid=1234))\n"
                : "";
        return tagged("ports", "State  Recv-Q Send-Q Local Address:Port\nLISTEN 0 511 *:80 *:* users:((\"nginx\",pid=901))\n"
                + appLine
                + "LISTEN 0 128 *:" + st.getDockerHostPort() + " *:* users:((\"docker-proxy\"))");
    }

    private CommandResult systemctl(ParsedCommand cmd, ServerState st, int engineId,
                                    GameStateService.SessionState session) {
        String line = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        if (line.contains("reset-failed") && line.contains("app")) {
            return resolution("Reset failed state of app.service.", session, () -> st.setSystemdAppUnitFailed(false));
        }
        if (line.contains("restart") && line.contains("app")) {
            if (st.isSystemdAppUnitFailed()) {
                return CommandResult.output("""
                        Job for app.service failed because the control process exited with error code.
                        Run 'systemctl reset-failed app' before restart.""");
            }
            return resolution("Restarting app.service...\n● app.service - active (running)", session, () -> {
                st.setApplicationRunning(true);
                st.setAppProcessEnvSynced(true);
                if (engineId == 4 || engineId == 15) {
                    if (st.getDbConnectionPoolMax() >= 30) {
                        st.setCpuUsagePercent(25);
                    }
                }
                scenarioStateEngine.refreshDerivedState(engineId, st);
            });
        }
        if (line.contains("restart") && line.contains("nginx")) {
            return resolution("Restarting nginx.service...\n● nginx.service - active (running)", session, () -> {
                st.setNginxRunning(true);
                st.setNginxConfigReloaded(true);
                scenarioStateEngine.refreshDerivedState(engineId, st);
            });
        }
        if (line.contains("nginx")) {
            return tagged("nginx", st.isNginxRunning()
                    ? "● nginx.service - active (running)"
                    : "● nginx.service - inactive (dead) — disk full stopped nginx");
        }
        if (line.contains("app")) {
            if (st.isSystemdAppUnitFailed()) {
                return tagged("app-service", """
                        ● app.service - failed (Result: signal)
                        Application process terminated unexpectedly.
                        Hint: systemctl reset-failed app""");
            }
            return tagged("app-service", st.isApplicationRunning()
                    ? "● app.service - active (running)"
                    : "● app.service - inactive (dead)");
        }
        return CommandResult.output("Unknown unit");
    }

    private CommandResult readLog(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String path = cmd.tail().stream()
                .filter(t -> t.startsWith("/") || t.endsWith(".log") || t.endsWith(".conf"))
                .findFirst()
                .orElse("/var/log/application.log");
        if ((path.contains("nginx") && path.contains("app.conf")) || path.contains("application.properties")
                || path.contains("/opt/app/")) {
            if (path.contains("app.conf")) {
                return tagged("nginx-conf", "proxy_pass http://127.0.0.1:" + st.getNginxUpstreamPort() + ";");
            }
            return tagged("config", "API_BASE_URL=" + st.getApiBaseUrl() + "\nmanagement.endpoints.web.exposure.include=health");
        }
        int lines = 20;
        for (String token : cmd.getTokens()) {
            if ("-n".equals(token)) {
                continue;
            }
            try {
                int n = Integer.parseInt(token);
                if (n > 0) {
                    lines = n;
                }
            } catch (NumberFormatException ignored) {
                // not a line count
            }
        }
        String tag = path.contains("nginx") && path.contains("error") ? "nginx-log" : "app-log";
        String output = cloudWatchLogsService.tailForPath(session, path, lines);
        return tagged(tag, output);
    }

    private CommandResult ls(ParsedCommand cmd, ServerState st) {
        String args = cmd.joinedFrom(0);
        if (args.contains("/var/log")) {
            long gb = st.getApplicationLogBytes() / (1024 * 1024 * 1024);
            return tagged("disk", "total " + (gb > 0 ? gb + "G" : "4.0K") + "\n-rw-r--r-- 1 root root "
                    + (gb > 0 ? gb + "G" : "120M") + " application.log\n-rw-r--r-- 1 root root 2.1M nginx/access.log");
        }
        return CommandResult.output("bin  etc  home  opt  tmp  var");
    }

    private CommandResult printenv(ServerState st) {
        return tagged("env", "API_BASE_URL=" + st.getApiBaseUrl() + "\nDB_HOST=db-server\nDB_USER=appuser");
    }

    private CommandResult dnsLookup(ParsedCommand cmd, ServerState st) {
        String host = cmd.arg(0).orElse(st.getDnsHostname());
        if (host.contains("cloudops")) {
            if (st.isDnsPointsToCurrentIp()) {
                return tagged("dns", "Name:\tcloudops.local\nAddress: " + st.getEc2PublicIp());
            }
            return tagged("dns", "** server can't find cloudops.local: NXDOMAIN");
        }
        return CommandResult.output("Lookup failed for " + host);
    }

    private CommandResult netcat(ParsedCommand cmd, ServerState st, int engineId) {
        String args = cmd.joinedFrom(0);
        if (args.contains("3306")) {
            if (st.isDatabasePortOpen() && st.isAppSgMysqlClientAllowed()) {
                return tagged("db-port", "Connection to db-server 3306 port [tcp/mysql] succeeded!");
            }
            return tagged("db-port", "nc: connect to db-server port 3306 (tcp) timed out: Operation now in progress");
        }
        return CommandResult.output("nc: simulated check for " + args);
    }

    private CommandResult aws(ParsedCommand cmd, ServerState st, int engineId, GameStateService.SessionState session) {
        String path = cmd.awsServiceOperationKey();
        return switch (path) {
            case "ec2 describe-instances" -> tagged("ec2", """
                    {
                      "Reservations": [{
                        "Instances": [{
                          "InstanceId": "i-0abc123",
                          "State": { "Name": "%s" },
                          "PublicIpAddress": "%s"
                        }]
                      }]
                    }""".formatted(st.isEc2Running() ? "running" : "stopped", st.getEc2PublicIp()));
            case "ec2 describe-security-groups" -> tagged("sg", securityGroupsJson(st, engineId));
            case "rds describe-db-instances" -> tagged("rds", """
                    { "DBInstances": [{ "DBInstanceIdentifier": "db-prod-01", "Endpoint": "db-server:3306", "DBInstanceStatus": "available" }] }""");
            case "elbv2 describe-target-health" -> tagged("alb", """
                    { "TargetHealthDescriptions": [{ "TargetHealth": { "State": "%s", "Reason": "%s" } }] }"""
                    .formatted(st.getHealthCheckPath().equals("/health") ? "healthy" : "unhealthy",
                            st.getHealthCheckPath().equals("/health") ? "" : "Target.FailedHealthChecks"));
            case "sts get-caller-identity" -> tagged("iam", "{ \"Arn\": \"arn:aws:sts::123456789012:assumed-role/app-role/i-0abc123\" }");
            case "iam get-role" -> tagged("iam", "{ \"Role\": { \"RoleName\": \"app-role\" } }");
            case "iam list-attached-role-policies" -> tagged("iam", st.isIamS3Permission()
                    ? "{ \"AttachedPolicies\": [{ \"PolicyName\": \"AmazonS3ReadOnlyAccess\" }] }"
                    : "{ \"AttachedPolicies\": [] }");
            case "s3 ls" -> tagged("s3", st.isIamS3Permission() && st.isS3BucketAllowsAppRole()
                    ? "2026-08-07 12:00:00 assets-bucket"
                    : "An error occurred (AccessDenied) when calling the ListObjectsV2 operation");
            case "s3api get-bucket-policy" -> tagged("s3", st.isS3BucketAllowsAppRole()
                    ? "{ \"Policy\": \"{\\\"Statement\\\":[{\\\"Effect\\\":\\\"Allow\\\"}]}\" }"
                    : "{ \"Policy\": \"{\\\"Statement\\\":[{\\\"Effect\\\":\\\"Deny\\\",\\\"Principal\\\":\\\"app-role\\\"}]}\" }");
            case "logs start-query" -> logsStartQuery(cmd, session);
            case "logs get-query-results" -> logsGetQueryResults(cmd, session);
            case "logs describe-log-groups" -> tagged("cloudwatch-logs",
                    awsObservabilityCliService.describeLogGroups(session));
            case "logs filter-log-events" -> tagged("cloudwatch-logs",
                    awsObservabilityCliService.filterLogEvents(session, cmd));
            case "cloudwatch describe-alarms" -> tagged("cloudwatch",
                    awsObservabilityCliService.describeAlarms(session));
            case "cloudwatch list-metrics" -> tagged("cloudwatch",
                    awsObservabilityCliService.listMetrics(session, awsFlag(cmd, "--namespace")));
            case "cloudwatch get-metric-data" -> tagged("cloudwatch",
                    awsObservabilityCliService.getMetricData(session, cmd));
            default -> CommandResult.output("aws: unknown or unsupported operation in simulator: " + path);
        };
    }

    private CommandResult logsStartQuery(ParsedCommand cmd, GameStateService.SessionState session) {
        String logGroup = awsFlag(cmd, "--log-group-name");
        String query = awsFlag(cmd, "--query-string");
        if (query == null) {
            query = "fields @timestamp, @message | limit 20";
        }
        Long start = parseLongFlag(cmd, "--start-time");
        Long end = parseLongFlag(cmd, "--end-time");
        Map<String, Object> started = logsInsightsService.startQuery(session, logGroup, query, start, end);
        return tagged("logs-insights", """
                {
                  "queryId": "%s",
                  "status": "%s"
                }""".formatted(started.get("queryId"), started.get("status")));
    }

    private CommandResult logsGetQueryResults(ParsedCommand cmd, GameStateService.SessionState session) {
        String queryId = awsFlag(cmd, "--query-id");
        if (queryId == null) {
            return CommandResult.output("aws logs get-query-results: missing --query-id");
        }
        Map<String, Object> results = logsInsightsService.getQueryResults(session, queryId);
        return tagged("logs-insights", toJson(results));
    }

    private static String awsFlag(ParsedCommand cmd, String flag) {
        return AwsObservabilityCliService.awsFlag(cmd, flag);
    }

    private static Long parseLongFlag(ParsedCommand cmd, String flag) {
        String raw = awsFlag(cmd, flag);
        if (raw == null) {
            return null;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String toJson(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(e.getKey()).append("\":");
            Object v = e.getValue();
            if (v instanceof String s) {
                sb.append('"').append(s.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
            } else if (v instanceof List<?> list) {
                sb.append(list.toString());
            } else if (v instanceof Map<?, ?> nested) {
                @SuppressWarnings("unchecked")
                Map<String, Object> cast = (Map<String, Object>) nested;
                sb.append(toJson(cast));
            } else {
                sb.append(v);
            }
        }
        sb.append('}');
        return sb.toString();
    }

    private String securityGroupsJson(ServerState st, int engineId) {
        if (engineId == 1 && !st.isPort80Open()) {
            return """
                    {
                      "SecurityGroups": [{
                        "GroupName": "web-server-sg",
                        "IpPermissions": [
                          { "FromPort": 22, "ToPort": 22, "IpProtocol": "tcp" }
                        ]
                      }]
                    }""";
        }
        if (engineId == 17 && !st.isPort80Open()) {
            return """
                    {
                      "SecurityGroups": [{
                        "GroupName": "web-server-sg",
                        "IpPermissions": [
                          { "FromPort": 443, "ToPort": 443, "IpProtocol": "tcp" },
                          { "FromPort": 22, "ToPort": 22, "IpProtocol": "tcp" }
                        ],
                        "Note": "missing inbound tcp/80"
                      }]
                    }""";
        }
        if (engineId == 18 && !st.isPort443Open()) {
            return """
                    {
                      "SecurityGroups": [{
                        "GroupName": "web-server-sg",
                        "IpPermissions": [
                          { "FromPort": 80, "ToPort": 80, "IpProtocol": "tcp" }
                        ],
                        "Note": "missing inbound tcp/443"
                      }]
                    }""";
        }
        if (engineId == 6 && !st.isDatabasePortOpen()) {
            return """
                    {
                      "SecurityGroups": [{
                        "GroupName": "rds-sg",
                        "IpPermissions": [
                          { "FromPort": 22, "ToPort": 22, "IpProtocol": "tcp" }
                        ]
                      }]
                    }""";
        }
        if (engineId == 6 && !st.isAppSgMysqlClientAllowed()) {
            return """
                    {
                      "SecurityGroups": [{
                        "GroupName": "web-server-sg",
                        "IpPermissionsEgress": [
                          { "FromPort": 443, "ToPort": 443, "IpProtocol": "tcp" }
                        ],
                        "Note": "missing egress tcp/3306 to rds-sg"
                      }]
                    }""";
        }
        return """
                {
                  "SecurityGroups": [{
                    "GroupName": "web-server-sg",
                    "IpPermissions": [
                      { "FromPort": 80, "ToPort": 80, "IpProtocol": "tcp" },
                      { "FromPort": 443, "ToPort": 443, "IpProtocol": "tcp" }
                    ]
                  }]
                }""";
    }

    private CommandResult sg(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        if (args.contains("allow") && allowsExactPort(args, 80)) {
            if (st.isPort80Open() && !st.isSecurityGroupDeleted()) {
                return CommandResult.output("Inbound TCP/80 is already allowed on web-server-sg.");
            }
            return resolution("Added inbound TCP/80 to web-server-sg.", session, () -> {
                st.setSecurityGroupDeleted(false);
                st.setPort80Open(true);
            });
        }
        if (args.contains("allow") && allowsExactPort(args, 3306)) {
            if (st.isAppSgMysqlClientAllowed()) {
                return CommandResult.output("web-server-sg already allows egress TCP/3306 to RDS.");
            }
            return resolution("Added egress TCP/3306 from web-server-sg toward rds-sg.", session,
                    () -> st.setAppSgMysqlClientAllowed(true));
        }
        if (args.contains("allow") && allowsExactPort(args, 443)) {
            if (st.isPort443Open()) {
                return CommandResult.output("Inbound TCP/443 is already allowed on web-server-sg.");
            }
            return resolution("Added inbound TCP/443 to web-server-sg.", session, () -> st.setPort443Open(true));
        }
        if (args.contains("allow") && (args.contains("65535") || args.contains("0-65535"))) {
            return new CommandResult(
                    "보안 위험: 전체 포트 인바운드 오픈은 실무에서 금지됩니다. Change request rejected.",
                    false, -50, CommandResult.CommandKind.DANGEROUS, null);
        }
        if (args.contains("allow") && !allowsExactPort(args, 80) && !allowsExactPort(args, 443)
                && !allowsExactPort(args, 3306)) {
            return new CommandResult("Usage: sg allow 80 | sg allow 443 | sg allow 3306",
                    false, -15, CommandResult.CommandKind.INVESTIGATION, null);
        }
        return CommandResult.output("Usage: sg allow <port>");
    }

    /** Avoid matching port 80 inside 65535 or 8080 unless explicitly allowed. */
    private static boolean allowsExactPort(String args, int port) {
        return args.matches("(?i).*\\ballow\\s+" + port + "(\\s|$|/.*).*");
    }

    private CommandResult rds(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        if (args.contains("allow") && args.contains("3306")) {
            return resolution("Allowed web-sg → RDS on 3306.", session, () -> st.setDatabasePortOpen(true));
        }
        return CommandResult.output("Usage: rds allow <source-sg> <port>");
    }

    private CommandResult dnsGame(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(1);
        if (args.toLowerCase(Locale.ROOT).startsWith("set") && args.contains(st.getDnsHostname())) {
            return resolution("Updated A record for " + st.getDnsHostname() + " → " + st.getEc2PublicIp(), session,
                    () -> st.setDnsRecord(st.getEc2PublicIp()));
        }
        return CommandResult.output("Usage: dns set cloudops.local <CURRENT_PUBLIC_IP>");
    }

    private CommandResult config(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(1);
        String lower = args.toLowerCase(Locale.ROOT);
        if (lower.startsWith("show")) {
            if (lower.contains("db")) {
                return tagged("config", "DB_HOST=db-server\nDB_USER=appuser\nDB_PASSWORD=********");
            }
            if (lower.contains("datasource") || lower.contains("pool")) {
                return tagged("config", "MAX_POOL_SIZE=" + st.getDbConnectionPoolMax());
            }
            return tagged("config", "API_BASE_URL=" + st.getApiBaseUrl() + "\nMAX_POOL_SIZE=" + st.getDbConnectionPoolMax());
        }
        if (lower.contains("set") && lower.contains("api_base_url") && lower.contains("production")) {
            return resolution(
                    "Set API_BASE_URL=https://api.production.local\nRun: systemctl restart app",
                    session,
                    () -> {
                        st.setApiBaseUrl("https://api.production.local");
                        st.setAppProcessEnvSynced(false);
                    });
        }
        if (lower.startsWith("set db_password")) {
            return resolution("DB password updated on disk. Run: systemctl restart app", session, () -> {
                st.setDbPasswordCorrect(true);
                st.setAppProcessEnvSynced(false);
            });
        }
        if (lower.startsWith("set max_pool_size")) {
            try {
                int size = Integer.parseInt(args.replaceAll(".*\\s", "").trim());
                return resolution("MAX_POOL_SIZE=" + size, session, () -> st.setDbConnectionPoolMax(size));
            } catch (NumberFormatException e) {
                return CommandResult.output("Invalid pool size");
            }
        }
        return CommandResult.output("Usage: config show | config set KEY VALUE");
    }

    private CommandResult nginx(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(0);
        if (args.contains("8080")) {
            return resolution("nginx upstream set to localhost:8080 (reload required: systemctl restart nginx)", session, () -> {
                st.setNginxUpstreamPort(8080);
                st.setNginxConfigReloaded(false);
            });
        }
        return CommandResult.output("Usage: nginx set upstream localhost:8080");
    }

    private CommandResult alb(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(1);
        if (args.contains("/health")) {
            return resolution("ALB health check path → /health", session, () -> st.setHealthCheckPath("/health"));
        }
        return CommandResult.output("Usage: alb set-health-path /health");
    }

    private CommandResult iam(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        if (cmd.joinedFrom(0).toLowerCase(Locale.ROOT).contains("attach-policy")) {
            return resolution("Attached AmazonS3ReadOnlyAccess to app-role", session, () -> st.setIamS3Permission(true));
        }
        return CommandResult.output("Usage: iam attach-policy S3ReadOnly");
    }

    private CommandResult s3Game(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        if (cmd.joinedFrom(0).toLowerCase(Locale.ROOT).contains("allow-role")) {
            return resolution("Bucket policy updated to allow app-role", session, () -> st.setS3BucketAllowsAppRole(true));
        }
        return CommandResult.output("Usage: s3 allow-role app-role");
    }

    private CommandResult route(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(0);
        if (args.contains("nat-gateway")) {
            return resolution("Added 0.0.0.0/0 → nat-gateway to private route table", session,
                    () -> st.setNatGatewayRoute(true));
        }
        if (args.toLowerCase(Locale.ROOT).contains("igw")) {
            return resolution("Public subnet route 0.0.0.0/0 → igw-prod attached", session,
                    () -> st.setPublicSubnetRouteViaIgw(true));
        }
        return CommandResult.output("Usage: route add 0.0.0.0/0 nat-gateway | route add igw-public");
    }

    private CommandResult docker(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String sub = cmd.arg(0).orElse("").toLowerCase(Locale.ROOT);
        if ("ps".equals(sub)) {
            return tagged("docker", "CONTAINER ID  PORTS\nabc123        0.0.0.0:" + st.getDockerHostPort() + "->8080/tcp");
        }
        String args = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        if (args.contains("remap") && args.contains("8080:8080")) {
            return resolution("Remapped container app to 8080:8080. Start app in container: systemctl restart app", session,
                    () -> st.setDockerHostPort(8080));
        }
        return CommandResult.output("Usage: docker ps | docker remap app 8080:8080");
    }

    private CommandResult deployment(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        if (cmd.joinedFrom(0).toLowerCase(Locale.ROOT).contains("rollback")) {
            return resolution("Rolled back deployment to previous release", session, () -> {
                st.setDbConnectionPoolMax(30);
                st.setCpuUsagePercent(30);
            });
        }
        return CommandResult.output("Usage: deployment rollback");
    }

    private CommandResult network(ParsedCommand cmd, ServerState st, int engineId) {
        String args = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        if (args.contains("route-table")) {
            if (engineId == 1 && !st.isPublicSubnetRouteViaIgw()) {
                return tagged("network", """
                        Public rtb-public-1a:
                          10.0.0.0/16 → local
                          (missing 0.0.0.0/0 → igw-prod)""");
            }
            return tagged("network", st.isNatGatewayRoute()
                    ? "0.0.0.0/0 -> nat-0abc123 (private-subnet-rt)"
                    : "0.0.0.0/0 -> igw-ONLY (missing NAT for private subnet)");
        }
        if (args.contains("nat-status")) {
            return tagged("network", st.isNatGatewayRoute() ? "NAT Gateway nat-0abc123 available" : "NAT route missing");
        }
        return CommandResult.output("Usage: network route-table | network nat-status");
    }

    private CommandResult db(ParsedCommand cmd, ServerState st) {
        if (cmd.joinedFrom(0).toLowerCase(Locale.ROOT).contains("connections")) {
            return tagged("db", "Active: " + (st.getDbConnectionPoolMax() <= 5 ? 30 : 8)
                    + " / Max pool: " + st.getDbConnectionPoolMax());
        }
        return CommandResult.output("Usage: db connections");
    }

    private CommandResult mysqlTest(ServerState st, int engineId) {
        if (engineId == 7 && !st.isDbPasswordCorrect()) {
            return tagged("db-auth", "ERROR 1045 (28000): Access denied for user 'appuser'@'10.0.1.50'");
        }
        return tagged("db-auth", "Connection OK (simulated)");
    }

    private CommandResult truncate(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        if (cmd.joinedFrom(0).contains("application.log")) {
            return resolution("Truncated /var/log/application.log", session, () -> {
                st.setApplicationLogBytes(0);
                st.setDiskUsagePercent(45);
            });
        }
        return CommandResult.output("Usage: truncate -s 0 /var/log/application.log");
    }

    private CommandResult resolution(String message, GameStateService.SessionState session, Runnable apply) {
        Optional<CommandResult> verifyBlock = verificationGateService.blockIfAwaitingVerification(session);
        if (verifyBlock.isPresent()) {
            return verifyBlock.get();
        }
        CommandResult blocked = investigationGateService.blockResolutionIfNeeded(session);
        if (blocked != null) {
            return blocked;
        }
        apply.run();
        return new CommandResult(message, true, 0, CommandResult.CommandKind.RESOLUTION, "fix");
    }

    private CommandResult checkSg(ServerState st, int engineId) {
        return tagged("sg", securityGroupsJson(st, engineId));
    }

    private CommandResult checkNacl(ServerState st, int engineId) {
        if (engineId == 1 && !st.isNaclAllowsInbound80()) {
            return tagged("nacl", """
                    NACL acl-pub-1a — inbound rules:
                      DENY  tcp 80 from 0.0.0.0/0  (rule 50)
                      ALLOW tcp 443 from 0.0.0.0/0
                    → HTTP from Internet is blocked at subnet NACL""");
        }
        if (engineId == 13 && !st.isNaclAllowsOutbound443()) {
            return tagged("egress", """
                    NACL acl-private-1a — outbound rules:
                      DENY  tcp 443 to 0.0.0.0/0  (rule 90)
                      ALLOW tcp 80 to 0.0.0.0/0
                    → HTTPS egress (NAT/API) blocked at subnet NACL""");
        }
        return tagged("nacl", "NACL acl-pub-1a: ALLOW tcp 80,443 from 0.0.0.0/0");
    }

    private CommandResult checkRouteTable(ServerState st, int engineId) {
        if (engineId == 1 && !st.isPublicSubnetRouteViaIgw()) {
            return tagged("network", """
                    Route table rtb-public-1a (subnet-pub-1a):
                      10.0.0.0/16 → local
                      (missing 0.0.0.0/0 → igw-prod)
                    → No default route to Internet Gateway""");
        }
        return tagged("network", "Route table rtb-public-1a: 0.0.0.0/0 → igw-prod, 10.0.0.0/16 → local");
    }

    private CommandResult curlTest(ServerState st, int engineId) {
        ParsedCommand fake = new ParsedCommand("curl http://cloudops.local/", 
                java.util.List.of("curl", "http://cloudops.local/"), "curl", false);
        return curl(fake, st, engineId);
    }

    private CommandResult deleteSg(GameStateService.SessionState session) {
        return dangerousCommandService.evaluate(
                new ParsedCommand("delete-sg", java.util.List.of("delete-sg"), "delete-sg", false),
                session).orElse(CommandResult.output("delete-sg failed"));
    }

    private CommandResult nacl(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        if (args.contains("allow") && args.contains("80")) {
            return resolution("NACL acl-pub-1a: replaced DENY rule 50 with ALLOW tcp/80", session,
                    () -> st.setNaclAllowsInbound80(true));
        }
        if (args.contains("allow") && args.contains("443")) {
            return resolution("NACL acl-private-1a: ALLOW tcp/443 egress to 0.0.0.0/0", session,
                    () -> st.setNaclAllowsOutbound443(true));
        }
        return CommandResult.output("Usage: nacl allow 80 | nacl allow 443");
    }

    private CommandResult ec2Game(ParsedCommand cmd, ServerState st, GameStateService.SessionState session) {
        String args = cmd.joinedFrom(0).toLowerCase(Locale.ROOT);
        if (args.contains("assign-public-ip") || args.contains("associate-public-ip")) {
            return resolution("Associated Elastic IP " + st.getEc2PublicIp() + " with i-0abc123", session,
                    () -> st.setEc2HasPublicIp(true));
        }
        if (args.contains("describe-instances")) {
            return tagged("ec2", """
                    {
                      "Instances": [{
                        "InstanceId": "i-0abc123",
                        "PublicIpAddress": %s,
                        "PrivateIpAddress": "10.0.1.50",
                        "SubnetId": "subnet-pub-1a"
                      }]
                    }""".formatted(st.isEc2HasPublicIp() ? "\"" + st.getEc2PublicIp() + "\"" : "null"));
        }
        return CommandResult.output("Usage: ec2 assign-public-ip | ec2 describe-instances");
    }

    private CommandResult tagged(String tag, String output) {
        return new CommandResult(output, false, 0, CommandResult.CommandKind.INVESTIGATION, tag);
    }
}
