# TroubleOps

English · [한국어](README.md)

Browser-based cloud troubleshooting simulator for Linux and AWS-style incidents
No real shell, EC2, or AWS APIs are used. Train the investigate → diagnose → remediate loop safely via a virtual terminal, monitoring panels, and simulated browser symptoms.

| | |
|---|---|
| Main app | [`cloudops-lab/`](cloudops-lab/) — Spring Boot 3 + JSP |
| Scenarios | 50 (30 basic + 20 large-scale infrastructure) |
| Auth | None (public demo / practice) |
| Persistence | In-memory game sessions (cleared on restart) |

---

## Why TroubleOps

- Ops-like UX: Dashboard, mission select, and an Ops Center (monitoring, logs, simulated browser, terminal) in one view.
- Whitelist-only commands: A Java simulation engine updates state—no `Runtime.exec` or real AWS CLI.
- Training mode: Investigation gates before fixes, dangerous command rejection, score and hint penalties.
- Public-demo hardening: Rate limits, JSESSIONID binding, security headers, input validation.

---

## Quick start

### Requirements

- JDK 17, Maven 3.9+ (or use bootstrap below)

### Run locally

```bash
cd cloudops-lab
./scripts/bootstrap-tools.sh   # optional: Temurin 17 + Maven → .tools/
./scripts/env.sh mvn spring-boot:run
```

| URL | Description |
|-----|-------------|
| http://localhost:8080/dashboard | Dashboard |
| http://localhost:8080/scenarios | Mission select (50 scenarios) |
| http://localhost:8080/game/{id} | Play incident (`id` 1–50) |

### Tests

```bash
cd cloudops-lab
./scripts/env.sh mvn test
```

### Docker

```bash
cd cloudops-lab
docker build -t troubleops .
docker run --rm -p 8080:8080 -e PORT=8080 troubleops
```

---

## Scenario tracks

| Track | Count | Difficulty | Focus |
|-------|-------|------------|--------|
| Basic Troubleshooting | 30 | Levels 1–3 | Single host, SG, Nginx, RDS, DNS, IAM/S3, etc. |
| Large-Scale Infrastructure | 20 | Levels 4–5 | ALB/ASG, K8s, queue backlog, AZ/NAT, cascading failures |

Each mission combines read-only investigation commands and remediation commands. See [`cloudops-lab/docs/`](cloudops-lab/docs/):

- [SCENARIO_CATALOG.md](cloudops-lab/docs/SCENARIO_CATALOG.md)
- [SCENARIO_COMMANDS.md](cloudops-lab/docs/SCENARIO_COMMANDS.md)
- [TRAINING_MODE.md](cloudops-lab/docs/TRAINING_MODE.md)
- [ARCHITECTURE.md](cloudops-lab/docs/ARCHITECTURE.md)

---

## Architecture (summary)

```text
Browser (JSP + CSS + JS)
    │  Pages: Dashboard / Scenarios / Game
    │  API: POST /api/terminal/execute, GET /api/game/state
    ▼
Spring Boot (Embedded Tomcat + JSP)
    ├── GameSessionSecurityService  (JSESSIONID ↔ sessionId)
    ├── CommandService              (parse → VirtualCommandExecutor)
    ├── ScenarioStateEngine         (initial state, resolution)
    └── GameStateService            (in-memory sessions, TTL & caps)
```

Terminal input goes through parse → whitelist → state machine only. `&&` chains run sequentially on the server with length and segment limits.

---

## Deployment

### Render (Blueprint)

Use [`render.yaml`](render.yaml) at the repo root.

1. [Render](https://render.com) → New → Blueprint → connect this repo  
2. Build with `cloudops-lab/Dockerfile`, listen on `PORT`  
3. Health check: `/dashboard`

Example environment variables:

| Variable | Description | Default |
|----------|-------------|---------|
| `PORT` | PaaS-assigned port | `8080` |
| `CLOUDOPS_DEV_MODE` | Unlock all missions | `true` |
| `cloudops.security.*` | Rate limits, session caps | [application.properties](cloudops-lab/src/main/resources/application.properties) |

### Temporary public URL (local smoke test)

With the local server running:

```bash
cd cloudops-lab
./scripts/quick-public-url.sh 8080
```

Issues a `trycloudflare.com` URL via Cloudflare Quick Tunnel. Demo only; no SLA.

---

## Game API

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/terminal/execute` | Run virtual command (session + scenario checks) |
| `GET` | `/api/game/state` | Poll metrics, charts, logs |
| `GET` | `/api/scenarios`, `/api/scenarios/{id}` | Catalog JSON |

Note: Terminal and state APIs require a Start from the browser so `sessionId` matches JSESSIONID. Raw `curl` without that session returns 403 by design.

---

## Repository layout

```text
TroubleOps/
├── cloudops-lab/          # ★ TroubleOps simulator (main)
│   ├── Dockerfile
│   ├── docs/
│   └── src/main/          # Java, JSP, static assets
├── render.yaml            # Render Blueprint
├── docker-compose.yml     # SecureOffice AI stack (separate PoC)
├── backend/               # FastAPI — internal AI MVP (Phase 1)
├── frontend/              # React — Chat UI
├── documents/             # Future RAG corpus
└── scripts/
```

---

## SecureOffice AI (PoC in this monorepo)

An on-prem / local-LLM (Ollama) internal AI assistant MVP lives in the same repo. It runs independently from TroubleOps.

```bash
cp .env.example .env   # change JWT_SECRET_KEY, POSTGRES_PASSWORD
docker compose up --build
```

| Service | URL |
|---------|-----|
| Web UI | http://localhost:5173 |
| API | http://localhost:8000/docs |

Demo accounts and phase roadmap live in Compose comments and `backend/`. External OpenAI/Claude/Gemini APIs are out of scope by default.

---

## Security principles

1. No real shell or cloud APIs — simulation only  
2. Anonymous public demo — no login; rate limits, session binding, input caps  
3. Minimal error leakage — `server.error.include-message=never`  
4. No secrets in Git — `.env` ignored; `.env.example` only  
5. SecureOffice stack — JWT/RBAC, audit logs, local LLM (no external API by default)

---

## Roadmap (TroubleOps)

- [x] 50 scenarios, hints, investigation gates  
- [x] Virtual command engine, scoring, monitoring  
- [x] Docker / Render deployment  
- [ ] Persistent progress (DB), optional login  
- [ ] Result screen, replay, leaderboard  

---

## License

If no license file is present, All Rights Reserved — tagmach11. Contact the owner for commercial or redistribution use.

---

## Contributing

Issues and PRs: [tagmach11/TroubleOps](https://github.com/tagmach11/TroubleOps) on GitHub.  
Simulator details: [`cloudops-lab/README.md`](cloudops-lab/README.md)
