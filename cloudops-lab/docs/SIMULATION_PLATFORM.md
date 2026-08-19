# TroubleOps Simulation Platform

TroubleOps is an enterprise-oriented incident simulation platform. Every mission is anchored in a real operations pattern and exposes a defensible inference chain—not arbitrary puzzle logic.

## Design contract (every scenario)

1. Real-world pattern — A named incident class (e.g. ALB unhealthy targets, SG-only block, pool exhaustion) documented in `ScenarioReasoningLibrary`.
2. Observable symptoms — Browser, CloudWatch-style alarms, logs, and metrics that match how engineers first notice the issue.
3. Evidence-first changes — Investigation tags must be collected before remediation commands mutate state (`InvestigationGateService`).
4. Reasoning steps — Ordered diagnostic narrative: what to establish, which commands support it, and why that step is legitimate in production.
5. Anti-patterns — Dangerous or lazy fixes (`DangerousCommandService`, blind fix penalty).

## Platform layers

```text
Authoring     ScenarioReasoningLibrary, ScenarioTimelineLibrary, ScenarioCatalog
Simulation    VirtualCommandExecutor, ScenarioStateEngine, IncidentTimelineService
Assessment    ReasoningAssessmentService (completeness, grade, debrief)
Experience    Ops UI, terminal `reasoning` / `hypothesis`, /api/game/state
Enterprise    (roadmap) SSO, org, scenario CMS, multi-role incident room
```

## Reasoning model

Each engine profile (shared by one or more catalog missions) has a `ReasoningBlueprint`:

- `realWorldPattern` — Plain-language incident type.
- `steps[]` — Each step lists required investigation tags and a `rationale` tied to real ops practice.
- Progress is derived from `session.investigationTags`, not from guessing the fix string.

Players can run:

- `reasoning` — Current inference checklist (steps satisfied / missing).
- `hypothesis add <text>` — Optional journal (for debrief and future coaching).

## Time dimension

`IncidentTimelineService` advances simulated incident time on each command and injects timeline events (alerts, deploy markers, escalations). This supports “something changed at T-5m” thinking without requiring live AWS.

## Fidelity stance (“perfect simulator”)

Phase 0–8: observability·온콜 UX·verify gate (~92%).  
Phase 9–11 (roadmap): **의사결정 중심** — decision log, hypothesis workbench, choice-sensitive evidence → ~95%.  
See [FIDELITY_ROADMAP.md](./FIDELITY_ROADMAP.md) Phase 9–11.

Perfect here means:

- Causal structure matches production (layering, multi-root-cause, ordering of diagnosis).
- Outputs stay whitelist-simulated—no real shell or customer accounts.

Live cloud labs (optional future SKU) attach outside this core so security and cost stay bounded.

Roadmap to ~90% production fidelity (CloudWatch, logs, alarms, CLI): [FIDELITY_ROADMAP.md](./FIDELITY_ROADMAP.md).

## Code map

| Component | Package |
|-----------|---------|
| Reasoning blueprints | `com.cloudops.lab.simulation.reasoning` |
| Timeline | `com.cloudops.lab.simulation.timeline` |
| Training gates | `com.cloudops.lab.training` |

See also [SIMULATION_PLATFORM.md](./SIMULATION_PLATFORM.md), [TRAINING_MODE.md](./TRAINING_MODE.md), [ARCHITECTURE.md](./ARCHITECTURE.md).
