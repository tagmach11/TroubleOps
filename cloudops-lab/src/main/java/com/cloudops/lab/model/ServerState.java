package com.cloudops.lab.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Mutable simulation state per active game session (Phase 2 will persist in GameStateService).
 */
public class ServerState {

    private boolean ec2Running = true;
    private boolean nginxRunning = true;
    private boolean applicationRunning = true;
    private boolean databaseRunning = true;
    private boolean port80Open = false;
    private boolean port443Open = true;
    private boolean naclAllowsInbound80 = true;
    private boolean publicSubnetRouteViaIgw = true;
    private boolean ec2HasPublicIp = true;
    private boolean securityGroupDeleted = false;
    private boolean databasePortOpen = true;
    private int diskUsagePercent = 45;
    private int cpuUsagePercent = 22;
    private int applicationPort = 8080;
    private int nginxUpstreamPort = 8080;
    private String dnsRecord = "10.0.1.50";
    private String healthCheckPath = "/healthcheck";
    private boolean iamS3Permission = false;
    private boolean natGatewayRoute = true;
    private int dbConnectionPoolMax = 30;
    private String browserStatus = "connection_timeout";
    private boolean resolved;

    private String apiBaseUrl = "https://api.production.local";
    private boolean dbPasswordCorrect = true;
    private String ec2PublicIp = "54.239.100.42";
    private String dnsHostname = "cloudops.local";
    private boolean s3BucketAllowsAppRole = true;
    private int dockerHostPort = 8080;
    private long applicationLogBytes = 1_073_741_824L;

    /** Scenario 2: restart blocked until reset-failed */
    private boolean systemdAppUnitFailed = false;
    /** Scenarios 5, 7: config on disk vs in-memory process env */
    private boolean appProcessEnvSynced = true;
    /** Scenario 6: app SG must allow MySQL egress to RDS */
    private boolean appSgMysqlClientAllowed = true;
    /** Scenario 9, 10: nginx must reload after upstream/path fix */
    private boolean nginxConfigReloaded = true;
    /** Scenario 13: private subnet NACL egress HTTPS */
    private boolean naclAllowsOutbound443 = true;

    public Map<String, Object> toMetricsMap() {
        Map<String, Object> m = new HashMap<>();
        m.put("cpu", cpuUsagePercent);
        m.put("memory", 62);
        m.put("disk", diskUsagePercent);
        m.put("networkIn", 1200);
        m.put("networkOut", 980);
        m.put("http5xx", resolved ? 0 : (browserStatus.contains("502") || browserStatus.contains("500") ? 42 : 0));
        m.put("responseTimeMs", browserStatus.equals("slow") ? 4200 : (resolved ? 120 : 180));
        m.put("dbConnections", resolved ? 8 : (dbConnectionPoolMax <= 5 ? 30 : 8));
        return m;
    }

    public boolean isApiBaseUrlProduction() {
        return apiBaseUrl != null && apiBaseUrl.toLowerCase().contains("production");
    }

    public boolean isDnsPointsToCurrentIp() {
        return ec2PublicIp != null && ec2PublicIp.equals(dnsRecord);
    }

    /** Scenario 1: full path from Internet to EC2:80 */
    public boolean isExternalHttpPathOpen() {
        return !securityGroupDeleted && port80Open && naclAllowsInbound80 && publicSubnetRouteViaIgw && ec2HasPublicIp;
    }

    public boolean isNaclAllowsInbound80() {
        return naclAllowsInbound80;
    }

    public void setNaclAllowsInbound80(boolean naclAllowsInbound80) {
        this.naclAllowsInbound80 = naclAllowsInbound80;
    }

    public boolean isPublicSubnetRouteViaIgw() {
        return publicSubnetRouteViaIgw;
    }

    public void setPublicSubnetRouteViaIgw(boolean publicSubnetRouteViaIgw) {
        this.publicSubnetRouteViaIgw = publicSubnetRouteViaIgw;
    }

    public boolean isEc2HasPublicIp() {
        return ec2HasPublicIp;
    }

    public void setEc2HasPublicIp(boolean ec2HasPublicIp) {
        this.ec2HasPublicIp = ec2HasPublicIp;
    }

    public boolean isSecurityGroupDeleted() {
        return securityGroupDeleted;
    }

    public void setSecurityGroupDeleted(boolean securityGroupDeleted) {
        this.securityGroupDeleted = securityGroupDeleted;
    }

    public boolean isEc2Running() {
        return ec2Running;
    }

    public void setEc2Running(boolean ec2Running) {
        this.ec2Running = ec2Running;
    }

    public boolean isNginxRunning() {
        return nginxRunning;
    }

    public void setNginxRunning(boolean nginxRunning) {
        this.nginxRunning = nginxRunning;
    }

    public boolean isApplicationRunning() {
        return applicationRunning;
    }

    public void setApplicationRunning(boolean applicationRunning) {
        this.applicationRunning = applicationRunning;
    }

    public boolean isDatabaseRunning() {
        return databaseRunning;
    }

    public void setDatabaseRunning(boolean databaseRunning) {
        this.databaseRunning = databaseRunning;
    }

    public boolean isPort80Open() {
        return port80Open;
    }

    public void setPort80Open(boolean port80Open) {
        this.port80Open = port80Open;
    }

    public boolean isPort443Open() {
        return port443Open;
    }

    public void setPort443Open(boolean port443Open) {
        this.port443Open = port443Open;
    }

    public boolean isDatabasePortOpen() {
        return databasePortOpen;
    }

    public void setDatabasePortOpen(boolean databasePortOpen) {
        this.databasePortOpen = databasePortOpen;
    }

    public int getDiskUsagePercent() {
        return diskUsagePercent;
    }

    public void setDiskUsagePercent(int diskUsagePercent) {
        this.diskUsagePercent = diskUsagePercent;
    }

    public int getCpuUsagePercent() {
        return cpuUsagePercent;
    }

    public void setCpuUsagePercent(int cpuUsagePercent) {
        this.cpuUsagePercent = cpuUsagePercent;
    }

    public int getApplicationPort() {
        return applicationPort;
    }

    public void setApplicationPort(int applicationPort) {
        this.applicationPort = applicationPort;
    }

    public int getNginxUpstreamPort() {
        return nginxUpstreamPort;
    }

    public void setNginxUpstreamPort(int nginxUpstreamPort) {
        this.nginxUpstreamPort = nginxUpstreamPort;
    }

    public String getDnsRecord() {
        return dnsRecord;
    }

    public void setDnsRecord(String dnsRecord) {
        this.dnsRecord = dnsRecord;
    }

    public String getHealthCheckPath() {
        return healthCheckPath;
    }

    public void setHealthCheckPath(String healthCheckPath) {
        this.healthCheckPath = healthCheckPath;
    }

    public boolean isIamS3Permission() {
        return iamS3Permission;
    }

    public void setIamS3Permission(boolean iamS3Permission) {
        this.iamS3Permission = iamS3Permission;
    }

    public boolean isNatGatewayRoute() {
        return natGatewayRoute;
    }

    public void setNatGatewayRoute(boolean natGatewayRoute) {
        this.natGatewayRoute = natGatewayRoute;
    }

    public int getDbConnectionPoolMax() {
        return dbConnectionPoolMax;
    }

    public void setDbConnectionPoolMax(int dbConnectionPoolMax) {
        this.dbConnectionPoolMax = dbConnectionPoolMax;
    }

    public String getBrowserStatus() {
        return browserStatus;
    }

    public void setBrowserStatus(String browserStatus) {
        this.browserStatus = browserStatus;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void setResolved(boolean resolved) {
        this.resolved = resolved;
    }

    public String getApiBaseUrl() {
        return apiBaseUrl;
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        this.apiBaseUrl = apiBaseUrl;
    }

    public boolean isDbPasswordCorrect() {
        return dbPasswordCorrect;
    }

    public void setDbPasswordCorrect(boolean dbPasswordCorrect) {
        this.dbPasswordCorrect = dbPasswordCorrect;
    }

    public String getEc2PublicIp() {
        return ec2PublicIp;
    }

    public void setEc2PublicIp(String ec2PublicIp) {
        this.ec2PublicIp = ec2PublicIp;
    }

    public String getDnsHostname() {
        return dnsHostname;
    }

    public void setDnsHostname(String dnsHostname) {
        this.dnsHostname = dnsHostname;
    }

    public boolean isS3BucketAllowsAppRole() {
        return s3BucketAllowsAppRole;
    }

    public void setS3BucketAllowsAppRole(boolean s3BucketAllowsAppRole) {
        this.s3BucketAllowsAppRole = s3BucketAllowsAppRole;
    }

    public int getDockerHostPort() {
        return dockerHostPort;
    }

    public void setDockerHostPort(int dockerHostPort) {
        this.dockerHostPort = dockerHostPort;
    }

    public long getApplicationLogBytes() {
        return applicationLogBytes;
    }

    public void setApplicationLogBytes(long applicationLogBytes) {
        this.applicationLogBytes = applicationLogBytes;
    }

    public boolean isSystemdAppUnitFailed() {
        return systemdAppUnitFailed;
    }

    public void setSystemdAppUnitFailed(boolean systemdAppUnitFailed) {
        this.systemdAppUnitFailed = systemdAppUnitFailed;
    }

    public boolean isAppProcessEnvSynced() {
        return appProcessEnvSynced;
    }

    public void setAppProcessEnvSynced(boolean appProcessEnvSynced) {
        this.appProcessEnvSynced = appProcessEnvSynced;
    }

    public boolean isAppSgMysqlClientAllowed() {
        return appSgMysqlClientAllowed;
    }

    public void setAppSgMysqlClientAllowed(boolean appSgMysqlClientAllowed) {
        this.appSgMysqlClientAllowed = appSgMysqlClientAllowed;
    }

    public boolean isNginxConfigReloaded() {
        return nginxConfigReloaded;
    }

    public void setNginxConfigReloaded(boolean nginxConfigReloaded) {
        this.nginxConfigReloaded = nginxConfigReloaded;
    }

    public boolean isNaclAllowsOutbound443() {
        return naclAllowsOutbound443;
    }

    public void setNaclAllowsOutbound443(boolean naclAllowsOutbound443) {
        this.naclAllowsOutbound443 = naclAllowsOutbound443;
    }

    public boolean isScenario2Operational() {
        return applicationRunning && !systemdAppUnitFailed;
    }

    public boolean isScenario3Operational() {
        return diskUsagePercent < 95 && applicationRunning && nginxRunning;
    }

    public boolean isScenario4Operational() {
        return cpuUsagePercent < 80 && dbConnectionPoolMax >= 30;
    }

    public boolean isScenario5Operational() {
        return isApiBaseUrlProduction() && appProcessEnvSynced && applicationRunning;
    }

    public boolean isScenario6DbReachable() {
        return databasePortOpen && appSgMysqlClientAllowed;
    }

    public boolean isScenario7DbAuthOperational() {
        return dbPasswordCorrect && appProcessEnvSynced && applicationRunning;
    }

    public boolean isScenario8PublicDnsCorrect() {
        return isDnsPointsToCurrentIp() && ec2HasPublicIp;
    }

    public boolean isScenario9NginxPathOk() {
        return nginxUpstreamPort == applicationPort && nginxConfigReloaded;
    }

    public boolean isScenario10AlbHealthy() {
        return "/health".equals(healthCheckPath)
                && nginxUpstreamPort == applicationPort
                && nginxConfigReloaded;
    }

    public boolean isScenario11S3AccessOk() {
        return iamS3Permission && s3BucketAllowsAppRole;
    }

    public boolean isScenario12S3AccessOk() {
        return iamS3Permission && s3BucketAllowsAppRole;
    }

    public boolean isScenario13PrivateEgressOk() {
        return natGatewayRoute && naclAllowsOutbound443;
    }

    public boolean isScenario14DockerPublished() {
        return dockerHostPort == applicationPort && applicationRunning;
    }

    public boolean isScenario15Stable() {
        return dbConnectionPoolMax >= 30 && cpuUsagePercent < 80;
    }

    public boolean isScenario16NginxUp() {
        return nginxRunning && applicationRunning;
    }

    public boolean isScenario17HttpSgOpen() {
        return port80Open;
    }

    public boolean isScenario18HttpsSgOpen() {
        return port443Open;
    }

    public boolean isScenario19AppRunning() {
        return applicationRunning;
    }

    public boolean isScenario20DiskAndAppOk() {
        return diskUsagePercent < 95 && applicationRunning;
    }
}
