package com.cloudops.lab.support;

import com.cloudops.lab.scenario.ScenarioCatalog;
import com.cloudops.lab.service.CommandService;

/**
 * Runs required investigation commands before fix commands in tests (by simulation engine).
 */
public final class TrainingTestSupport {

    private TrainingTestSupport() {
    }

    public static void investigate(CommandService commandService, String sessionId, int catalogScenarioId) {
        int engineId = ScenarioCatalog.engineId(catalogScenarioId);
        switch (engineId) {
            case 1 -> {
                commandService.execute(sessionId, catalogScenarioId, "curl-test");
                commandService.execute(sessionId, catalogScenarioId, "check-sg");
                commandService.execute(sessionId, catalogScenarioId, "check-nacl");
                commandService.execute(sessionId, catalogScenarioId, "check-route-table");
            }
            case 2 -> {
                commandService.execute(sessionId, catalogScenarioId, "systemctl status app");
                commandService.execute(sessionId, catalogScenarioId, "ps aux | grep java");
                commandService.execute(sessionId, catalogScenarioId, "curl localhost");
            }
            case 3 -> {
                commandService.execute(sessionId, catalogScenarioId, "df -h");
                commandService.execute(sessionId, catalogScenarioId, "tail -n 20 /var/log/application.log");
                commandService.execute(sessionId, catalogScenarioId, "systemctl status nginx");
            }
            case 4 -> {
                commandService.execute(sessionId, catalogScenarioId, "top");
                commandService.execute(sessionId, catalogScenarioId, "config show datasource");
            }
            case 5 -> {
                commandService.execute(sessionId, catalogScenarioId, "config show");
                commandService.execute(sessionId, catalogScenarioId, "printenv");
                commandService.execute(sessionId, catalogScenarioId, "tail -n 20 /var/log/application.log");
            }
            case 6 -> {
                commandService.execute(sessionId, catalogScenarioId, "nc -zv db-server 3306");
                commandService.execute(sessionId, catalogScenarioId, "check-sg");
            }
            case 7 -> {
                commandService.execute(sessionId, catalogScenarioId, "mysql-connect-test");
                commandService.execute(sessionId, catalogScenarioId, "config show db");
                commandService.execute(sessionId, catalogScenarioId, "systemctl status app");
            }
            case 8 -> {
                commandService.execute(sessionId, catalogScenarioId, "nslookup cloudops.local");
                commandService.execute(sessionId, catalogScenarioId, "aws ec2 describe-instances");
                commandService.execute(sessionId, catalogScenarioId, "curl-test");
            }
            case 9 -> {
                commandService.execute(sessionId, catalogScenarioId, "cat /etc/nginx/sites-enabled/app.conf");
                commandService.execute(sessionId, catalogScenarioId, "tail /var/log/nginx/error.log");
                commandService.execute(sessionId, catalogScenarioId, "ss -lntp");
            }
            case 10 -> {
                commandService.execute(sessionId, catalogScenarioId, "aws elbv2 describe-target-health");
                commandService.execute(sessionId, catalogScenarioId, "curl http://localhost/health");
                commandService.execute(sessionId, catalogScenarioId, "cat /etc/nginx/sites-enabled/app.conf");
            }
            case 11 -> {
                commandService.execute(sessionId, catalogScenarioId, "aws iam list-attached-role-policies");
                commandService.execute(sessionId, catalogScenarioId, "aws s3api get-bucket-policy");
                commandService.execute(sessionId, catalogScenarioId, "tail -n 20 /var/log/application.log");
            }
            case 12 -> {
                commandService.execute(sessionId, catalogScenarioId, "aws s3api get-bucket-policy");
                commandService.execute(sessionId, catalogScenarioId, "aws iam list-attached-role-policies");
            }
            case 13 -> {
                commandService.execute(sessionId, catalogScenarioId, "network route-table");
                commandService.execute(sessionId, catalogScenarioId, "check-nacl");
                commandService.execute(sessionId, catalogScenarioId, "curl external-api");
            }
            case 14 -> {
                commandService.execute(sessionId, catalogScenarioId, "docker ps");
                commandService.execute(sessionId, catalogScenarioId, "ss -lntp");
                commandService.execute(sessionId, catalogScenarioId, "systemctl status app");
            }
            case 15 -> {
                commandService.execute(sessionId, catalogScenarioId, "db connections");
                commandService.execute(sessionId, catalogScenarioId, "top");
                commandService.execute(sessionId, catalogScenarioId, "tail -n 20 /var/log/application.log");
            }
            case 16 -> {
                commandService.execute(sessionId, catalogScenarioId, "systemctl status nginx");
                commandService.execute(sessionId, catalogScenarioId, "curl localhost");
            }
            case 17 -> {
                commandService.execute(sessionId, catalogScenarioId, "curl-test");
                commandService.execute(sessionId, catalogScenarioId, "check-sg");
            }
            case 18 -> {
                commandService.execute(sessionId, catalogScenarioId, "curl-test");
                commandService.execute(sessionId, catalogScenarioId, "check-sg");
            }
            case 19 -> {
                commandService.execute(sessionId, catalogScenarioId, "systemctl status app");
                commandService.execute(sessionId, catalogScenarioId, "curl localhost");
            }
            case 20 -> {
                commandService.execute(sessionId, catalogScenarioId, "df -h");
                commandService.execute(sessionId, catalogScenarioId, "tail -n 20 /var/log/application.log");
            }
            default -> {
            }
        }
    }

    /** Phase 8 — run between consecutive fix commands in tests. */
    public static void verify(CommandService commandService, String sessionId, int catalogScenarioId) {
        int engineId = ScenarioCatalog.engineId(catalogScenarioId);
        switch (engineId) {
            case 2, 9, 14, 16, 19 -> commandService.execute(sessionId, catalogScenarioId, "curl localhost");
            case 10 -> commandService.execute(sessionId, catalogScenarioId, "aws elbv2 describe-target-health");
            default -> commandService.execute(sessionId, catalogScenarioId, "curl-test");
        }
    }
}
