package com.cloudops.lab.simulation.decision;

import com.cloudops.lab.service.GameStateService;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

@Component
public class EvidenceLayerModel {

    private static final Map<String, EvidenceLayer> TAG_LAYERS = tagLayers();
    private static final Map<Integer, EvidenceLayer> RECOMMENDED_FIRST = recommendedFirst();

    public void recordTag(GameStateService.SessionState session, String tag) {
        if (tag == null || tag.isBlank()) {
            return;
        }
        EvidenceLayer layer = layerForTag(tag);
        if (layer == null) {
            return;
        }
        if (session.layersExamined == null) {
            session.layersExamined = new LinkedHashSet<>();
        }
        session.layersExamined.add(layer.name());
        if (session.firstLayerExamined == null) {
            session.firstLayerExamined = layer.name();
        }
    }

    public EvidenceLayer recommendedFirstLayer(int engineId) {
        return RECOMMENDED_FIRST.getOrDefault(engineId, EvidenceLayer.APP);
    }

    public EvidenceLayer layerForTag(String tag) {
        return TAG_LAYERS.get(tag);
    }

    public boolean startedAtWrongLayer(GameStateService.SessionState session) {
        if (session.firstLayerExamined == null || session.engineId < 1 || session.engineId > 10) {
            return false;
        }
        EvidenceLayer first = EvidenceLayer.valueOf(session.firstLayerExamined);
        return first != recommendedFirstLayer(session.engineId);
    }

    public double noiseRatio(GameStateService.SessionState session) {
        if (session.engineId < 1 || session.engineId > 10) {
            return 0.25;
        }
        return startedAtWrongLayer(session) ? 0.65 : 0.25;
    }

    private static Map<String, EvidenceLayer> tagLayers() {
        Map<String, EvidenceLayer> m = new LinkedHashMap<>();
        put(m, EvidenceLayer.NETWORK, "sg", "nacl", "network", "curl-ext", "dns", "ec2", "egress", "ping-ok");
        put(m, EvidenceLayer.EDGE, "alb", "health", "cloudwatch", "cloudwatch-logs");
        put(m, EvidenceLayer.APP, "app-service", "process", "curl-app", "curl-local", "curl",
                "nginx", "nginx-conf", "nginx-log", "ports", "cpu", "disk", "docker", "ping");
        put(m, EvidenceLayer.DATA, "db", "db-port", "db-auth", "rds");
        put(m, EvidenceLayer.CONFIG, "config", "env", "iam", "s3");
        put(m, EvidenceLayer.DEPLOY, "app-log", "logs-insights");
        return m;
    }

    private static Map<Integer, EvidenceLayer> recommendedFirst() {
        Map<Integer, EvidenceLayer> m = new LinkedHashMap<>();
        m.put(1, EvidenceLayer.NETWORK);
        m.put(2, EvidenceLayer.EDGE);
        m.put(3, EvidenceLayer.APP);
        m.put(4, EvidenceLayer.APP);
        m.put(5, EvidenceLayer.CONFIG);
        m.put(6, EvidenceLayer.DATA);
        m.put(7, EvidenceLayer.DATA);
        m.put(8, EvidenceLayer.NETWORK);
        m.put(9, EvidenceLayer.APP);
        m.put(10, EvidenceLayer.EDGE);
        return m;
    }

    private static void put(Map<String, EvidenceLayer> map, EvidenceLayer layer, String... tags) {
        for (String tag : tags) {
            map.put(tag, layer);
        }
    }
}
