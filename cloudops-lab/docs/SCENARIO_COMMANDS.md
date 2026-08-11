# 시나리오 1~15 — 최소 명령 세트 (실무형 · 복합)

실제 Shell/AWS가 아닌 **시뮬레이터 whitelist** 기준입니다. **조사**로 원인을 좁힌 뒤, **해결** 명령을 **모두** 적용해야 장애가 풀립니다.

공통: `help`, `clear`, `whoami`, `hostname`, `systemctl status app|nginx`, `tail`/`cat` 로그, `curl localhost` / `curl http://cloudops.local/`

---

| # | 제목 | 조사 (예) | 해결 (순서 무관, 전부) |
|---|------|-----------|------------------------|
| 1 | SG HTTP 차단 | `curl-test`, `check-sg`, `check-nacl`, `check-route-table` | `sg allow 80` → `nacl allow 80` → `route add igw-public` → `ec2 assign-public-ip` |
| 2 | 앱 프로세스 다운 | `systemctl status app`, `ps aux \| grep java`, `curl localhost` | `systemctl reset-failed app` → `systemctl restart app` |
| 3 | 디스크 100% | `df -h`, `du -sh /var/log`, `systemctl status nginx`, `tail` 앱 로그 | `truncate -s 0 /var/log/application.log` → `systemctl restart nginx` → `systemctl restart app` |
| 4 | CPU 100% | `top`, `config show datasource`, Monitoring CPU | `config set max_pool_size 30` → `systemctl restart app` |
| 5 | 잘못된 API URL | `config show`, `printenv`, `tail` 로그 | `config set API_BASE_URL https://api.production.local` → `systemctl restart app` |
| 6 | RDS SG 차단 | `nc -zv db-server 3306`, `check-sg`, `tail` 로그 | `rds allow web-sg 3306` → `sg allow 3306` |
| 7 | DB 비밀번호 오류 | `mysql-connect-test`, `config show db`, `systemctl status app` | `config set db_password <value>` → `systemctl restart app` |
| 8 | DNS + Public IP | `nslookup`, `aws ec2 describe-instances`, `curl-test` | `dns set cloudops.local <EC2 Public IP>` → `ec2 assign-public-ip` |
| 9 | Nginx upstream | `cat … app.conf`, `tail nginx/error.log`, `ss -lntp` | `nginx set upstream localhost:8080` → `systemctl restart nginx` |
| 10 | ALB 헬스체크 | `aws elbv2 describe-target-health`, `curl localhost/health`, `cat … app.conf` | `nginx set upstream localhost:8080` → `systemctl restart nginx` → `alb set-health-path /health` |
| 11 | IAM + S3 | `aws iam …`, `aws s3api get-bucket-policy`, `tail` 로그 | `iam attach-policy S3ReadOnly` → `s3 allow-role app-role` |
| 12 | S3 버킷 정책 | `aws s3api get-bucket-policy`, `aws iam list-attached-role-policies` | `iam attach-policy S3ReadOnly` → `s3 allow-role app-role` |
| 13 | Private NAT + NACL | `network route-table`, `check-nacl`, `curl external-api` | `route add 0.0.0.0/0 nat-gateway` → `nacl allow 443` |
| 14 | Docker 포트 | `docker ps`, `ss -lntp`, `systemctl status app` | `docker remap app 8080:8080` → `systemctl restart app` |
| 15 | pool + CPU | `db connections`, `top`, `tail` 로그, `config show` | `config set max_pool_size 30` → `systemctl restart app` **또는** `deployment rollback` |

## 지원 Linux / AWS (전 시나리오 공통)

- **Linux:** `ping`, `curl`, `ps`, `top`, `df`, `du`, `ss`, `netstat`(→`ss`), `systemctl`, `tail`, `cat`, `ls`, `grep`(stub), `printenv`, `nslookup`, `dig`, `nc`, `traceroute`, `truncate`
- **AWS (가상):** `aws ec2 describe-instances`, `aws ec2 describe-security-groups`, `aws rds describe-db-instances`, `aws elbv2 describe-target-health`, `aws sts get-caller-identity`, `aws iam list-attached-role-policies`, `aws s3 ls`, `aws s3api get-bucket-policy`
- **게임(상태 변경):** `sg`, `rds`, `dns`, `config`, `nginx`, `alb`, `iam`, `s3`, `route`, `docker`, `deployment`, `network`, `db`, `mysql-connect-test`, `nacl`, `ec2`, `check-sg`, `check-nacl`, `check-route-table`, `curl-test`

목록에 없는 명령은 `command not found` 입니다.
