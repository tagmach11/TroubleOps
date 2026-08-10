# TroubleOps

[English](README.en.md) · 한국어
브라우저에서 Linux·AWS 장애 대응을 연습하는 클라우드 트러블슈팅 시뮬레이터
실제 셸, EC2, AWS API에는 연결하지 않습니다. 가상 터미널·모니터링·브라우저 증상을 통해 조사 → 원인 추론 → 복구 명령 흐름을 안전하게 반복 훈련할 수 있습니다.

| 항목 | 내용 |
|------|------|
| 주요 앱 | [`cloudops-lab/`](cloudops-lab/) — Spring Boot 3 + JSP |
| 시나리오 | 50개 (기본 30 + 대규모 인프라 20) |
| 인증 | 없음 (공개 데모·연습용) |
| 상태 저장 | 인메모리 게임 세션 (재시작 시 초기화) |

---

## 왜 TroubleOps인가

- 실무와 유사한 UX: 대시보드, 시나리오 선택, Ops Center(모니터링·로그·가상 브라우저·터미널)를 한 화면에서 사용합니다.
- 화이트리스트 명령만 실행: `Runtime.exec` / 실 AWS CLI 없이 Java 시뮬레이션 엔진이 상태를 갱신합니다.
- 트레이닝 모드: 무분별한 `fix`를 막는 조사 게이트, 위험 명령 거부, 점수·힌트 페널티.
- 공개 배포 대비: 세션·IP rate limit, JSESSIONID 바인딩, 보안 HTTP 헤더, 입력 검증.

---

## 빠른 시작

### 요구 사항

- JDK 17, Maven 3.9+ (미설치 시 아래 bootstrap 사용)

### 로컬 실행

```bash
cd cloudops-lab
./scripts/bootstrap-tools.sh   # 선택: Temurin 17 + Maven → .tools/
./scripts/env.sh mvn spring-boot:run
```

| URL | 설명 |
|-----|------|
| http://localhost:8080/dashboard | 대시보드 |
| http://localhost:8080/scenarios | 미션 선택 (50 시나리오) |
| http://localhost:8080/game/{id} | Incident 플레이 (`id` 1–50) |

### 테스트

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

## 시나리오 구성

| 트랙 | 개수 | 난이도 | 초점 |
|------|------|--------|------|
| Basic Troubleshooting | 30 | Level 1–3 (초·중·고급) | 단일 서버, SG, Nginx, RDS, DNS, IAM/S3 등 |
| Large-Scale Infrastructure | 20 | Level 4–5 | ALB/ASG, K8s, 큐 적체, AZ·NAT, 연쇄 장애 |

각 미션은 조사용 read-only 명령과 복구용 변경 명령으로 구성됩니다. 상세 카탈로그·명령표는 [`cloudops-lab/docs/`](cloudops-lab/docs/)를 참고하세요.

- [SCENARIO_CATALOG.md](cloudops-lab/docs/SCENARIO_CATALOG.md)
- [SCENARIO_COMMANDS.md](cloudops-lab/docs/SCENARIO_COMMANDS.md)
- [TRAINING_MODE.md](cloudops-lab/docs/TRAINING_MODE.md)
- [ARCHITECTURE.md](cloudops-lab/docs/ARCHITECTURE.md)

---

## 아키텍처 (요약)

```text
Browser (JSP + CSS + JS)
    │  페이지: Dashboard / Scenarios / Game
    │  API: POST /api/terminal/execute, GET /api/game/state
    ▼
Spring Boot (Embedded Tomcat + JSP)
    ├── GameSessionSecurityService  (JSESSIONID ↔ sessionId)
    ├── CommandService              (파싱 → VirtualCommandExecutor)
    ├── ScenarioStateEngine         (초기 상태·해결 판정)
    └── GameStateService            (인메모리 세션, TTL·cap)
```

터미널 입력은 파싱 → 화이트리스트 검사 → 상태 머신만 거칩니다. `&&` 체인은 서버에서 순차 실행하며, 길이·체인 길이 상한이 있습니다.

---

## 웹 배포

### Render (Blueprint)

저장소 루트의 [`render.yaml`](render.yaml)을 사용합니다.

1. [Render](https://render.com) → New → Blueprint → 이 저장소 연결  
2. `cloudops-lab/Dockerfile`로 빌드 후 `PORT`에 맞춰 기동  
3. Health check: `/dashboard`

환경 변수 예:

| 변수 | 설명 | 기본 |
|------|------|------|
| `PORT` | PaaS 할당 포트 | `8080` |
| `CLOUDOPS_DEV_MODE` | 전 미션 잠금 해제 | `true` |
| `cloudops.security.*` | rate limit, 세션 cap 등 | [application.properties](cloudops-lab/src/main/resources/application.properties) |

### 임시 공개 URL (로컬 스모크 테스트)

로컬 서버가 떠 있는 상태에서:

```bash
cd cloudops-lab
./scripts/quick-public-url.sh 8080
```

Cloudflare Quick Tunnel로 `trycloudflare.com` URL이 발급됩니다. 데모용이며 SLA는 없습니다.

---

## API (게임)

| Method | Path | 설명 |
|--------|------|------|
| `POST` | `/api/terminal/execute` | 가상 명령 실행 (세션·시나리오 검증) |
| `GET` | `/api/game/state` | 메트릭·차트·로그 폴링 |
| `GET` | `/api/scenarios`, `/api/scenarios/{id}` | 카탈로그 JSON |

주의: 터미널·상태 API는 브라우저에서 미션을 Start한 뒤 발급된 `sessionId`와 JSESSIONID가 일치해야 합니다. curl만으로 호출하면 `403`이 정상입니다.

---

## 저장소 구조

```text
TroubleOps/
├── cloudops-lab/          # ★ TroubleOps 시뮬레이터 (메인)
│   ├── Dockerfile
│   ├── docs/
│   └── src/main/          # Java, JSP, static
├── render.yaml            # Render Blueprint
├── docker-compose.yml     # SecureOffice AI 스택 (별도 PoC)
├── backend/               # FastAPI — 사내 AI MVP (Phase 1)
├── frontend/              # React — Chat UI
├── documents/             # RAG용 문서 (향후)
└── scripts/
```

---

## SecureOffice AI (모노레포 내 PoC)

회사 내부망·로컬 LLM(Ollama) 기반 사내 AI 업무 지원 MVP가 같은 저장소에 포함되어 있습니다. TroubleOps와 독립 실행입니다.

```bash
cp .env.example .env   # JWT_SECRET_KEY, POSTGRES_PASSWORD 변경
docker compose up --build
```

| 서비스 | URL |
|--------|-----|
| Web UI | http://localhost:5173 |
| API | http://localhost:8000/docs |

데모 계정·Phase 로드맵은 기존 Compose 주석 및 `backend/` 코드를 참고하세요. 외부 OpenAI/Claude/Gemini API는 기본 설계에서 제외합니다.

---

## 보안 원칙

1. 실 셸·실 클라우드 API 미사용 — 시뮬레이션만 수행  
2. 익명 공개 데모 — 로그인 없음; rate limit·세션 바인딩·입력 상한으로 남용 완화  
3. 에러 정보 최소화 — `server.error.include-message=never`  
4. 시크릿 미커밋 — `.env`는 Git 제외, `.env.example`만 유지  
5. SecureOffice 스택 — JWT/RBAC, 감사 로그, 로컬 LLM (외부 API 기본 비사용)

---

## 로드맵 (TroubleOps)

- [x] 50 시나리오 카탈로그·힌트·조사 게이트  
- [x] 가상 명령 엔진·점수·모니터링 연동  
- [x] Docker / Render 배포 설정  
- [ ] 영구 진행률 (DB)·로그인 (선택)  
- [ ] Result·리플레이·리더보드  

---

## 라이선스

저장소 라이선스 파일이 없으면 All Rights Reserved — tagmach11 로 간주합니다. 상업·재배포 사용 시 저장소 소유자에게 문의하세요.

---

## 기여·문의

Issue / PR은 GitHub [`tagmach11/TroubleOps`](https://github.com/tagmach11/TroubleOps)를 이용해 주세요.  
시뮬레이터 상세 README: [`cloudops-lab/README.md`](cloudops-lab/README.md)
