package com.cloudops.lab.simulation.reasoning;

import com.cloudops.lab.scenario.ScenarioCatalog;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Real-world incident patterns and legitimate inference chains per simulation engine.
 */
@Component
public class ScenarioReasoningLibrary {

    private final Map<Integer, ReasoningBlueprint> byEngine;

    public ScenarioReasoningLibrary() {
        byEngine = new LinkedHashMap<>();
        register(1, "Public web unreachable — layered network (SG, NACL, route, public IP)",
                List.of(
                        step("symptom-ext", "Confirm external user path fails", "Start from the customer/browser symptom before touching infra.", tags("curl-ext")),
                        step("sg", "Validate security group path", "Most public outages are SG or NACL before application bugs.", tags("sg")),
                        step("nacl", "Validate subnet NACL", "SG open but still timing out often means NACL or routing.", tags("nacl")),
                        step("route", "Validate route to IGW/NAT", "Private subnet or missing IGW route blocks inbound return path.", tags("network"))
                ),
                List.of("Opening all ports 0-65535", "Rebooting before checking SG/NACL/route"));
        register(2, "502 with app up — reverse proxy or upstream path",
                List.of(
                        step("app", "Confirm app process vs edge", "502 at edge often means nginx/upstream not app JVM crash alone.", tags("app-service")),
                        step("proc", "Inspect process table", "Verify whether Java listens on expected port.", tags("process")),
                        step("curl-local", "curl localhost / app port", "Separate edge failure from app not listening.", tags("curl-app"))
                ),
                List.of("Restarting app before checking nginx/upstream"));
        register(3, "Disk full cascade — logs fill disk, services fail",
                List.of(
                        step("disk", "Check filesystem capacity", "Full disk is a common root cause for nginx/app failing together.", tags("disk")),
                        step("logs", "Inspect application logs", "Identify runaway logs or crash loop filling disk.", tags("app-log")),
                        step("nginx", "Check nginx after disk", "Proxy may fail to write logs or start when disk is full.", tags("nginx"))
                ),
                List.of("Deleting arbitrary files without identifying log source"));
        register(4, "High CPU / pool misconfiguration",
                List.of(
                        step("cpu", "Confirm CPU vs saturation", "Distinguish CPU spike from thread pool exhaustion.", tags("cpu")),
                        step("cfg", "Review datasource / pool settings", "Pool too small causes latency and errors under load.", tags("config"))
                ),
                List.of("Scaling out before checking pool and config"));
        register(5, "Wrong API endpoint / config not reloaded",
                List.of(
                        step("cfg", "Review application config", "Staging URL in prod is a classic post-deploy incident.", tags("config")),
                        step("env", "Compare runtime env", "Process may still hold old env until restart.", tags("env")),
                        step("logs", "Correlate 5xx with upstream errors", "Logs show wrong host or connection refused to staging.", tags("app-log"))
                ),
                List.of("Changing code without verifying config + restart"));
        register(6, "RDS unreachable — SG between app and database",
                List.of(
                        step("port", "Test DB port reachability", "nc/mysql test isolates network from auth.", tags("db-port")),
                        step("sg", "Review SG rules for 3306", "RDS SG and app egress must both allow DB port.", tags("sg"))
                ),
                List.of("Opening RDS to 0.0.0.0/0"));
        register(7, "DB authentication / credential drift",
                List.of(
                        step("auth", "Test DB auth", "Separate network OK from password/secret mismatch.", tags("db-auth")),
                        step("cfg", "Inspect DB credentials in config", "Rotation without app reload causes auth errors.", tags("config")),
                        step("app", "Check app service health", "App may crash-loop on failed DB connect.", tags("app-service"))
                ),
                List.of("Rotating password without coordinated app restart"));
        register(8, "DNS / public IP mismatch",
                List.of(
                        step("dns", "Resolve service hostname", "Route53 stale A record is common after instance replace.", tags("dns")),
                        step("ec2", "Confirm instance public IP", "DNS must point to current public address.", tags("ec2")),
                        step("ext", "External curl check", "Validate end-user resolution path.", tags("curl-ext"))
                ),
                List.of("Changing DNS before confirming target IP"));
        register(9, "Nginx upstream wrong port — local 502",
                List.of(
                        step("ngx-cfg", "Read nginx upstream config", "Upstream pointing at wrong port causes 502 while app is healthy.", tags("nginx-conf")),
                        step("ngx-log", "Check nginx error log", "Connection refused upstream appears in error.log.", tags("nginx-log")),
                        step("ports", "Verify listening ports", "ss confirms who listens on 80/8080.", tags("ports"))
                ),
                List.of("Restarting app without checking nginx upstream"));
        register(10, "ALB unhealthy targets — health check vs upstream",
                List.of(
                        step("health", "Hit health path locally", "ALB marks targets unhealthy on failed health checks.", tags("health")),
                        step("alb", "Describe target health", "See which targets fail and why (HTTP code).", tags("alb")),
                        step("ngx-cfg", "Align nginx with app port", "Wrong upstream breaks health and user traffic together.", tags("nginx-conf"))
                ),
                List.of("Changing ALB only without fixing upstream/health path"));
        register(11, "S3 access — IAM policy + bucket policy",
                List.of(
                        step("iam", "List attached role policies", "App role may lack s3:GetObject.", tags("iam")),
                        step("s3", "Read bucket policy", "Bucket policy may deny role even when IAM allows.", tags("s3")),
                        step("logs", "App logs for AccessDenied", "SDK errors confirm IAM/S3 policy issue.", tags("app-log"))
                ),
                List.of("Making bucket public instead of fixing role/policy"));
        register(12, "S3 + IAM (dual policy)",
                List.of(
                        step("s3", "Bucket policy first", "Bucket explicit deny overrides broad IAM.", tags("s3")),
                        step("iam", "Role policies second", "Ensure role trust and permissions align.", tags("iam"))
                ),
                List.of("Attaching admin policy instead of least privilege fix"));
        register(13, "Private subnet egress — NAT route and NACL",
                List.of(
                        step("net", "Review route tables", "Missing 0.0.0.0/0 → NAT breaks outbound API calls.", tags("network")),
                        step("egress", "Test external API curl", "Confirm symptom is egress not ingress.", tags("egress"))
                ),
                List.of("Opening inbound SG instead of fixing NAT/NACL egress"));
        register(14, "Docker port mapping / app not bound",
                List.of(
                        step("docker", "Inspect container publish ports", "Host port mismatch causes external failure.", tags("docker")),
                        step("ports", "Host listening sockets", "Verify docker publish matches app.", tags("ports")),
                        step("app", "App systemd status", "Container app may be down inside host.", tags("app-service"))
                ),
                List.of("Publishing 80:80 without app listening in container"));
        register(15, "Pool exhaustion / deploy regression",
                List.of(
                        step("db", "DB connections metric", "Pool max too low shows as DB timeouts and 5xx.", tags("db")),
                        step("logs", "Stack traces / pool errors", "Logs mention pool exhausted or wait timeout.", tags("app-log")),
                        step("cpu", "CPU vs pool", "CPU normal with errors suggests pool or downstream not CPU.", tags("cpu"))
                ),
                List.of("Rollback without identifying pool/config regression"));
        register(16, "Nginx stopped — edge down",
                List.of(
                        step("ngx", "nginx status", "Edge service down while app runs causes 502.", tags("nginx")),
                        step("curl", "Local app curl", "Confirm app healthy behind dead proxy.", tags("curl-app"))
                ),
                List.of("Scaling app while nginx is stopped"));
        register(17, "SG-only HTTP block",
                List.of(
                        step("ext", "External path test", "Timeout with healthy instance often SG.", tags("curl-ext")),
                        step("sg", "SG inbound rules", "Verify port 80/443 from expected CIDR.", tags("sg"))
                ),
                List.of("Changing NACL before SG when only 80 is blocked"));
        register(18, "SG regression variant",
                List.of(
                        step("ext", "External curl", "Confirm user-visible failure.", tags("curl-ext")),
                        step("sg", "SG diff mindset", "Recent change often SG rollback missing rule.", tags("sg"))
                ),
                List.of("Full port open as quick fix"));
        register(19, "App process stopped — simple restart",
                List.of(
                        step("svc", "systemctl status app", "Confirm service failed vs config.", tags("app-service")),
                        step("curl", "Local HTTP check", "Verify port closed when process down.", tags("curl-app"))
                ),
                List.of("Restarting without checking why process exited"));
        register(20, "Disk / log pressure (advanced disk)",
                List.of(
                        step("disk", "df -h", "Disk pressure causes secondary failures.", tags("disk")),
                        step("logs", "Log growth", "Identify filling path.", tags("app-log"))
                ),
                List.of("truncate without restart plan"));
    }

    public Optional<ReasoningBlueprint> forCatalogScenario(int catalogScenarioId) {
        int engine = ScenarioCatalog.engineId(catalogScenarioId);
        return Optional.ofNullable(byEngine.get(engine));
    }

    public Optional<ReasoningBlueprint> forEngine(int engineId) {
        return Optional.ofNullable(byEngine.get(engineId));
    }

    private void register(int engineId, String pattern, List<ReasoningStep> steps, List<String> anti) {
        byEngine.put(engineId, new ReasoningBlueprint(
                engineId, pattern, steps, anti, CompetingHypothesisTemplates.forEngine(engineId)));
    }

    private static ReasoningStep step(String id, String label, String rationale, Set<String> tag) {
        return new ReasoningStep(id, label, rationale, tag);
    }

    private static Set<String> tags(String... t) {
        return Set.of(t);
    }
}
