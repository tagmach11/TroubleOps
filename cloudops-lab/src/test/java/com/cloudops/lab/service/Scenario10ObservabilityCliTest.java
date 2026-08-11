package com.cloudops.lab.service;

import com.cloudops.lab.dto.TerminalExecuteResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 6 — engine #10 (catalog scenario #15 ALB health) diagnosable via AWS CLI only.
 */
@SpringBootTest
class Scenario10ObservabilityCliTest {

    private static final int CATALOG_SCENARIO = 15;
    private static final int ENGINE_ID = 10;

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void scenario10CliObservabilityFlow() {
        String sessionId = gameStateService.createSession(CATALOG_SCENARIO);
        GameStateService.SessionState session = gameStateService.getSession(sessionId);
        assert session.engineId == ENGINE_ID;
        session.simulationMinute = 5;

        TerminalExecuteResponse alarms = commandService.execute(
                sessionId, CATALOG_SCENARIO, "aws cloudwatch describe-alarms");
        assertTrue(alarms.getOutput().contains("prod-alb-unhealthy-hosts"));
        assertTrue(alarms.getOutput().contains("ALARM"));
        assertTrue(alarms.getOutput().contains("UnHealthyHostCount"));

        TerminalExecuteResponse metricData = commandService.execute(
                sessionId, CATALOG_SCENARIO,
                "aws cloudwatch get-metric-data --namespace AWS/ApplicationELB "
                        + "--metric-name UnHealthyHostCount --period 60 --statistics Maximum");
        assertTrue(metricData.getOutput().contains("MetricDataResults"));
        assertTrue(metricData.getOutput().contains("2026-08-07T14:"));
        assertTrue(metricData.getOutput().contains("Z"));

        TerminalExecuteResponse targetHealth = commandService.execute(
                sessionId, CATALOG_SCENARIO, "aws elbv2 describe-target-health");
        assertTrue(targetHealth.getOutput().contains("unhealthy"));

        TerminalExecuteResponse logGroups = commandService.execute(
                sessionId, CATALOG_SCENARIO, "aws logs describe-log-groups");
        assertTrue(logGroups.getOutput().contains("/aws/nginx/error"));

        TerminalExecuteResponse logs = commandService.execute(
                sessionId, CATALOG_SCENARIO,
                "aws logs filter-log-events --log-group-name /aws/nginx/error "
                        + "--filter-pattern upstream --limit 5");
        assertTrue(logs.getOutput().contains("\"events\""));

        TerminalExecuteResponse listMetrics = commandService.execute(
                sessionId, CATALOG_SCENARIO, "aws cloudwatch list-metrics --namespace AWS/ApplicationELB");
        assertTrue(listMetrics.getOutput().contains("UnHealthyHostCount"));
    }
}
