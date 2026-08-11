# 시나리오 카탈로그 (50 missions)

## Basic Troubleshooting (30)

**초급 10 · 중급 10 · 고급 10** — 단일 서버·서비스 중심 장애.  
Level 1 (Server) → Level 2 (Cloud) → 고급(21~30) 프로덕션급 스토리 변형.

| # | 티어 | ★ | 제목 | 해결 요약 |
|---|------|---|------|-----------|
| 1 | 초급 | 1 | 앱 프로세스 중지 | `systemctl restart app` |
| 2 | 초급 | 1 | Nginx down | `systemctl restart nginx` |
| 3 | 초급 | 2 | SG HTTP(80)만 차단 | `sg allow 80` |
| 4 | 초급 | 2 | SG HTTPS(443) 차단 | `sg allow 443` |
| 5 | 초급 | 2 | 디스크 full → 로그 truncate | `truncate …` → `restart app` |
| 6 | 초급 | 2 | staging API URL | `config set …production…` → `restart app` |
| 7 | 초급 | 2 | Nginx upstream | `nginx set upstream …` → `restart nginx` |
| 8 | 초급 | 2 | Docker 포트 | `docker remap …` → `restart app` |
| 9 | 초급 | 2 | 앱 crash + systemd failed | `reset-failed` → `restart app` |
| 10 | 초급 | 2 | 디스크 full + nginx/app | `truncate` → `restart nginx` → `restart app` |
| 11 | 중급 | 3 | CPU + pool | `config set max_pool_size 30` → `restart app` |
| 12 | 중급 | 3 | RDS + 앱 SG | `rds allow …` → `sg allow 3306` |
| 13 | 중급 | 3 | DB password + reload | `config set db_password` → `restart app` |
| 14 | 중급 | 3 | DNS + Public IP | `dns set …` → `ec2 assign-public-ip` |
| 15 | 중급 | 3 | ALB + nginx | nginx 2단계 → `alb set-health-path /health` |
| 16 | 중급 | 3 | 4겹 퍼블릭 HTTP | #1과 동일 4명령 |
| 17 | 중급 | 3 | NAT + NACL egress | `route nat` → `nacl allow 443` |
| 18 | 중급 | 3 | IAM + S3 | `iam attach-policy` → `s3 allow-role` |
| 19 | 중급 | 3 | S3 + IAM | 동일 |
| 20 | 중급 | 3 | pool + CPU | `config pool` + restart 또는 `deployment rollback` |
| 21~30 | 고급 | 4~5 | 프로덕션 변형 | #16,#17,#12,#15,#14,#20,#18,#8,#13,#16 엔진과 동일 |

## Large-Scale Infrastructure (20)

고급(#30) 아래 별도 트랙. **#31~50** — LB·ASG·분산·프로덕션 인시던트.  
시뮬레이션 엔진은 기존 `engineId` 재사용(스토리·조사 흐름만 대규모).

| # | 레벨 | ★ | 주제 | 엔진 참고 |
|---|------|---|------|-----------|
| 31~40 | Level 3 Distributed | 4 | LB partial, ASG, pool, Redis, K8s, AZ, queue, MS network | #15,#4,#14,#13,#5 등 |
| 41~50 | Level 4 Production Incident | 5 | 연쇄, 5xx 타임라인, RDS mesh, DNS DR, CDN, VPC, war room | #3,#20,#6,#1 등 |

**#47** 예시 브리핑: 14:03 신고 급증 → 14:04 5xx 28% → CPU 정상 → DB Connection 98% — 원인 추적 후 복구.

모든 미션은 **잠금 없이** 바로 선택할 수 있습니다.

조사·명령 상세: [SCENARIO_COMMANDS.md](./SCENARIO_COMMANDS.md) · [TRAINING_MODE.md](./TRAINING_MODE.md)

코드: `com.cloudops.lab.scenario.ScenarioCatalog`
