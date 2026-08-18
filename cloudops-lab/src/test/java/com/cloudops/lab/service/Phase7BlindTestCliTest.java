package com.cloudops.lab.service;

import com.cloudops.lab.dto.TerminalExecuteResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 7 blind-test proxy — catalog #7, #10, #16 diagnosable via CLI/Console observability only.
 * Human blind test protocol: {@code docs/BLIND_TEST_PHASE7.md}
 */
@SpringBootTest
class Phase7BlindTestCliTest {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void catalog07_identifiesNginxUpstreamLayerViaCli() {
        int catalog = 7;
        String sessionId = gameStateService.createSession(catalog);
        GameStateService.SessionState session = gameStateService.getSession(sessionId);
        session.simulationMinute = 5;

        TerminalExecuteResponse alarms = commandService.execute(sessionId, catalog, "aws cloudwatch describe-alarms");
        assertTrue(alarms.getOutput().contains("502") || alarms.getOutput().contains("HTTPCode_ELB_502"));

        TerminalExecuteResponse logs = commandService.execute(sessionId, catalog,
                "aws logs filter-log-events --log-group-name /aws/nginx/error --filter-pattern upstream --limit 10");
        assertTrue(logs.getOutput().contains("upstream") || logs.getOutput().contains("502"),
                "nginx/upstream layer evidence in logs");

        TerminalExecuteResponse metrics = commandService.execute(sessionId, catalog,
                "aws cloudwatch get-metric-data --namespace AWS/ApplicationELB "
                        + "--metric-name HTTPCode_ELB_502_Count --period 60 --statistics Sum");
        assertTrue(metrics.getOutput().contains("MetricDataResults"));
    }

    @Test
    void catalog10_identifiesDiskLayerViaCli() {
        int catalog = 10;
        String sessionId = gameStateService.createSession(catalog);
        GameStateService.SessionState session = gameStateService.getSession(sessionId);
        session.simulationMinute = 5;

        TerminalExecuteResponse alarms = commandService.execute(sessionId, catalog, "aws cloudwatch describe-alarms");
        assertTrue(alarms.getOutput().contains("DiskUtilization") || alarms.getOutput().contains("disk-critical"));
        assertTrue(alarms.getOutput().contains("ALARM"));

        TerminalExecuteResponse logs = commandService.execute(sessionId, catalog,
                "aws logs filter-log-events --log-group-name /aws/ec2/cloudops-app "
                        + "--filter-pattern ERROR --limit 10");
        assertTrue(logs.getOutput().contains("No space left on device")
                        || logs.getOutput().contains("Write failed"),
                "disk/storage layer evidence in app logs");

        TerminalExecuteResponse metricFilter = commandService.execute(sessionId, catalog,
                "aws cloudwatch list-metrics --namespace CloudOps/Application");
        assertTrue(metricFilter.getOutput().contains("Application5xxCount")
                || metricFilter.getOutput().contains("CloudOps"));
    }

    @Test
    void catalog16_identifiesNetworkLayerViaCli() {
        int catalog = 16;
        String sessionId = gameStateService.createSession(catalog);
        GameStateService.SessionState session = gameStateService.getSession(sessionId);
        session.simulationMinute = 5;

        TerminalExecuteResponse alarms = commandService.execute(sessionId, catalog, "aws cloudwatch describe-alarms");
        assertTrue(alarms.getOutput().contains("TargetConnectionErrorCount")
                || alarms.getOutput().contains("connection-errors"));
        assertTrue(alarms.getOutput().contains("LoadBalancer")
                || alarms.getOutput().contains("TargetGroup"),
                "ELB dimensions visible in CLI output");

        TerminalExecuteResponse logs = commandService.execute(sessionId, catalog,
                "aws logs filter-log-events --log-group-name /aws/ec2/cloudops-app "
                        + "--filter-pattern ERROR --limit 10");
        assertTrue(logs.getOutput().contains("Connection refused")
                        || logs.getOutput().contains("ELB"),
                "network path layer evidence in logs");

        TerminalExecuteResponse ext = commandService.execute(sessionId, catalog, "curl-test");
        assertTrue(ext.getOutput().contains("timed out") || ext.getOutput().contains("Connection")
                        || ext.getOutput().contains("refused"),
                "external symptom confirms user-facing path failure");
    }
}
