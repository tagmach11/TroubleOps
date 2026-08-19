package com.cloudops.lab.service;

import com.cloudops.lab.dto.TerminalExecuteResponse;
import com.cloudops.lab.support.TrainingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ScenarioMinimumCommandTests {

    @Autowired
    CommandService commandService;

    @Autowired
    GameStateService gameStateService;

    @Test
    void scenario06_rdsSgAllow3306() {
        String sid = gameStateService.createSession(12);
        TrainingTestSupport.investigate(commandService, sid, 12);
        commandService.execute(sid, 12, "rds allow web-sg 3306");
        TrainingTestSupport.verify(commandService, sid, 12);
        commandService.execute(sid, 12, "sg allow 3306");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario6DbReachable());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario07_dbPasswordFix() {
        String sid = gameStateService.createSession(13);
        TrainingTestSupport.investigate(commandService, sid, 13);
        commandService.execute(sid, 13, "config set db_password secret");
        TrainingTestSupport.verify(commandService, sid, 13);
        commandService.execute(sid, 13, "systemctl restart app");
        assertTrue(gameStateService.getSession(sid).serverState.isDbPasswordCorrect());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario08_dnsSetToEc2Ip() {
        String sid = gameStateService.createSession(14);
        TrainingTestSupport.investigate(commandService, sid, 14);
        String ip = gameStateService.getSession(sid).serverState.getEc2PublicIp();
        commandService.execute(sid, 14, "dns set cloudops.local " + ip);
        TrainingTestSupport.verify(commandService, sid, 14);
        commandService.execute(sid, 14, "ec2 assign-public-ip");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario8PublicDnsCorrect());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario09_nginxUpstream8080() {
        String sid = gameStateService.createSession(7);
        TrainingTestSupport.investigate(commandService, sid, 7);
        commandService.execute(sid, 7, "nginx set upstream localhost:8080");
        TrainingTestSupport.verify(commandService, sid, 7);
        commandService.execute(sid, 7, "systemctl restart nginx");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario9NginxPathOk());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario10_albHealthPath() {
        String sid = gameStateService.createSession(15);
        TrainingTestSupport.investigate(commandService, sid, 15);
        commandService.execute(sid, 15, "nginx set upstream localhost:8080");
        TrainingTestSupport.verify(commandService, sid, 15);
        commandService.execute(sid, 15, "systemctl restart nginx");
        TrainingTestSupport.verify(commandService, sid, 15);
        commandService.execute(sid, 15, "alb set-health-path /health");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario10AlbHealthy());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario11_iamAttachS3Policy() {
        String sid = gameStateService.createSession(18);
        TrainingTestSupport.investigate(commandService, sid, 18);
        commandService.execute(sid, 18, "iam attach-policy S3ReadOnly");
        TrainingTestSupport.verify(commandService, sid, 18);
        commandService.execute(sid, 18, "s3 allow-role app-role");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario11S3AccessOk());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario12_s3AllowRole() {
        String sid = gameStateService.createSession(19);
        TrainingTestSupport.investigate(commandService, sid, 19);
        commandService.execute(sid, 19, "iam attach-policy S3ReadOnly");
        TrainingTestSupport.verify(commandService, sid, 19);
        commandService.execute(sid, 19, "s3 allow-role app-role");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario12S3AccessOk());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario13_natRoute() {
        String sid = gameStateService.createSession(17);
        TrainingTestSupport.investigate(commandService, sid, 17);
        commandService.execute(sid, 17, "route add 0.0.0.0/0 nat-gateway");
        TrainingTestSupport.verify(commandService, sid, 17);
        commandService.execute(sid, 17, "nacl allow 443");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario13PrivateEgressOk());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario14_dockerRemap() {
        String sid = gameStateService.createSession(8);
        TrainingTestSupport.investigate(commandService, sid, 8);
        commandService.execute(sid, 8, "docker remap app 8080:8080");
        TrainingTestSupport.verify(commandService, sid, 8);
        commandService.execute(sid, 8, "systemctl restart app");
        assertTrue(gameStateService.getSession(sid).serverState.isScenario14DockerPublished());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }

    @Test
    void scenario15_deploymentRollback() {
        String sid = gameStateService.createSession(20);
        TrainingTestSupport.investigate(commandService, sid, 20);
        TerminalExecuteResponse r = commandService.execute(sid, 20, "deployment rollback");
        assertTrue(r.isStateChanged());
        assertTrue(gameStateService.getSession(sid).serverState.isResolved());
    }
}
