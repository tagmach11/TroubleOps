package com.cloudops.lab.training;

import com.cloudops.lab.scenario.ScenarioCatalog;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Investigation tags by simulation engine profile (shared across catalog entries with same engine).
 */
@Component
public class ScenarioTrainingRegistry {

    private final Map<Integer, Set<String>> tagsByEngine;

    public ScenarioTrainingRegistry() {
        tagsByEngine = Map.ofEntries(
                Map.entry(1, set("curl-ext", "sg", "nacl", "network")),
                Map.entry(2, set("app-service", "process", "curl-app")),
                Map.entry(3, set("disk", "app-log", "nginx")),
                Map.entry(4, set("cpu", "config")),
                Map.entry(5, set("config", "app-log", "env")),
                Map.entry(6, set("db-port", "sg")),
                Map.entry(7, set("db-auth", "config", "app-service")),
                Map.entry(8, set("dns", "ec2", "curl-ext")),
                Map.entry(9, set("nginx-conf", "nginx-log", "ports")),
                Map.entry(10, set("health", "alb", "nginx-conf")),
                Map.entry(11, set("iam", "s3", "app-log")),
                Map.entry(12, set("s3", "iam")),
                Map.entry(13, set("network", "egress")),
                Map.entry(14, set("docker", "ports", "app-service")),
                Map.entry(15, set("db", "app-log", "cpu")),
                Map.entry(16, set("nginx", "curl-app")),
                Map.entry(17, set("curl-ext", "sg")),
                Map.entry(18, set("curl-ext", "sg")),
                Map.entry(19, set("app-service", "curl-app")),
                Map.entry(20, set("disk", "app-log"))
        );
    }

    public Set<String> requiredFor(int catalogScenarioId) {
        int engine = ScenarioCatalog.engineId(catalogScenarioId);
        return tagsByEngine.getOrDefault(engine, Set.of());
    }

    public Set<String> missingTags(int catalogScenarioId, Set<String> collected) {
        Set<String> required = requiredFor(catalogScenarioId);
        if (required.isEmpty()) {
            return Set.of();
        }
        Set<String> missing = new LinkedHashSet<>(required);
        if (collected != null) {
            missing.removeAll(collected);
        }
        return missing.isEmpty() ? Set.of() : Collections.unmodifiableSet(missing);
    }

    private static Set<String> set(String... tags) {
        return Set.of(tags);
    }
}
