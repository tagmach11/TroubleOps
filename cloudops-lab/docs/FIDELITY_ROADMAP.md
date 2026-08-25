# TroubleOps 실무 유사도 로드맵 (→ 90%)

현재 **전체 실무 유사도 ~95%** (Phase 11 완료, 2026-08 기준).  
이 문서는 **가상 시뮬레이터** 전제를 유지하면서, 온콜 엔지니어가 **실제 CloudWatch·로그·알람 워크플로**를 그대로 연습할 수 있도록 단계별로 올리는 계획입니다.  
Phase 9–11은 **“정답 맞히기”가 아니라 “증거로 원인 범위를 줄이는 의사결정”** 을 시뮬레이터 핵심으로 끌어올립니다.

## 90%의 정의 (측정 가능한 기준)

| 영역 | 90% 달성 시 플레이어가 할 수 있는 것 |
|------|--------------------------------------|
| **Metrics** | namespace·dimension·period·statistic 선택, 1h/3h/1d 범위, ALB/EC2/RDS 메트릭 교차 확인 |
| **Alarms** | 알람 목록·상태(OK/ALARM/INSUFFICIENT_DATA)·히스토리·임계값 이해, 복합 알람 1개 이상 |
| **Logs** | Log group/stream 탐색, Live tail, 시간·필터, `@message` / `@timestamp` 검색 |
| **Insights** | Logs Insights 쿼리(`fields`, `filter`, `stats`)로 5xx·에러 상관 |
| **CLI** | `aws cloudwatch get-metric-data`, `aws logs filter-log-events`, `aws cloudwatch describe-alarms` 가상 출력이 콘솔과 일치 |
| **시나리오** | 50개 전부 engine별 관측 데이터 존재, 로그만으로 정답 노출 없음, 조사 태그와 연동 |
| **온콜 흐름** | 알람 → 대시보드 → 로그/메트릭 → 터미널 조사 → 수정 (스포일러 최소화) |

**90%가 아닌 것 (의도적 제외):** 실 AWS API 호출, 멀티 계정·Cross-account, X-Ray 분산 추적 전체, Container Insights 실데이터.

## 95%의 정의 — 의사결정 중심 (Phase 11 종료 시)

| 영역 | 95% 달성 시 플레이어가 할 수 있는 것 |
|------|--------------------------------------|
| **Decision log** | 무엇을 언제 확인했는지, 소요 시간, 수집 tag, fix/verify 순서를 incident 후 debrief에서 재현 |
| **Hypothesis workbench** | “DB / nginx / deploy / network” 등 후보를 등록하고 증거로 confirmed / ruled-out / open 상태 관리 |
| **Choice-sensitive evidence** | 먼저 본 레이어(로그 vs 메트릭 vs config)에 따라 다음 단서의 signal/noise 비율이 달라짐 |
| **Path comparison** | 해결 후 **내 troubleshooting path vs 권장 engineering path** side-by-side 비교 |
| **Assumption audit** | 불필요한 reboot·blind fix·hint 남용 등 anti-pattern이 decision log에 표시 |

**95%가 아닌 것:** LLM 기반 자유 대화 트러블슈팅, 실시간 멀티플레이어 war room (Phase 11 이후 enterprise roadmap).

---

## 단계 요약

| Phase | 목표 | CloudWatch | 전체 실무 | 핵심 산출물 |
|-------|------|------------|-----------|-------------|
| **0** | Baseline | 30% | 50% | 현재 `MonitoringService` + UI |
| **1** | Metrics 엔진 | 45% | 55% | 시뮬 시계·시계열·namespace |
| **2** | Alarms | 60% | 62% | 알람 CRUD·상태·히스토리 |
| **3** | Logs | 72% | 68% | Log groups/streams/tail |
| **4** | Insights + Metric filters | 82% | 74% | Insights 쿼리·메트릭 필터 |
| **5** | Dashboards + 서비스별 메트릭 | 88% | 78% | ALB/RDS/ELB 위젯·대시보드 |
| **6** | CLI/API 패리티 | 90% | 82% | `aws cloudwatch` / `aws logs` |
| **7** | 50 시나리오 + 온콜 UX | 90% | **90%** | 엔진 16–20 로그·스포일러 제거 |
| **8** | Change correlation + Verify gate | 90% | **92%** | Recent changes, fix 간 verify |
| **9** | Decision log | 90% | **93%** | 명령·시간·tag·fix 이력 UI + debrief |
| **10** | Hypothesis workbench | 90% | **94%** | 가설 등록·기각·confirmed + blueprint 연동 |
| **11** | Choice-sensitive evidence | 90% | **95%** | 조사 순서·레이어에 따른 signal/noise |

---

## Phase 0 — Baseline (현재)

**상태:** 완료

**있는 것**
- `MonitoringService`: 6개 스칼라 + 12포인트 추세
- `ScenarioPresentationService.cloudWatchSummary`: 알람 한 줄
- `game.jsp` CloudWatch 탭, Chart.js
- `ScenarioLogService`: 정적 로그 (engine 1–15, default generic)

**한계**
- 시뮬레이션 시간(`simulationMinute`)과 메트릭 미연동
- Logs 탭 ≠ CloudWatch Logs
- engine 16–20 관측 빈약

---

## Phase 1 — Metrics 엔진 (CloudWatch ~45%)

### 목표
실제 CloudWatch Metrics 콘솔의 **데이터 모델**을 맞춘다. 그래프는 “장식”이 아니라 **상태 변화의 결과**가 되게 한다.

### 백엔드

1. **`com.cloudops.lab.simulation.observability.MetricCatalog`**
   - AWS 메트릭 정의: `namespace`, `metricName`, `dimensions`, `unit`, `defaultPeriod`
   - 예: `AWS/EC2` → `CPUUtilization`, `AWS/ApplicationELB` → `HTTPCode_Target_5XX_Count`, `TargetResponseTime`

2. **`MetricTimeSeriesService`** (신규, `MonitoringService` 리팩터)
   - `GameStateService.SessionState.simulationMinute` 기준 **분 단위 버킷** (최소 60–180 포인트)
   - `ServerState` / engineId 변경 시 버킷 append (조사·수정 전후 slope 반영)
   - `GetMetricData` 형태 DTO: `MetricDataResults[]`, `Timestamps[]`, `Values[]`

3. **`MonitoringService` 확장**
   - `buildSnapshot()` → `metrics` + `metricQueries` + `timeRange` + `period`
   - engine 1–20 전부 `computeMetrics` switch 완성 (generic default 제거)

### 프론트엔드

1. CloudWatch 탭
   - 시간 범위: 15m / 1h / 3h
   - Period: 1m / 5m
   - Statistic: Average / Sum / Maximum
   - 차트 x축: **실제 시뮬 시각** (T-15m … now)

2. 메트릭 선택 드롭다운 (namespace → metric → dimension)

### API

```
GET /api/game/metrics?sessionId=&scenarioId=&namespace=&metric=&period=&range=
```

### 완료 기준 (Acceptance)

- [x] 장애 발생 시점(T-5m deploy 등)에 CPU/5xx 그래프에 **visible spike**
- [x] 복구 후 최근 5분 버킷이 baseline으로 수렴
- [x] engine 16–20도 engine별 distinct 메트릭 프로필

**구현 (2026-08-11):** `MetricCatalog`, `MetricTimeSeriesService`, `/api/game/metrics`, CloudWatch UI toolbar.

### 예상 공수
Backend 3–4d, Frontend 2–3d

---

## Phase 2 — CloudWatch Alarms (~60%)

### 목표
한 줄 배너 → **알람 리소스**로 승격. 실무처럼 “어떤 알람이 울렸는지”부터 본다.

### 백엔드

1. **`AlarmDefinition` / `AlarmState`** (신규)
   - `alarmName`, `metricNamespace`, `metricName`, `dimensions`, `threshold`, `comparisonOperator`, `evaluationPeriods`, `datapointsToAlarm`
   - 상태: `OK` | `ALARM` | `INSUFFICIENT_DATA`
   - `stateUpdatedAt`, `stateReason` (AWS 스타일 문장)

2. **`CloudWatchAlarmService`**
   - engineId별 **사전 정의 알람 세트** (현재 `cloudWatchSummary` 텍스트를 구조화)
   - `MetricTimeSeriesService` 평가 → 상태 전환 + **히스토리 ring buffer** (최근 20 전환)
   - 복구 시 OK 전환 + `stateReason` 업데이트

3. **`ScenarioPresentationService`**
   - `cloudWatchAlarm` → `alarms[]` 배열로 교체 (배너는 primary alarm만 요약)

### 프론트엔드

1. **Alarms 서브패널** (CloudWatch 탭 내)
   - 테이블: Name | State | Metric | Threshold | Last change
   - 행 클릭 → 해당 메트릭 그래프로 jump

2. **알람 배너**
   - `ALARM — 2 alarms firing` (복수 알람)

### API

```
GET /api/game/alarms?sessionId=&scenarioId=
```

### 완료 기준

- [x] 시나리오 #2: `HTTPCode_ELB_502_Count` 알람 ALARM, 임계값·metric graph 연동
- [x] #10: `UnHealthyHostCount` + `HealthyHostCount` 동시 표시
- [x] 수정 전 INSUFFICIENT_DATA 시나리오 1개 (engine 4 · latency p99)

**구현 (2026-08-11):** `AlarmCatalog`, `CloudWatchAlarmService`, `/api/game/alarms`, Alarms 테이블 UI.

### 예상 공수
Backend 3d, Frontend 2d

---

## Phase 3 — CloudWatch Logs (~72%)

### 목표
Logs 탭을 **CloudWatch Logs 콘솔** UX에 통합. log group / stream / tail.

### 백엔드

1. **`LogEventStore`** (세션 scoped)
   - 구조: `logGroup` → `logStream` → `[{timestamp, ingestionTime, message}]`
   - 기본 groups:
     - `/aws/ec2/cloudops-app`
     - `/aws/nginx/access`
     - `/aws/nginx/error`
     - `/aws/rds/error` (해당 engine)

2. **`ScenarioLogService` 리팩터**
   - 초기 이벤트 seed + **명령/타임라인 tick마다 append**
   - engine 16–20 전용 이벤트 템플릿 (generic 2줄 제거)
   - resolved 후 recovery 이벤트 stream

3. **`LogTailService`**
   - `filterLogEvents` semantics: `startTime`, `endTime`, `filterPattern` (간단 glob/term)

### 프론트엔드

1. Logs 패널 재구성
   - 좌: log groups 트리
   - 우: stream 선택 + 이벤트 테이블 (timestamp | message)
   - **Live tail** 토글 (2s poll, 새 이벤트 highlight)

2. CloudWatch 탭에서 “View in Logs” 링크 (알람/메트릭 → 관련 log group)

### API

```
GET /api/game/logs/groups?sessionId=
GET /api/game/logs/events?sessionId=&logGroup=&logStream=&start=&filter=
```

### 완료 기준

- [x] `tail /var/log/application.log` 터미널 출력 ⊂ Log group 이벤트 (내용 일치)
- [x] 조사 명령 실행 시 **새 log line** append (예: restart → `[INFO] Started app.service`)
- [x] engine 1–20 전부 최소 1개 group에 10+ 이벤트 *(현재 카탈로그 20 engine)*

**구현 요약 (2026-08-11):** `CloudWatchLogsService`, `LogSeedLibrary`, `GET /api/game/logs/*`, Logs 탭 (group/stream/filter/Live tail 2s), `tail` 터미널 ↔ log group 동기화.

### 예상 공수
Backend 4d, Frontend 3d

---

## Phase 4 — Logs Insights + Metric Filters (~82%)

### 목표
실무에서 쓰는 **Logs Insights 쿼리**와 **metric filter → custom metric** 패턴.

### 백엔드

1. **`LogsInsightsQueryEngine`** (제한적 SQL subset)
   - 지원: `fields`, `filter`, `sort`, `limit`, `stats count() by …`
   - 세션 log store만 스캔 (외부 연동 없음)

2. **`MetricFilterService`**
   - 예: `{ $.status = 5* }` → `Application5xxCount` custom metric
   - nginx access log 파싱 → 5xx rate 메트릭 (Phase 1 시계열에 feed)

3. **터미널**
   - `aws logs start-query` / `aws logs get-query-results` 가상 구현

### 프론트엔드

1. **Insights 탭**
   - 쿼리 에디터 + 10분 preset (`errors last 15m`, `5xx by uri`)
   - 결과 테이블 / 간단 bar chart

### 완료 기준

- [x] `#3 disk full`: Insights `filter @message like /No space/` → checkout 500 상관
- [x] `#15 pool`: `stats count() by @message` 로 connection timeout 집계
- [x] Metric filter로 custom metric이 Alarms(Phase 2)에서 eval 가능

**구현 요약 (2026-08-11):** `LogsInsightsQueryEngine`, `MetricFilterService`, Insights 서브탭, `aws logs start-query`/`get-query-results`, `Application5xxCount` custom metric + alarm.

### 예상 공수
Backend 5d, Frontend 3d

---

## Phase 5 — Dashboards + 서비스 메트릭 (~88%)

### 목표
CloudWatch **Dashboards** + ALB/RDS/EC2 **서비스별 뷰** — 실무 “대시보드 먼저 연다” 흐름.

### 백엔드

1. **`DashboardDefinitionRegistry`**
   - engineId별 default dashboard JSON (widgets: metric, alarm status, log insight shortcut)
   - 위젯 타입: `metric`, `alarm`, `logs`, `text` (runbook stub)

2. **메트릭 namespace 확장**
   - `AWS/ApplicationELB`: RequestCount, TargetResponseTime, UnHealthyHostCount
   - `AWS/RDS`: DatabaseConnections, CPUUtilization, FreeStorageSpace
   - `AWS/NATGateway`: BytesOutToDestination, ErrorPortAllocation (engine 13)

3. **`ScenarioPresentationService`**
   - AWS 타일 ↔ dashboard widget 상태 동기화

### 프론트엔드

1. **Dashboards 서브패널**
   - 2×3 위젯 그리드, CloudWatch 콘솔 레이아웃 유사
   - incident 시작 시 “Operations” dashboard 자동 로드

2. **Cross-graph**
   - ALB 5xx + Target RT + EC2 CPU 한 화면 (engine 10, 15)

### 완료 기준

- [x] 온콜 playbook: “Dashboard → firing alarm → drill-down metric → Logs” **클릭만으로** 가능
- [x] engine 1–20 dashboard preset 전부 존재

**구현 요약 (2026-08-11):** `DashboardDefinitionRegistry`, `CloudWatchDashboardService`, Metrics/Dashboards 서브탭, ALB/RDS/NAT 메트릭 확장, engine 10/15 cross-graph.

### 예상 공수
Backend 3d, Frontend 4d

---

## Phase 6 — CLI/API 패리티 (~90% CloudWatch)

### 목표
터미널 `aws` 출력이 **콘솔·API와 동일한 필드**를 갖게 한다.

### 백엔드 — `VirtualCommandExecutor.aws()` 확장

| 명령 | 동작 |
|------|------|
| `aws cloudwatch describe-alarms` | Phase 2 알람 JSON |
| `aws cloudwatch get-metric-data` | Phase 1 시계열 |
| `aws cloudwatch list-metrics` | MetricCatalog |
| `aws logs describe-log-groups` | Phase 3 groups |
| `aws logs filter-log-events` | Phase 3 events |
| `aws logs start-query` / `get-query-results` | Phase 4 |

- 출력 형식: **AWS CLI v2 JSON** subset (들여쓰기·키 이름 실제와 동일)
- `CommandService` help 텍스트 업데이트

### 완료 기준

- [x] 콘솔에서 본 알람 이름 = `describe-alarms` JSON `AlarmName`
- [x] 그래프 peak timestamp = `get-metric-data` Timestamps
- [x] integration test: 시나리오 #10 전체 flow CLI-only로 diagnose 가능

**구현 요약 (2026-08-11):** `AwsObservabilityCliService`, `AwsCliJsonWriter`, `aws cloudwatch|logs` CLI v2 JSON, help 갱신.

### 예상 공수
Backend 4d, Tests 2d

---

## Phase 7 — 50 시나리오 + 온콜 UX (전체 ~90%)

### 목표
관측 스택을 **모든 catalog mission**에 연결하고, **교육용 스포일러**를 debrief 이후로 미룬다.

### 백엔드

1. **Engine 16–20 observability pack**
   - `MetricCatalog`, `AlarmDefinition`, `LogEventStore` seed per engine
   - [x] `ScenarioLogService` default 분기 **삭제**

2. **Catalog #31–50 (INFRA_SCALE)**
   - [x] engine 재사용 시 **별도 log/alarm narrative overlay** (`CatalogObservabilityOverlay`)
   - [x] `ScenarioTimelineLibrary` + CloudWatch event correlation (deploy marker ↔ 5xx spike)

3. **스포일러 제어**
   - [x] `game.jsp` Internal Note → debrief 전 hidden
   - [x] `ReasoningBlueprint.realWorldPattern` → Hint L2 이후 노출 (`hintsUsed >= 2`)
   - [x] Engine 1 WARN 직설 → 증상형 rewrite

4. **InvestigationGate ↔ Logs**
   - [x] tag `app-log` = Log group ERROR ≥1 OR `filter-log-events` 실행

### 프론트엔드

1. **Incident alert → CloudWatch jump**
   - [x] PagerDuty 스타일 배너: “N alarms · View in CloudWatch”

2. **Debrief 화면**
   - [x] 사용한 Insights 쿼리, alarm timeline, reasoning grade

### 완료 기준 (90% Gate)

- [x] 50/50 catalog: alarm + log group + dashboard preset (engine seed + catalog 31–50 overlay)
- [x] blind test: CLI proxy `Phase7BlindTestCliTest` (#7, #10, #16) + [BLIND_TEST_PHASE7.md](./BLIND_TEST_PHASE7.md) (human ≥2/3)
- [x] CloudWatch 유사도 체크리스트 **18/20** — `CloudWatchFidelityChecklistTest` + `ObservabilityCoverageTest`

**구현 요약 (2026-08-18):** checklist audit test, blind test CLI flows, alarm Dimensions UI, terminal→logs refresh.

### 예상 공수
Backend 5d, Content 5d, Frontend 2d

---

## Phase 8 — Change correlation + Verification gate (전체 ~92%)

### 목표
실무 **“한 번에 하나 바꾸고 검증”** 워크플로와 **최근 변경(Recent changes)** 상관을 시뮬레이터에 반영한다.

### 백엔드

1. **Recent changes**
   - [x] `CatalogChangeLibrary` — catalog 1–30 deploy/change 마커
   - [x] `RecentChangesService` — timeline feed + catalog overlay 스냅샷
   - [x] `GET /api/game/state` → `recentChanges`

2. **Verification gate**
   - [x] `VerificationGateService` — fix 후 `awaitingVerification`; verify 전 다음 fix 차단
   - [x] verify: `curl-test`, `curl localhost`, `/health`, `aws elbv2 describe-target-health`
   - [x] partial fix 시 터미널 `[Verify]` suffix

3. **Debrief RCA**
   - [x] fix/verify 불균형 시 debrief 경고
   - [x] `rcaComplete` / `rcaMessage` in debrief payload

### 프론트엔드

1. **Incident 패널**
   - [x] Recent changes 목록
   - [x] verify 대기 배너 (`verification.awaitingVerification`)

2. **Debrief**
   - [x] RCA complete/incomplete 표시

### 완료 기준

- [x] 연속 fix without verify → 차단 + 회귀 테스트 (`Phase8VerificationGateTest`)
- [x] fix-chain 테스트에 `TrainingTestSupport.verify()` 삽입
- [x] `mvn test` green

**구현 요약 (2026-08-19):** verification gate, recent changes API/UI, debrief RCA flag.

### 예상 공수
Backend 2d, Frontend 1d, Tests 1d

---

## Phase 9 — Decision log (전체 ~93%)

### 목표
플레이어의 **troubleshooting path** 를 incident 종료 후 재현할 수 있게 한다. “무엇을 확인했고, 얼마나 걸렸고, 어디서 fix를 시도했는지”가 debrief의 1급 데이터가 된다.

### 백엔드

1. **`DecisionLogService`** (신규)
   - `SessionState`에 append-only `decisionEvents[]`: `{ atSimMinute, wallMs, kind, label, command?, tagsAdded?, scoreDelta? }`
   - kind: `INVESTIGATE` | `FIX` | `VERIFY` | `HINT` | `HYPOTHESIS` | `DANGEROUS` | `META`
   - `CommandService.execute()` / hint API / hypothesis / dangerous command hook에서 기록

2. **Path metrics**
   - `timeToFirstInvestigation`, `timeToFirstFix`, `investigationCommandCount`, `fixCommandCount`
   - `tagsCollectedOrder[]` — investigation tag 수집 순서
   - `unnecessaryAssumptions[]` — blind fix 시도, reboot, hint L3, repeat command 등

3. **API**
   - `GET /api/game/state` → `decisionLog` (live tail, 최근 N건)
   - debrief → `decisionLog` 전체 + `pathMetrics` + `idealPathSummary` (blueprint steps)

### 프론트엔드

1. **Incident 패널 — Decision log**
   - 접을 수 있는 타임라인: 명령·패널 점프·소요 시간(Δt)
   - tag 수집 시 ✓ 표시, fix/verify 색 구분

2. **Debrief — Path replay**
   - 전체 decision log + “first fix at T+Xm”
   - unnecessary assumption 하이라이트 (노란/빨간 배지)

### 완료 기준

- [x] 모든 터미널 명령이 decision log에 1:1 기록
- [x] debrief에 path metrics + full log 노출
- [x] blind fix 시도(rejected)도 log에 `BLOCKED`로 남음
- [x] `Phase9DecisionLogTest` + UI decision log / debrief path

**구현 요약 (2026-08-19):** `DecisionLogService`, live/debrief snapshots, Incident decision log panel, path metrics.

### 예상 공수
Backend 2d, Frontend 2d, Tests 1d

---

## Phase 10 — Hypothesis workbench (전체 ~94%)

### 목표
“정답 한 줄” 대신 **여러 가설을 증거로 기각**하는 실무 흐름. `hypothesis add` 메모를 구조화된 workbench로 승격한다.

### 백엔드

1. **`HypothesisWorkbenchService`** (신규)
   - 시나리오 engine별 **후보 가설 템플릿** (예: network / app / nginx / db / deploy / config)
   - 상태: `OPEN` | `SUPPORTED` | `RULED_OUT` | `CONFIRMED`
   - 전환 규칙: investigation tag·log snippet·metric alarm dimension ↔ 가설 support/refute

2. **명령 확장**
   - `hypothesis list` — 후보 + 상태
   - `hypothesis focus <id>` — 현재 집중 가설 (decision log 연동)
   - `hypothesis rule-out <id> [--reason]` — 근거와 함께 기각
   - 기존 `hypothesis add <text>` → custom OPEN 가설

3. **Blueprint 연동**
   - `ReasoningBlueprint`에 `competingHypotheses[]` (id, label, refuteTags, confirmTags)
   - completeness에 **“ruled out ≥1 wrong hypothesis”** 가중치 추가

4. **API / debrief**
   - `/api/game/state` → `hypotheses` (structured)
   - debrief: confirmed vs ruled-out vs never considered

### 프론트엔드

1. **Incident — Hypothesis panel**
   - Kanban 또는 테이블: Open / Supported / Ruled out / Confirmed
   - tag 수집 시 자동 SUPPORTED 애니메이션 (옵션)

2. **Debrief**
   - “You ruled out X correctly / missed Y” 피드백
   - ideal path의 첫 가설 분기와 비교

### 완료 기준

- [x] engine 1–20 각 ≥3 competing hypotheses 정의
- [x] tag 수집만으로 최소 1개 wrong hypothesis RULED_OUT 가능 (catalog #7, #10, #16 proxy)
- [x] debrief hypothesis summary + grade 반영 (discipline bonus)
- [x] `Phase10HypothesisWorkbenchTest`

**구현 요약 (2026-08-21):** `HypothesisWorkbenchService`, competing templates, `hypothesis list|focus|rule-out`, UI panel, debrief summary.

### 예상 공수
Backend 3d, Content 2d, Frontend 2d, Tests 1d

---

## Phase 11 — Choice-sensitive evidence (전체 ~95%)

### 목표
**“무엇을 먼저 볼지”** 에 따라 useful / irrelevant / misleading 증거 비율이 달라지게 한다. systematic narrowing을 강제한다.

### 백엔드

1. **`EvidenceLayerModel`** (신규)
   - 레이어: `EDGE` | `APP` | `DATA` | `NETWORK` | `DEPLOY` | `CONFIG`
   - `session.firstLayerExamined` — 첫 investigation tag가 속한 레이어
   - `session.layersExamined` — Set

2. **`EvidencePresentationService`**
   - 레이어별 evidence pool: `signal`, `noise`, `misleading`
   - 규칙 예:
     - symptom=502 + **metrics first** → ELB spike 선명, app log는 generic timeout (noise)
     - **logs first** → upstream error 선명, CPU metric flat (misleading “not CPU”)
     - **network first** → SG/NACL signal, app stack trace noise
   - `LogEventStore` / CLI output / alarm `stateReason`에 **조건부 seed** (session layer state 기반)

3. **Red herring & dead ends**
   - 일부 명령은 “정상처럼 보이는” 출력 (reboot suggestion trap, stale deploy marker)
   - decision log(Phase 9)에 `misleading` flag

4. **Path comparison (debrief finale)**
   - `idealPath`: blueprint step order + 권장 first layer
   - `playerPath`: decision log에서 derive
   - diff: skipped step, early fix, wrong layer first, time delta

### 프론트엔드

1. **Evidence quality hints (subtle)**
   - 과도한 spoiler 없이 log/metric 행에 signal strength 아이콘 (debrief 후 full reveal)

2. **Debrief — Path comparison view**
   - Side-by-side: Your path | Recommended engineering path
   - 레이어별 time spent pie + “started at wrong layer” callout

### 완료 기준

- [x] engine 1–10에 layer-sensitive evidence (최소 2 outcomes per scenario class)
- [x] first-layer choice가 동일 시나리오 replay에서 다른 noise 비율 생성 (deterministic seed)
- [x] debrief path comparison UI + `Phase11PathComparisonTest`
- [ ] blind test 3명 중 ≥2가 **layer**를 evidence-only로 식별 (프로토콜: Phase 7 blind test 확장)

**구현 요약 (2026-08-24):** `EvidenceLayerModel`, `EvidencePresentationService`, `PathComparisonService`, Incident evidence panel, debrief path comparison UI, misleading/evidenceQuality in decision log.

### 예상 공수
Backend 4d, Content 3d, Frontend 2d, Tests 2d

---

## CloudWatch 90% 체크리스트 (Phase 7 종료 시)

| # | 항목 |
|---|------|
| 1 | Namespace ≥ 4 (EC2, ELB, RDS, Logs) |
| 2 | Dimension (InstanceId, TargetGroup, LoadBalancer) |
| 3 | Period 1m/5m 선택 |
| 4 | Statistic Avg/Sum/Max |
| 5 | 시간 범위 15m–3h |
| 6 | 시뮬 clock 연동 시계열 |
| 7 | Alarm OK/ALARM/INSUFFICIENT_DATA |
| 8 | Alarm history |
| 9 | ≥2 동시 firing alarm (1 시나리오) |
| 10 | Log groups ≥ 3 |
| 11 | Log streams per group |
| 12 | Live tail |
| 13 | filter-log-events |
| 14 | Logs Insights (fields/filter/stats) |
| 15 | Metric filter → custom metric |
| 16 | Dashboard widgets |
| 17 | `aws cloudwatch get-metric-data` |
| 18 | `aws logs filter-log-events` |
| 19 | Console ↔ CLI 데이터 일치 |
| 20 | 50 시나리오 observability coverage |

---

## 코드 배치 (권장 패키지)

```
com.cloudops.lab.simulation.observability/
├── MetricCatalog.java
├── MetricTimeSeriesService.java
├── CloudWatchAlarmService.java
├── LogEventStore.java
├── LogTailService.java
├── LogsInsightsQueryEngine.java
├── MetricFilterService.java
└── DashboardDefinitionRegistry.java

com.cloudops.lab.simulation.decision/          # Phase 9–11
├── DecisionLogService.java
├── DecisionEvent.java
├── HypothesisWorkbenchService.java
├── HypothesisState.java
├── EvidenceLayerModel.java
└── EvidencePresentationService.java
```

**기존 클래스 역할 변경**
- `MonitoringService` → facade (snapshot 조립)
- `ScenarioLogService` → LogEventStore seed adapter (deprecated lines API는 Phase 3까지 병행)
- `ScenarioPresentationService` → alarms/dashboard UI DTO
- `VirtualCommandExecutor.aws()` → Phase 6 cloudwatch/logs 서브커맨드

---

## 구현 순서 의존성

```mermaid
flowchart TD
  P0[Phase 0 Baseline]
  P1[Phase 1 Metrics Engine]
  P2[Phase 2 Alarms]
  P3[Phase 3 Logs]
  P4[Phase 4 Insights]
  P5[Phase 5 Dashboards]
  P6[Phase 6 CLI Parity]
  P7[Phase 7 50 Scenarios]
  P8[Phase 8 Verify + Changes]
  P9[Phase 9 Decision Log]
  P10[Phase 10 Hypothesis Workbench]
  P11[Phase 11 Choice-Sensitive Evidence]

  P0 --> P1
  P1 --> P2
  P1 --> P3
  P3 --> P4
  P2 --> P5
  P1 --> P5
  P2 --> P6
  P3 --> P6
  P4 --> P6
  P5 --> P7
  P6 --> P7
  P7 --> P8
  P8 --> P9
  P9 --> P10
  P10 --> P11
```

**병렬 가능:** Phase 2 ↔ Phase 3 (Metrics 엔진 완료 후). Phase 9 backend ↔ Phase 10 blueprint authoring (API 계약 확정 후).

---

## 총 예상 일정 (1 FTE 기준)

| Phase | 기간 |
|-------|------|
| 1 | 1–1.5주 |
| 2 | 1주 |
| 3 | 1–1.5주 |
| 4 | 1.5–2주 |
| 5 | 1–1.5주 |
| 6 | 1주 |
| 7 | 1.5–2주 |
| 8 | 3–4일 |
| 9 | 1주 |
| 10 | 1–1.5주 |
| 11 | 1.5–2주 |
| **합계 (0–11)** | **~11–14주** |

---

## 다음 액션 (Phase 11 완료 후)

1. Phase 7 blind test 프로토콜에 **layer identification** 항목 추가 (human validation)
2. engine 11–20 layer-sensitive evidence 확장 (선택)
3. enterprise roadmap (LLM war room 등) 검토

---

## (참고) Phase 11 — 완료 (2026-08-24)

Choice-sensitive evidence, path comparison debrief, `Phase11PathComparisonTest`.

---

## (참고) Phase 10 — 완료 (2026-08-21)

Hypothesis workbench, competing hypotheses, discipline bonus, Incident/Debrief UI.

---

## (참고) Phase 9 — 완료 (2026-08-19)

`DecisionLogService`, live/debrief snapshots, Incident decision log, path metrics.

---

## (참고) Phase 1 착수 — 이미 완료

1. `MetricCatalog` + `MetricTimeSeriesService` 스켈레ton + unit test
2. `GameStateController`에 `/api/game/metrics` 추가
3. `game.js` CloudWatch 탭: period/range selector
4. engine 16–20 `computeMetrics` 채우기 (generic 제거)

Phase 1 PR 단위로 쪼개면 리뷰·회귀 테스트(`ScenarioMinimumCommandTests`) 유지가 쉽습니다.

---

## 관련 문서

- [SIMULATION_PLATFORM.md](./SIMULATION_PLATFORM.md) — 플랫폼 계약
- [ARCHITECTURE.md](./ARCHITECTURE.md) — 레이어 구조
- [TRAINING_MODE.md](./TRAINING_MODE.md) — investigation gate (Phase 7에서 Logs 연동)
