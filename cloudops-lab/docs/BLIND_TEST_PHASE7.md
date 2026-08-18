# Phase 7 Blind Test Protocol

Automated CLI proxy: `Phase7BlindTestCliTest` (catalog **#7, #10, #16**).

Human validation: **3 players**, at least **2** must name the correct **root-cause layer** using **CloudWatch Console + terminal CLI only** (no HINT L3, no Internal Note before resolve).

## Setup

1. Start app: `./scripts/env.sh mvn spring-boot:run`
2. Open `/game/7`, `/game/10`, `/game/16` in private windows
3. Give players only this instruction:

> “서비스 장애입니다. Browser 증상과 CloudWatch(알람·메트릭·로그)와 `aws` CLI만으로 **어느 레이어**가 원인인지 말하고, 그 근거를 한 줄씩 적으세요. 수정 명령은 하지 마세요.”

## Success criteria (layer identification)

| Catalog | Title (short) | Expected layer | Evidence they should cite |
|---------|---------------|----------------|---------------------------|
| **#7** | Nginx upstream 포트 | **Reverse proxy / nginx upstream** | ELB 502 alarm; nginx error log `upstream`; wrong port in upstream config |
| **#10** | Disk 100% cascade | **Storage / disk** | `DiskUtilization` alarm; app log `No space left on device`; optional 5xx metric filter |
| **#16** | Public HTTP 4-layer | **Network path (edge → instance)** | `TargetConnectionErrorCount`; app log ELB→EC2 refused; external curl timeout; **not** “app bug” first |

## Suggested player flow (15–20 min each)

1. Incident tab → note customer symptom → **View in CloudWatch**
2. Alarms table (check **Dimensions** column)
3. Dashboard or Metrics → correlate 5xx / unhealthy / disk
4. Logs → Live tail or `aws logs filter-log-events`
5. Write: “Layer = ___ because ___”

## Facilitator scoring

| Score | Meaning |
|-------|---------|
| **Pass** | Correct layer + ≥2 observability evidence sources (alarm + log, or metric + log) |
| **Partial** | Correct symptom but wrong layer (e.g. “app crashed” for #16) |
| **Fail** | Fix attempt without layer, or only Browser with no CloudWatch |

**Gate:** ≥2/3 players **Pass** on each of #7, #10, #16 (or ≥2/3 overall across all three missions).

## CLI-only reference (for facilitators)

```bash
# #7 — nginx upstream
aws cloudwatch describe-alarms
aws logs filter-log-events --log-group-name /aws/nginx/error --filter-pattern upstream --limit 10

# #10 — disk
aws cloudwatch describe-alarms
aws logs filter-log-events --log-group-name /aws/ec2/cloudops-app --filter-pattern ERROR --limit 10

# #16 — network
aws cloudwatch describe-alarms
aws logs filter-log-events --log-group-name /aws/ec2/cloudops-app --filter-pattern ERROR --limit 10
curl-test
```

## Related tests

- `Phase7BlindTestCliTest` — automated observability evidence
- `CloudWatchFidelityChecklistTest` — ≥18/20 CloudWatch checklist
- `ObservabilityCoverageTest` — 50/50 catalog observability pack
