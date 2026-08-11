# CloudOps Lab

**Cloud Troubleshooting Simulator** — JSP + Spring Boot + JavaScript로 Linux/AWS 장애 대응을 **가상 터미널**에서 연습하는 웹 시뮬레이터입니다.

> 실제 Shell, AWS CLI, EC2에는 **절대 연결하지 않습니다.** 모든 명령은 Java `CommandService`가 시나리오 상태에 맞게 시뮬레이션합니다.

## 요구 사항

- **JDK 17**
- **Maven 3.9+**

MySQL은 **PHASE 7**부터 사용합니다. PHASE 1은 인메모리 상태만 사용합니다.

## 실행 방법

### 로컬 도구 (JDK/Maven 미설치 시)

```bash
cd cloudops-lab
./scripts/bootstrap-tools.sh    # Temurin 17 + Maven → .tools/ (~190MB)
./scripts/env.sh mvn spring-boot:run
```

시스템에 JDK 17·Maven이 있으면 `./scripts/env.sh` 없이 `mvn spring-boot:run`만 해도 됩니다.

```bash
cd cloudops-lab
mvn spring-boot:run
```

브라우저에서:

| URL | 설명 |
|-----|------|
| http://localhost:8080/dashboard | 메인 대시보드 |
| http://localhost:8080/scenarios | 15개 시나리오 선택 |
| http://localhost:8080/game/1 | Incident #001 게임 화면 |

## PHASE 1 포함 기능

- Spring Boot 3.2 + Embedded Tomcat + JSP (JSTL)
- 다크 테마 Dashboard / Scenario 카드 UI / Ops Center 게임 레이아웃
- Sidebar (Incident, Architecture, Monitoring, Logs, Browser, AWS, Hint, Command Help)
- 하단 Linux 스타일 Terminal (히스토리 ↑↓, `clear`, Tab 자동완성 일부)
- Browser 시뮬레이션 (timeout, 502, 500, 503, 403, DNS NXDOMAIN, slow)
- Chart.js 기반 Monitoring 패널
- `POST /api/terminal/execute` — PHASE 2 전 **stub** (`help`, `whoami`, `hostname`, `echo`)

## 설정

`src/main/resources/application.properties`:

```properties
cloudops.dev-mode=true   # 모든 시나리오 잠금 해제 (개발용)
server.port=8080
```

## 프로젝트 구조

```
cloudops-lab/
├── docs/ARCHITECTURE.md
├── pom.xml
└── src/main/
    ├── java/com/cloudops/lab/
    │   ├── controller/     # Game, Scenario, Terminal
    │   ├── service/        # ScenarioService, CommandService (stub), GameStateService
    │   └── model/          # Scenario, ServerState
    ├── resources/static/   # css, js
    └── webapp/WEB-INF/views/  # JSP
```

## PHASE 2 (현재)

- `CommandParserService` — 토큰화, `netstat`→`ss` 등 alias
- `VirtualCommandExecutor` — Linux / AWS / 게임 명령 whitelist (실 Shell 미사용)
- `ScenarioStateEngine` — 시나리오별 초기 `ServerState`, Browser 증상 동기화, 해결 판정
- `ScoreService` — 오타·반복·위험 명령 감점, 해결 보너스
- 시나리오 **#1** end-to-end playable (`sg allow 80` → Browser 200)

## PHASE 3 (현재)

- 시나리오 **01~05** 플레이 가능 (조사 명령, 해결, 로그)
- 시나리오 **06~15** 해결 명령 엔진 구현 (최소 명령표: [docs/SCENARIO_COMMANDS.md](docs/SCENARIO_COMMANDS.md))
- **실무형 트레이닝** (전 시나리오): 조사 강제, 위험 명령, 복합 장애 — [docs/TRAINING_MODE.md](docs/TRAINING_MODE.md)
- `GET /api/game/state` — 메트릭·차트 시리즈·로그 (세션 연동)
- Monitoring: 차트 영역 고정, 장애/복구에 따라 수치 변경
- 터미널 UX 개선 (Ctrl+L/C, Tab 순환, 히스토리 저장, busy 표시)
- 게임 내 **COMMAND HELP** · 터미널 `help scenario` — 현재 시나리오 최소 명령

## 다음 단계 (PHASE 4~5)

시나리오 06~15 UX·힌트·Result 화면 polish

자세한 아키텍처는 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)를 참고하세요.

## 빌드

```bash
mvn -q clean package
java -jar target/cloudops-lab-0.1.0-SNAPSHOT.jar
```

JSP는 실행 시 `src/main/webapp` 경로를 참조하도록 Tomcat 커스터마이저가 설정되어 있습니다. JAR 단독 배포 시 PHASE 8에서 WAR/리소스 패키징을 정리할 예정입니다.

## 테스트 (PHASE 9)

```bash
mvn test
```

PHASE 1에는 기본 컨텍스트 로드 테스트만 추가됩니다.
