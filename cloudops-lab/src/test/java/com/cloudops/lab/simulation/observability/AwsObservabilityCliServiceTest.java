package com.cloudops.lab.simulation.observability;

import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.service.MonitoringService;
import com.cloudops.lab.service.ScenarioStateEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AwsObservabilityCliServiceTest {

    private AwsObservabilityCliService cliService;
    private ScenarioStateEngine scenarioStateEngine;

    @BeforeEach
    void setUp() {
        scenarioStateEngine = new ScenarioStateEngine();
        MonitoringService monitoringService = new MonitoringService(scenarioStateEngine);
        MetricFilterService metricFilterService = new MetricFilterService(new CloudWatchLogsService());
        CloudWatchAlarmService alarmService = new CloudWatchAlarmService(monitoringService, metricFilterService);
        MetricTimeSeriesService timeSeriesService = new MetricTimeSeriesService(monitoringService, metricFilterService);
        cliService = new AwsObservabilityCliService(alarmService, timeSeriesService, new CloudWatchLogsService());
    }

    @Test
    void describeAlarmsUsesConsoleAlarmNames() {
        GameStateService.SessionState session = session(10);
        session.simulationMinute = 5;
        String json = cliService.describeAlarms(session);
        assertTrue(json.contains("\"AlarmName\": \"prod-alb-unhealthy-hosts\""));
        assertTrue(json.contains("\"StateValue\": \"ALARM\""));
        assertTrue(json.contains("\"Namespace\": \"AWS/ApplicationELB\""));
    }

    @Test
    void getMetricDataReturnsIsoTimestampsMatchingGraph() {
        GameStateService.SessionState session = session(10);
        session.simulationMinute = 8;
        ParsedCommand cmd = parse(
                "aws cloudwatch get-metric-data --namespace AWS/ApplicationELB "
                        + "--metric-name UnHealthyHostCount --period 60 --statistics Maximum");
        String json = cliService.getMetricData(session, cmd);
        assertTrue(json.contains("\"Timestamps\""));
        assertTrue(json.contains("2026-08-07T14:08:00Z"));
        assertTrue(json.contains("\"Values\""));
    }

    @Test
    void listMetricsFiltersByNamespace() {
        GameStateService.SessionState session = session(3);
        String json = cliService.listMetrics(session, "AWS/EC2");
        assertTrue(json.contains("\"MetricName\": \"CPUUtilization\""));
        assertTrue(json.contains("\"Namespace\": \"AWS/EC2\""));
    }

    @Test
    void describeLogGroupsMatchesApiShape() {
        GameStateService.SessionState session = session(2);
        String json = cliService.describeLogGroups(session);
        assertTrue(json.contains("\"logGroupName\": \"/aws/ec2/cloudops-app\""));
        assertTrue(json.contains("\"logGroupArn\""));
    }

    @Test
    void filterLogEventsReturnsEventsArray() {
        GameStateService.SessionState session = session(3);
        ParsedCommand cmd = parse(
                "aws logs filter-log-events --log-group-name /aws/ec2/cloudops-app "
                        + "--filter-pattern No --limit 10");
        String json = cliService.filterLogEvents(session, cmd);
        assertTrue(json.contains("\"events\""));
        assertTrue(json.contains("No space"));
    }

    private GameStateService.SessionState session(int engineId) {
        GameStateService.SessionState session = new GameStateService.SessionState();
        session.engineId = engineId;
        session.scenarioId = engineId;
        session.serverState = scenarioStateEngine.createInitialState(engineId);
        return session;
    }

    private static ParsedCommand parse(String raw) {
        return new ParsedCommand(raw, java.util.Arrays.asList(raw.split(" ")), raw.split(" ")[0], false);
    }
}
