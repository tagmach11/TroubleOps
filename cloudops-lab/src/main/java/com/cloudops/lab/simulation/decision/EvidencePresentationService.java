package com.cloudops.lab.simulation.decision;

import com.cloudops.lab.model.CommandResult;
import com.cloudops.lab.model.ParsedCommand;
import com.cloudops.lab.service.GameStateService;
import com.cloudops.lab.simulation.observability.CloudWatchLogsService;
import com.cloudops.lab.simulation.observability.LogSeedLibrary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class EvidencePresentationService {

    private final EvidenceLayerModel layerModel;
    private final CloudWatchLogsService cloudWatchLogsService;

    public EvidencePresentationService(EvidenceLayerModel layerModel,
                                     CloudWatchLogsService cloudWatchLogsService) {
        this.layerModel = layerModel;
        this.cloudWatchLogsService = cloudWatchLogsService;
    }

    public void onTagsCollected(GameStateService.SessionState session, List<String> tagsAdded) {
        if (tagsAdded == null || tagsAdded.isEmpty() || session.engineId < 1 || session.engineId > 10) {
            return;
        }
        boolean hadFirst = session.firstLayerExamined != null;
        for (String tag : tagsAdded) {
            layerModel.recordTag(session, tag);
        }
        if (!hadFirst && session.firstLayerExamined != null && !session.layerEffectsApplied) {
            session.layerEffectsApplied = true;
            applyLayerEffects(session);
        }
        session.evidenceNoiseRatio = layerModel.noiseRatio(session);
    }

    public String enrichOutput(GameStateService.SessionState session,
                               ParsedCommand parsed,
                               CommandResult result) {
        if (session.engineId < 1 || session.engineId > 10) {
            return "";
        }
        if (result.getKind() != CommandResult.CommandKind.INVESTIGATION) {
            return "";
        }
        StringBuilder suffix = new StringBuilder();
        String quality = evidenceQuality(session, parsed, result);
        session.lastEvidenceQuality = quality;

        if ("misleading".equals(quality)) {
            suffix.append("\n\n[Evidence] ⚠ This check is a common dead-end for this incident profile.");
        } else if ("noise".equals(quality)) {
            suffix.append("\n\n[Evidence] Low signal — try another layer (logs / metrics / network).");
        } else if ("signal".equals(quality) && session.firstLayerExamined != null) {
            suffix.append("\n\n[Evidence] High-signal clue for current investigation layer.");
        }
        return suffix.toString();
    }

    public boolean isMisleadingInvestigation(GameStateService.SessionState session,
                                             ParsedCommand parsed,
                                             CommandResult result) {
        return "misleading".equals(evidenceQuality(session, parsed, result));
    }

    public Map<String, Object> buildSnapshot(GameStateService.SessionState session) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("available", session.engineId >= 1 && session.engineId <= 10);
        out.put("firstLayerExamined", session.firstLayerExamined);
        out.put("recommendedFirstLayer", layerModel.recommendedFirstLayer(session.engineId).name());
        out.put("layersExamined", session.layersExamined != null
                ? List.copyOf(session.layersExamined)
                : List.of());
        out.put("wrongLayerFirst", layerModel.startedAtWrongLayer(session));
        out.put("noiseRatio", session.evidenceNoiseRatio);
        out.put("layerEffectsApplied", session.layerEffectsApplied);
        if (session.serverState != null && session.serverState.isResolved()) {
            out.put("revealQualities", true);
        }
        return out;
    }

    private String evidenceQuality(GameStateService.SessionState session,
                                   ParsedCommand parsed,
                                   CommandResult result) {
        String root = parsed.getRoot();
        int engine = session.engineId;

        if ("top".equals(root) && engine != 4 && engine != 15) {
            return "misleading";
        }
        if ("reboot-instance".equals(root) || "aws".equals(root) && parsed.joinedFrom(1).contains("reboot")) {
            return "misleading";
        }

        String tag = result.getInvestigationTag();
        if (tag == null) {
            return "noise";
        }

        EvidenceLayer tagLayer = layerModel.layerForTag(tag);
        if (tagLayer == null) {
            return "noise";
        }

        if (session.firstLayerExamined == null) {
            return layerModel.recommendedFirstLayer(engine) == tagLayer ? "signal" : "noise";
        }

        EvidenceLayer first = EvidenceLayer.valueOf(session.firstLayerExamined);
        EvidenceLayer recommended = layerModel.recommendedFirstLayer(engine);

        if (first != recommended && tagLayer == first) {
            return "noise";
        }
        if (tagLayer == recommended || tagLayer.name().equals(session.firstLayerExamined)) {
            return "signal";
        }
        return "noise";
    }

    private void applyLayerEffects(GameStateService.SessionState session) {
        EvidenceLayer first = EvidenceLayer.valueOf(session.firstLayerExamined);
        EvidenceLayer recommended = layerModel.recommendedFirstLayer(session.engineId);
        boolean aligned = first == recommended;

        switch (session.engineId) {
            case 1 -> applyNetworkEngine(session, first, aligned);
            case 2 -> apply502Engine(session, first, aligned);
            case 3 -> applyDiskEngine(session, first, aligned);
            case 4 -> applyCpuEngine(session, first, aligned);
            case 5 -> applyConfigEngine(session, first, aligned);
            case 6, 7 -> applyDbEngine(session, first, aligned);
            case 8 -> applyDnsEngine(session, first, aligned);
            case 9 -> applyNginxEngine(session, first, aligned);
            case 10 -> applyAlbEngine(session, first, aligned);
            default -> {
            }
        }
    }

    private void apply502Engine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.NETWORK) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 curl localhost:8080 → HTTP 200 (app process healthy)");
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:31 CPU 12% — no resource pressure detected");
        } else if (first == EvidenceLayer.EDGE) {
            injectNginxError(session,
                    "[error] 2026/08/07 14:03:32 upstream prematurely closed connection while reading response");
        } else if (aligned) {
            injectNginxError(session,
                    "[error] 2026/08/07 14:03:32 connect() failed (111: Connection refused) while connecting to upstream");
        }
    }

    private void applyNetworkEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.APP) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 Local health checks passing — focus on external path");
        } else if (aligned) {
            injectApp(session,
                    "[WARN]  2026-08-07 14:03:31 Inbound traffic to instance appears blocked");
        }
    }

    private void applyDiskEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.APP && !aligned) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 App process running — check filesystem capacity next");
        } else if (aligned) {
            injectApp(session,
                    "[ERROR] 2026-08-07 14:03:31 Write failed: No space left on device");
        }
    }

    private void applyCpuEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.DATA) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 DB latency nominal — CPU saturation on app tier");
        }
    }

    private void applyConfigEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.APP && !aligned) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 Process uptime stable — verify config/env drift");
        }
    }

    private void applyDbEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.APP && !aligned) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 App JVM healthy — isolate DB path with port/auth tests");
        } else if (aligned) {
            injectApp(session,
                    "[ERROR] 2026-08-07 14:03:31 HikariPool — Connection is not available, request timed out");
        }
    }

    private void applyDnsEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.APP) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 localhost checks OK — verify DNS A record vs EC2 IP");
        }
    }

    private void applyNginxEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.NETWORK) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 External timeout — nginx upstream config may still be wrong");
        } else if (aligned) {
            injectNginxError(session,
                    "[error] 2026/08/07 14:03:32 upstream 127.0.0.1:8081 connect() failed");
        }
    }

    private void applyAlbEngine(GameStateService.SessionState session, EvidenceLayer first, boolean aligned) {
        if (first == EvidenceLayer.APP && !aligned) {
            injectApp(session,
                    "[INFO]  2026-08-07 14:03:30 CPU 18% — ALB target health path likely misaligned");
        } else if (aligned) {
            injectNginxError(session,
                    "[error] 2026/08/07 14:03:32 upstream health check returned 404");
        }
    }

    private void injectApp(GameStateService.SessionState session, String message) {
        cloudWatchLogsService.append(session, LogSeedLibrary.GROUP_APP, LogSeedLibrary.STREAM_APP, message);
    }

    private void injectNginxError(GameStateService.SessionState session, String message) {
        cloudWatchLogsService.append(session, LogSeedLibrary.GROUP_NGINX_ERROR,
                LogSeedLibrary.STREAM_NGINX_ERROR, message);
    }
}
