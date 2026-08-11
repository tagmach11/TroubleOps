# CloudOps Lab — Architecture (PHASE 1)

## Overview

CloudOps Lab is a **web-based cloud troubleshooting simulator**. Users play as a junior Cloud Engineer, investigate incidents via a faux operations center UI, and run Linux/AWS-like commands in a **virtual terminal**. No real shell or AWS API is invoked.

```
┌─────────────────────────────────────────────────────────────┐
│                     Browser (JSP + JS + CSS)                 │
│  Dashboard │ Scenario Select │ Game (Monitor + Terminal)     │
└──────────────────────────┬──────────────────────────────────┘
                           │ HTTP / JSON
┌──────────────────────────▼──────────────────────────────────┐
│              Spring Boot (Embedded Tomcat + JSP)               │
│  GameController │ ScenarioController │ TerminalController      │
│  ProgressController (Phase 7)                                  │
└──────────────────────────┬──────────────────────────────────┘
                           │
         ┌─────────────────┼─────────────────┐
         ▼                 ▼                 ▼
   ScenarioService   CommandService*    GameStateService*
   (catalog UI)      (Phase 2)          (Phase 2)
         │
         ▼
   MySQL (Phase 7)
```

\* Stubs in PHASE 1; **PHASE 2** virtual engine wired (`CommandParserService`, `VirtualCommandExecutor`, `ScenarioStateEngine`).

## Layer responsibilities

| Layer | Role |
|-------|------|
| **JSP** | Server-rendered layout, incident header, sidebar shell, initial scenario metadata |
| **Static JS** | Terminal I/O, tab switching, monitoring charts, browser simulation, timers, fetch to `/api/*` |
| **Static CSS** | Dark “Cloud Console” theme, terminal styling, responsive 1920-first layout |
| **Controllers** | Route pages and REST endpoints |
| **Services** | Scenario catalog, command parsing (Phase 2), scoring (Phase 6) |
| **Models** | `Scenario`, `ServerState`, `CommandResult` (expanded per phase) |

## Security principle

**Never** execute user input via `Runtime.exec()`, `ProcessBuilder`, or external CLIs. All commands go through `CommandParserService` → `CommandService.executeVirtualCommand()` against `ScenarioState` / `ServerState`.

## PHASE roadmap (this repo)

1. **PHASE 1** — Project skeleton, UI, terminal front-end, stub API ✅ (current)
2. **PHASE 2** — Command parser, virtual command engine, state engine
3. **PHASE 3–5** — Scenarios 1–15 logic
4. **PHASE 6** — Score, hints, evaluation, result screen
5. **PHASE 7** — MySQL persistence, dashboard stats
6. **PHASE 8–9** — Polish, tests, README depth

## Directory layout

```
cloudops-lab/
├── docs/ARCHITECTURE.md
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/cloudops/lab/
    │   ├── CloudOpsLabApplication.java
    │   ├── config/
    │   ├── controller/
    │   ├── dto/
    │   ├── model/
    │   └── service/
    ├── resources/
    │   ├── application.properties
    │   └── static/{css,js}/
    └── webapp/WEB-INF/views/
        ├── includes/
        ├── dashboard.jsp
        ├── scenarios.jsp
        └── game.jsp
```

## Key URLs (PHASE 1)

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/` | Redirect to dashboard |
| GET | `/dashboard` | Main dashboard |
| GET | `/scenarios` | Scenario card grid |
| GET | `/game/{id}` | Active incident UI |
| POST | `/api/terminal/execute` | Virtual command (stub → Phase 2) |
| GET | `/api/scenarios/{id}` | Scenario JSON for client |
