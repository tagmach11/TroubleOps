package com.cloudops.lab.service;

import com.cloudops.lab.model.ServerState;
import org.springframework.stereotype.Service;

/**
 * Per-engine initial {@link ServerState} and derived symptoms (browser, metrics).
 */
@Service
public class ScenarioStateEngine {

    public ServerState createInitialState(int engineId) {
        ServerState state = new ServerState();
        switch (engineId) {
            case 1 -> {
                state.setPort80Open(false);
                state.setPort443Open(true);
                state.setNaclAllowsInbound80(false);
                state.setPublicSubnetRouteViaIgw(false);
                state.setEc2HasPublicIp(false);
            }
            case 2 -> {
                state.setApplicationRunning(false);
                state.setSystemdAppUnitFailed(true);
            }
            case 3 -> {
                state.setDiskUsagePercent(100);
                state.setApplicationLogBytes(18L * 1024 * 1024 * 1024);
                state.setApplicationRunning(false);
                state.setNginxRunning(false);
            }
            case 4 -> {
                state.setCpuUsagePercent(98);
                state.setDbConnectionPoolMax(5);
            }
            case 5 -> {
                state.setApiBaseUrl("https://api.staging.local");
                state.setAppProcessEnvSynced(false);
                state.setApplicationRunning(true);
            }
            case 6 -> {
                state.setDatabasePortOpen(false);
                state.setAppSgMysqlClientAllowed(false);
            }
            case 7 -> {
                state.setDbPasswordCorrect(false);
                state.setAppProcessEnvSynced(false);
                state.setApplicationRunning(true);
            }
            case 8 -> {
                state.setDnsRecord("203.0.113.10");
                state.setEc2PublicIp("54.239.100.42");
                state.setEc2HasPublicIp(false);
            }
            case 9 -> {
                state.setNginxUpstreamPort(8081);
                state.setNginxConfigReloaded(false);
            }
            case 10 -> {
                state.setHealthCheckPath("/healthcheck");
                state.setNginxUpstreamPort(8081);
                state.setNginxConfigReloaded(false);
            }
            case 11 -> {
                state.setIamS3Permission(false);
                state.setS3BucketAllowsAppRole(false);
            }
            case 12 -> {
                state.setIamS3Permission(false);
                state.setS3BucketAllowsAppRole(false);
            }
            case 13 -> {
                state.setNatGatewayRoute(false);
                state.setNaclAllowsOutbound443(false);
            }
            case 14 -> {
                state.setDockerHostPort(8081);
                state.setApplicationRunning(false);
            }
            case 15 -> {
                state.setDbConnectionPoolMax(5);
                state.setCpuUsagePercent(98);
            }
            case 16 -> {
                state.setNginxRunning(false);
                state.setApplicationRunning(true);
            }
            case 17 -> state.setPort80Open(false);
            case 18 -> state.setPort443Open(false);
            case 19 -> {
                state.setApplicationRunning(false);
                state.setSystemdAppUnitFailed(false);
            }
            case 20 -> {
                state.setDiskUsagePercent(100);
                state.setApplicationLogBytes(18L * 1024 * 1024 * 1024);
                state.setApplicationRunning(false);
                state.setNginxRunning(true);
            }
            default -> {
            }
        }
        refreshDerivedState(engineId, state);
        return state;
    }

    public void refreshDerivedState(int engineId, ServerState state) {
        if (state.isResolved()) {
            state.setBrowserStatus("ok");
            state.setCpuUsagePercent(Math.min(state.getCpuUsagePercent(), 35));
            if (state.getDiskUsagePercent() >= 100) {
                state.setDiskUsagePercent(55);
            }
            return;
        }

        String symptom = switch (engineId) {
            case 1 -> state.isExternalHttpPathOpen() ? "ok" : "connection_timeout";
            case 2 -> state.isScenario2Operational() ? "ok" : "502";
            case 3 -> state.isScenario3Operational() ? "ok" : "500";
            case 4 -> state.isScenario4Operational() ? "ok" : "slow";
            case 5 -> state.isScenario5Operational() ? "ok" : "500";
            case 6 -> state.isScenario6DbReachable() ? "ok" : "500";
            case 7 -> state.isScenario7DbAuthOperational() ? "ok" : "500";
            case 8 -> state.isScenario8PublicDnsCorrect() ? "ok" : "dns_nxdomain";
            case 9 -> state.isScenario9NginxPathOk() ? "ok" : "502";
            case 10 -> state.isScenario10AlbHealthy() ? "ok" : "503";
            case 11 -> state.isScenario11S3AccessOk() ? "ok" : "500";
            case 12 -> state.isScenario12S3AccessOk() ? "ok" : "403";
            case 13 -> state.isScenario13PrivateEgressOk() ? "ok" : "500";
            case 14 -> state.isScenario14DockerPublished() ? "ok" : "connection_timeout";
            case 15 -> state.isScenario15Stable() ? "ok" : "502";
            case 16 -> state.isScenario16NginxUp() ? "ok" : "502";
            case 17 -> state.isScenario17HttpSgOpen() ? "ok" : "connection_timeout";
            case 18 -> state.isScenario18HttpsSgOpen() ? "ok" : "503";
            case 19 -> state.isScenario19AppRunning() ? "ok" : "502";
            case 20 -> state.isScenario20DiskAndAppOk() ? "ok" : "500";
            default -> "500";
        };
        state.setBrowserStatus(symptom);
    }

    public boolean evaluateResolution(int engineId, ServerState state) {
        boolean fixed = switch (engineId) {
            case 1 -> state.isExternalHttpPathOpen();
            case 2 -> state.isScenario2Operational();
            case 3 -> state.isScenario3Operational();
            case 4 -> state.isScenario4Operational();
            case 5 -> state.isScenario5Operational();
            case 6 -> state.isScenario6DbReachable();
            case 7 -> state.isScenario7DbAuthOperational();
            case 8 -> state.isScenario8PublicDnsCorrect();
            case 9 -> state.isScenario9NginxPathOk();
            case 10 -> state.isScenario10AlbHealthy();
            case 11 -> state.isScenario11S3AccessOk();
            case 12 -> state.isScenario12S3AccessOk();
            case 13 -> state.isScenario13PrivateEgressOk();
            case 14 -> state.isScenario14DockerPublished();
            case 15 -> state.isScenario15Stable();
            case 16 -> state.isScenario16NginxUp();
            case 17 -> state.isScenario17HttpSgOpen();
            case 18 -> state.isScenario18HttpsSgOpen();
            case 19 -> state.isScenario19AppRunning();
            case 20 -> state.isScenario20DiskAndAppOk();
            default -> false;
        };
        if (fixed) {
            state.setResolved(true);
            refreshDerivedState(engineId, state);
        }
        return fixed;
    }
}
