# 실무형 트레이닝 모드 (전 시나리오)

## 공통 규칙

1. **조사 강제** — 시나리오마다 `ScenarioTrainingRegistry`에 정의된 investigation 태그를 터미널 조사 명령으로 수집하기 전에는 **수정(해결) 명령이 상태를 바꾸지 않습니다.**  
   차단 시: `⚠ 원인 파악 없이 변경은 실무에서 위험합니다.` + 누락 태그 + 권장 명령

2. **위험 명령** — `DangerousCommandService`  
   - `sg allow 0-65535` → 보안 거부, −50점  
   - `delete-sg` → SG 삭제·장애 확대, −80점  
   - `reboot-instance` / `aws ec2 reboot-instances` → 앱 중단, −40점  

3. **복합 장애** — 시나리오 1~15 모두 **2~4개 원인**이 겹치며, **해결 명령도 2~4개** 필요합니다 (순서 무관, 전부 적용).

4. **로그** — `ScenarioLogService`가 시나리오·상태별 `[ERROR]`/`[WARN]`/`[INFO]` CloudWatch 스타일 로그 제공 (Logs 탭 + `/api/game/state`)

## 진단 명령 (공통)

| 명령 | 역할 |
|------|------|
| `check-sg` | SG 규칙 요약 |
| `check-nacl` | 서브넷 NACL (인바운드·아웃바운드) |
| `check-route-table` | 라우팅 테이블 |
| `curl-test` | `curl http://cloudops.local/` 외부 경로 |

## 시나리오별 복합 장애 · 조사 · 해결

| # | 복합 원인 (요약) | 필수 조사 태그 | 해결 (전부 필요) |
|---|------------------|----------------|------------------|
| 1 | SG + NACL + IGW 라우트 + Public IP | curl-ext, sg, nacl, network | `sg allow 80` → `nacl allow 80` → `route add igw-public` → `ec2 assign-public-ip` |
| 2 | 앱 crash + systemd failed | app-service, process, curl-app | `systemctl reset-failed app` → `systemctl restart app` |
| 3 | 디스크 full + 앱/nginx down | disk, app-log, nginx | `truncate … application.log` → `systemctl restart nginx` → `systemctl restart app` |
| 4 | CPU spike + pool 과소 | cpu, config | `config set max_pool_size 30` → `systemctl restart app` |
| 5 | staging API URL + 프로세스 env 미반영 | config, env, app-log | `config set API_BASE_URL …production…` → `systemctl restart app` |
| 6 | RDS SG + 앱 SG egress 3306 | db-port, sg | `rds allow web-sg 3306` → `sg allow 3306` |
| 7 | DB 비밀번호 + JVM 미리로드 | db-auth, config, app-service | `config set db_password …` → `systemctl restart app` |
| 8 | DNS A레코드 + EC2 Public IP 없음 | dns, ec2, curl-ext | `dns set cloudops.local <IP>` → `ec2 assign-public-ip` |
| 9 | nginx upstream 포트 + reload 안 함 | nginx-conf, nginx-log, ports | `nginx set upstream localhost:8080` → `systemctl restart nginx` |
| 10 | ALB health path + nginx upstream | health, alb, nginx-conf | `nginx set upstream localhost:8080` → `systemctl restart nginx` → `alb set-health-path /health` |
| 11 | IAM 정책 + S3 버킷 정책 | iam, s3, app-log | `iam attach-policy S3ReadOnly` → `s3 allow-role app-role` |
| 12 | S3 버킷 + IAM (동일 패턴) | s3, iam | `iam attach-policy S3ReadOnly` → `s3 allow-role app-role` |
| 13 | NAT 라우트 + NACL HTTPS egress | network, egress | `route add 0.0.0.0/0 nat-gateway` → `nacl allow 443` |
| 14 | Docker 포트 매핑 + 컨테이너 앱 down | docker, ports, app-service | `docker remap app 8080:8080` → `systemctl restart app` |
| 15 | pool 고갈 + CPU 과부하 | db, app-log, cpu | `config set max_pool_size 30` → `systemctl restart app` **또는** `deployment rollback` |

상세 명령 예시는 [SCENARIO_COMMANDS.md](./SCENARIO_COMMANDS.md) 를 참고하세요.

## 코드 위치

- `com.cloudops.lab.training.ScenarioTrainingRegistry`
- `com.cloudops.lab.training.InvestigationGateService`
- `com.cloudops.lab.training.DangerousCommandService`
- `com.cloudops.lab.model.ServerState` — `isScenarioN…()` 복합 해결 조건
