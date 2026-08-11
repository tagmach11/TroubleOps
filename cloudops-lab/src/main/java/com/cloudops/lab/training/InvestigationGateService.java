package com.cloudops.lab.training;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class InvestigationGateService {

    private final ScenarioTrainingRegistry registry;

    public InvestigationGateService(ScenarioTrainingRegistry registry) {
        this.registry = registry;
    }

    public CommandResult blockResolutionIfNeeded(GameStateService.SessionState session) {
        Set<String> missing = registry.missingTags(session.scenarioId, session.investigationTags);
        if (missing.isEmpty()) {
            return null;
        }
        String hint = suggestCommands(missing);
        return new CommandResult(
                """
                ⚠ 원인 파악 없이 변경은 실무에서 위험합니다.
                아래 조사를 먼저 수행한 뒤 수정하세요.
                누락된 단서: %s
                %s"""
                        .formatted(missing.stream().sorted().collect(Collectors.joining(", ")), hint),
                false,
                -15,
                CommandResult.CommandKind.INVESTIGATION,
                null);
    }

    private String suggestCommands(Set<String> missing) {
        List<String> cmds = new ArrayList<>();
        if (missing.contains("curl-ext")) {
            cmds.add("curl-test");
            cmds.add("curl http://cloudops.local/");
        }
        if (missing.contains("sg")) {
            cmds.add("check-sg");
        }
        if (missing.contains("nacl")) {
            cmds.add("check-nacl");
        }
        if (missing.contains("network")) {
            cmds.add("network route-table");
        }
        if (missing.contains("egress")) {
            cmds.add("curl external-api");
        }
        if (missing.contains("ec2")) {
            cmds.add("aws ec2 describe-instances");
        }
        if (missing.contains("app-service")) {
            cmds.add("systemctl status app");
        }
        if (missing.contains("curl-app")) {
            cmds.add("curl localhost");
        }
        if (missing.contains("disk")) {
            cmds.add("df -h");
        }
        if (missing.contains("cpu")) {
            cmds.add("top");
        }
        if (missing.contains("config") || missing.contains("env")) {
            cmds.add("config show");
        }
        if (missing.contains("db-port")) {
            cmds.add("nc -zv db-server 3306");
        }
        if (missing.contains("db-auth")) {
            cmds.add("mysql-connect-test");
        }
        if (missing.contains("dns")) {
            cmds.add("nslookup cloudops.local");
        }
        if (missing.contains("nginx-conf")) {
            cmds.add("cat /etc/nginx/sites-enabled/app.conf");
        }
        if (missing.contains("nginx-log")) {
            cmds.add("tail /var/log/nginx/error.log");
        }
        if (missing.contains("ports")) {
            cmds.add("ss -lntp");
        }
        if (missing.contains("alb")) {
            cmds.add("aws elbv2 describe-target-health");
        }
        if (missing.contains("health")) {
            cmds.add("curl http://localhost/health");
        }
        if (missing.contains("iam")) {
            cmds.add("aws iam list-attached-role-policies");
        }
        if (missing.contains("s3")) {
            cmds.add("aws s3api get-bucket-policy");
        }
        if (missing.contains("docker")) {
            cmds.add("docker ps");
        }
        if (missing.contains("db")) {
            cmds.add("db connections");
        }
        if (missing.contains("app-log")) {
            cmds.add("tail -n 50 /var/log/application.log");
        }
        if (missing.contains("process")) {
            cmds.add("ps aux | grep java");
        }
        if (missing.contains("nginx")) {
            cmds.add("systemctl status nginx");
        }

        LinkedHashSet<String> unique = new LinkedHashSet<>(cmds);
        if (unique.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("권장 — 명령은 한 줄에 하나씩 Enter (↑↓로 이전 명령):\n");
        for (String cmd : unique) {
            sb.append("  › ").append(cmd).append('\n');
        }
        return sb.toString().stripTrailing();
    }
}
