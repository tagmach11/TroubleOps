package com.cloudops.lab.scenario;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Structured troubleshooting hints per catalog mission (action + ops rationale).
 */
public final class ScenarioHintLibrary {

    private static final Map<Integer, ScenarioHint[]> HINTS = new LinkedHashMap<>();

    static {
        HINTS.put(1, h(
                hl("curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8080/health",
                        "로컬에서 앱이 살아 있는지 먼저 확인합니다. SG·nginx 문제와 프로세스 다운을 분리해 무작정 재기동을 피합니다."),
                hl("systemctl status app && ps aux | grep java",
                        "systemd가 active인데 프로세스만 죽은 경우가 많습니다. unit 상태와 PID를 대조해 재기동 대상을 확정합니다."),
                hl("systemctl restart app",
                        "원인이 프로세스 중단이면 재기동으로 복구합니다. nginx·디스크 등 다른 층은 이미 정상일 때만 앱만 올립니다.")));

        HINTS.put(2, h(
                hl("systemctl status nginx",
                        "502는 upstream과 프록시 중 하나가 죽었을 때 흔합니다. nginx unit부터 보면 앱 vs 프록시 레이어를 나눕니다."),
                hl("curl -s http://127.0.0.1:8080/",
                        "앱 포트가 응답하면 장애는 리버스 프록시 쪽입니다. nginx만 dead인 패턴을 빠르게 잡을 수 있습니다."),
                hl("systemctl restart nginx",
                        "프록시만 중단된 경우 nginx 재기동이 최소 변경입니다. 앱까지 재시작하면 세션·풀까지 흔들릴 수 있습니다.")));

        HINTS.put(3, h(
                hl("curl-test http://<public-ip>/",
                        "외부 경로 타임아웃은 SG·NACL·라우트와 구분해야 합니다. 시뮬레이션 외부 curl로 증상을 재현합니다."),
                hl("check-sg",
                        "단일 포트(80) 누락은 SG에서 자주 납니다. NACL·EIP가 정상이어도 인바운드 규칙 하나로 전체 HTTP가 막힙니다."),
                hl("sg allow 80",
                        "HTTP(80) 인바운드를 허용합니다. SG는 stateful이라 허용 규칙만으로 ESTABLISHED 응답도 통과합니다.")));

        HINTS.put(4, h(
                hl("curl-test https://<public-ip>/",
                        "HTTP는 되고 HTTPS만 실패하면 443·TLS 경로를 봅니다. 80 SG와 443 SG는 별도 규칙입니다."),
                hl("check-sg",
                        "리스너 443과 SG 인바운드 443을 대조합니다. 한쪽만 열려 있으면 브라우저는 연결 실패·503을 냅니다."),
                hl("sg allow 443",
                        "HTTPS(443) 인바운드를 추가합니다. 운영에서는 80만 열고 443을 깜빡하는 배포 실수가 잦습니다.")));

        HINTS.put(5, h(
                hl("df -h",
                        "500과 쓰기 실패는 디스크 full과 연결됩니다. 용량부터 보면 로그 폭주 vs 설정 오류를 가릅니다."),
                hl("du -sh /var/log/*",
                        "어느 로그가 공간을 썼는지 찾습니다. application.log 한 파일이 원인인 경우 truncate가 안전합니다."),
                hl("truncate -s 0 /var/log/application.log && systemctl restart app",
                        "공간 확보 후 앱을 올립니다. 디스크가 꽉 찬 채 restart하면 unit이 또 실패할 수 있습니다.")));

        HINTS.put(6, h(
                hl("config show",
                        "파일 설정과 실행 중 프로세스 env가 다를 수 있습니다. staging URL이 남았는지 설정 파일부터 확인합니다."),
                hl("printenv | grep -i api",
                        "재기동 전까지 구 env가 살아 있습니다. printenv로 실제 호출 URL을 프로덕션과 비교합니다."),
                hl("config set API_BASE_URL https://api.production.local && systemctl restart app",
                        "올바른 URL 반영에는 프로세스 재기동이 필요합니다. config만 바꾸고 restart 안 하면 증상이 그대로입니다.")));

        HINTS.put(7, h(
                hl("tail -n 50 /var/log/nginx/error.log",
                        "502 upstream connect failed는 포트 불일치 신호입니다. error.log에 refused/timeout이 찍힙니다."),
                hl("grep proxy_pass /etc/nginx/conf.d/app.conf",
                        "proxy_pass 포트와 앱 listen 포트(8080)를 맞춥니다. 8081로 향하면 nginx만 정상이어도 502입니다."),
                hl("nginx set upstream localhost:8080 && systemctl restart nginx",
                        "upstream 수정 후 reload/restart합니다. 앱 포트를 바꾸기보다 nginx를 맞추는 편이 변경 범위가 작습니다.")));

        HINTS.put(8, h(
                hl("docker ps --format 'table {{.Names}}\t{{.Ports}}'",
                        "컨테이너는 running인데 호스트 포트가 8081→8080이면 외부 8080 접속은 timeout입니다."),
                hl("ss -lntp | grep 8080",
                        "호스트에서 실제 listen 포트를 확인합니다. publish 매핑 오류는 docker ps만으로도 자주 드러납니다."),
                hl("docker remap app 8080:8080 && systemctl restart app",
                        "호스트 8080:컨테이너 8080으로 맞춥니다. SG·nginx를 고치기 전에 바인딩부터 검증합니다.")));

        HINTS.put(9, h(
                hl("systemctl status app",
                        "failed unit은 restart가 거부될 수 있습니다. ActiveState와 Result=failed를 먼저 봅니다."),
                hl("journalctl -u app -n 30 --no-pager",
                        "crash 원인(OOM·설정)을 로그로 확인합니다. reset-failed는 원인 파악 후에 해야 재발을 막습니다."),
                hl("systemctl reset-failed app && systemctl restart app",
                        "failed 플래그를 지운 뒤 재기동합니다. 프로세스가 없으면 ps aux | grep java로 잔존 PID도 확인합니다.")));

        HINTS.put(10, h(
                hl("df -h && df -i",
                        "디스크 100%면 nginx·app 모두 쓰기·로그에 실패합니다. 용량과 inode를 함께 봅니다."),
                hl("systemctl status nginx && systemctl status app",
                        "스토리지 연쇄 중단인지 레이어별 상태를 나눕니다. truncate 전에 어떤 unit이 dead인지 기록합니다."),
                hl("truncate -s 0 /var/log/application.log && systemctl restart nginx && systemctl restart app",
                        "공간 확보 → 프록시 → 앱 순으로 복구합니다. 한 번에 restart만 하면 디스크 full로 또 죽습니다.")));

        HINTS.put(11, h(
                hl("top -bn1 | head -20",
                        "CPU 98%만 보면 스케일 아웃부터 하기 쉽습니다. top으로 busy wait vs pool 대기 패턴을 구분합니다."),
                hl("config show | grep -i pool",
                        "max_pool_size=5면 retry storm으로 CPU가 같이 치솟습니다. pool 고갈과 CPU 과부하는 한 원인일 수 있습니다."),
                hl("config set max_pool_size 30 && systemctl restart app",
                        "풀을 늘리고 재기동해 대기 스레드를 줄입니다. 무작정 scale-out하면 DB connection만 더 잡아먹을 수 있습니다.")));

        HINTS.put(12, h(
                hl("nc -zv db-server 3306",
                        "앱 SG만 열고 RDS SG가 막혀 있으면 timeout입니다. DB 포트 reachability를 앱 호스트에서 테스트합니다."),
                hl("check-sg",
                        "RDS 인바운드(앱 SG)와 EC2 egress 3306을 양쪽 봅니다. DB 연결은 stateful SG도 양단 규칙이 필요합니다."),
                hl("rds allow web-sg 3306 && sg allow 3306",
                        "RDS에 앱 SG 허용, 앱에서 DB로 egress 허용합니다. 한쪽만 수정하면 regression이 남습니다.")));

        HINTS.put(13, h(
                hl("mysql-connect-test",
                        "Secrets rotation 후 앱만 구 비밀번호면 Access denied입니다. DB 직접 연결로 자격 증명을 분리 검증합니다."),
                hl("config show db",
                        "설정 파일의 db_password와 Secrets Manager 최신값을 대조합니다. reload 없이는 JVM이 구 값을 씁니다."),
                hl("config set db_password <new> && systemctl restart app",
                        "새 비밀번호 반영 후 재기동합니다. DB만 바꾸고 앱 pool은 옛 연결 정보로 retry합니다.")));

        HINTS.put(14, h(
                hl("nslookup cloudops.local",
                        "DNS가 구 IP를 가리키면 NXDOMAIN·timeout이 납니다. 레코드와 실제 EC2 Public IP를 비교합니다."),
                hl("ec2 describe-instances",
                        "인스턴스에 Public IP가 없으면 A레코드를 맞춰도 연결되지 않습니다. IP 할당 상태를 확인합니다."),
                hl("dns set cloudops.local <IP> && ec2 assign-public-ip",
                        "A레코드와 Public IP를 동시에 맞춥니다. Failover·재기동 후 흔한 DR 불일치 패턴입니다.")));

        HINTS.put(15, h(
                hl("aws elbv2 describe-target-health",
                        "ALB unhealthy는 health path·upstream·앱 중 하나입니다. TG 상태로 LB vs 인스턴스를 나눕니다."),
                hl("curl -s http://127.0.0.1/health",
                        "nginx 뒤 upstream 포트와 /health 응답을 로컬에서 확인합니다. 8081 drift면 TG는 계속 unhealthy입니다."),
                hl("nginx set upstream localhost:8080 && systemctl restart nginx && alb set-health-path /health",
                        "upstream·health path·nginx를 맞춥니다. ALB만 고치고 nginx가 8081이면 503이 지속됩니다.")));

        HINTS.put(16, h(
                hl("curl-test http://<public-ip>/ && curl -s http://127.0.0.1:8080/",
                        "localhost OK·외부 timeout이면 퍼블릭 경로 4겹(SG·NACL·route·EIP)입니다. 경로를 분리합니다."),
                hl("check-sg && check-nacl && network route-table",
                        "한 레이어만 고치면 다음 hop에서 또 막힙니다. 조사 단계에서 네 가지를 모두 스냅샷합니다."),
                hl("sg allow 80 && nacl allow 80 && route add igw && ec2 assign-public-ip",
                        "외부 HTTP 경로 전 구간을 순서대로 복구합니다. EIP 없이 SG만 열면 여전히 unreachable입니다.")));

        HINTS.put(17, h(
                hl("network route-table",
                        "Private subnet에서 0.0.0.0/0→NAT가 없으면 외부 API·yum이 실패합니다. 라우트부터 봅니다."),
                hl("check-nacl",
                        "NAT가 있어도 NACL egress 443 DENY면 HTTPS만 죽습니다. SG와 달리 NACL은 stateless라 egress도 필요합니다."),
                hl("route add nat-gateway && nacl allow 443",
                        "NAT 경로와 HTTPS egress를 허용합니다. 아웃바운드는 인바운드 SG만으로는 해결되지 않습니다.")));

        HINTS.put(18, h(
                hl("iam list-attached-role-policies",
                        "앱 role에 s3:GetObject가 없으면 SDK는 AccessDenied입니다. IAM 쪽 deny/미부착을 먼저 확인합니다."),
                hl("s3 get-bucket-policy",
                        "버킷 정책이 role ARN을 deny하면 IAM allow도 무시됩니다. 리소스 정책과 identity 정책을 같이 봅니다."),
                hl("iam attach-policy <s3-read> && s3 allow-role <app-role-arn>",
                        "Role 정책과 bucket allow를 모두 맞춥니다. S3 403은 한쪽만 수정하면 재현됩니다.")));

        HINTS.put(19, h(
                hl("s3 get-bucket-policy | grep Principal",
                        "Principal이 다른 role이면 403입니다. 버킷 policy의 Principal ARN과 실행 role을 대조합니다."),
                hl("iam list-attached-role-policies",
                        "크로스 체크: bucket은 allow인데 role에 policy 없음, 또는 그 반대 패턴을 찾습니다."),
                hl("iam attach-policy <policy> && s3 allow-role <app-role-arn>",
                        "양쪽을 동시에 allow합니다. 정적 자산 403은 IAM·S3 중 하나만 고친 배포 실수가 많습니다.")));

        HINTS.put(20, h(
                hl("db connections",
                        "502+DB timeout은 pool 고갈 신호입니다. CPU만 보면 배포 rollback을 놓치기 쉽습니다."),
                hl("top -bn1 && config show | grep pool",
                        "배포 직후 pool misconfig와 CPU spike가 같이 오면 retry가 DB를 더 압박합니다."),
                hl("deployment rollback 또는 config set max_pool_size 30 && systemctl restart app",
                        "최근 배포면 rollback, 설정 regression이면 pool 확장 후 restart합니다. 둘 다 blind restart는 피합니다.")));

        HINTS.put(21, h(
                hl("curl-test 외부 URL && curl -s http://127.0.0.1:8080/",
                        "엣지 전 구간 장애는 내부 정상·외부 timeout 패턴입니다. 침투 테스트 전 공개 경로를 레이어별로 분리합니다."),
                hl("check-sg && check-nacl && network route-table && ec2 describe-instances",
                        "VPC map상 SG→NACL→IGW route→EIP 순으로 조사합니다. 한 레이어 수정 후 다음 hop을 바로 검증합니다."),
                hl("sg allow 80 && nacl allow 80 && route add igw && ec2 assign-public-ip",
                        "복합 네트워크는 4 fixes가 모두 필요합니다. 부분 복구는 일부 리전·일부 클라이언트만 살아나는 착시를 줍니다.")));

        HINTS.put(22, h(
                hl("network route-table (private subnets)",
                        "프라이빗 전 AZ 아웃바운드 실패는 NAT route regression입니다. 배치·webhook이 같은 NAT를 씁니다."),
                hl("check-nacl (egress 443)",
                        "NAT metrics가 정상이어도 NACL egress DENY면 HTTPS만 전면 실패합니다. stateless egress 규칙을 확인합니다."),
                hl("route add nat-gateway && nacl allow 443",
                        "아웃바운드 전면 복구는 route+NACL 쌍입니다. SG ingress 변경은 private egress와 무관합니다.")));

        HINTS.put(23, h(
                hl("journalctl -u app | grep -i 'connection\\|timeout'",
                        "Black Friday DB SG regression은 앱 로그에 connection timeout이 쏟아집니다. DB reachability를 먼저 증명합니다."),
                hl("nc -zv db-server 3306 && check-sg",
                        "양방향 SG: RDS inbound(앱 SG), EC2 egress 3306. 한쪽 regression이 전 주문·결제를 끊습니다."),
                hl("rds allow web-sg 3306 && sg allow 3306",
                        "프로덕션 DB 연결 두절은 양단 SG 수정이 표준 복구입니다. 앱 restart만으로는 SG deny가 남습니다.")));

        HINTS.put(24, h(
                hl("aws elbv2 describe-target-health",
                        "블루/그린 cutover 실패는 새 TG unhealthy가 핵심입니다. old TG healthy·new unhealthy를 비교합니다."),
                hl("grep proxy_pass /etc/nginx/conf.d/app.conf && curl -s http://127.0.0.1/health",
                        "새 인스턴스 nginx upstream drift(8081)면 health check가 실패합니다. 3단계: upstream→nginx→ALB path."),
                hl("nginx set upstream localhost:8080 && systemctl restart nginx && alb set-health-path /health",
                        "cutover는 LB health와 nginx 설정이 동시에 맞아야 합니다. TG만 바꾸고 upstream이 틀리면 503 지속.")));

        HINTS.put(25, h(
                hl("nslookup cloudops.local && ec2 describe-instances",
                        "Failover 후 DNS는 새 IP인데 EC2 Public IP null이면 timeout입니다. 두 값을 나란히 적습니다."),
                hl("curl-test http://<dns-resolved-ip>/",
                        "DNS는 되나 연결 timeout이면 IP·SG·EIP 불일치입니다. resolved IP가 실제 attach된 IP인지 확인합니다."),
                hl("dns set cloudops.local <IP> && ec2 assign-public-ip",
                        "DR runbook: A레코드와 Public IP를 한 트랜잭션처럼 맞춥니다. 구 IP만 DNS에서 빼면 NXDOMAIN은 줄어도 timeout 남음.")));

        HINTS.put(26, h(
                hl("db connections && top -bn1",
                        "피크에서 Auto scale 한계+pool misconfig면 502가 폭증합니다. connection saturated와 CPU를 동시에 봅니다."),
                hl("config show | grep -i pool",
                        "scale-out이 pool=5인 앱을 더 늘리면 DB connection만 증폭합니다. 원인이 설정이면 rollback/pool fix가 우선."),
                hl("deployment rollback 또는 config set max_pool_size 30 && systemctl restart app",
                        "트래픽 피크는 rollback vs pool 확장 trade-off입니다. blind scale-out은 RDS를 더 위험하게 만듭니다.")));

        HINTS.put(27, h(
                hl("iam list-attached-role-policies && s3 get-bucket-policy",
                        "CDN origin 403 연쇄는 IAM+ bucket deny입니다. CloudFront origin access role ARN을 policy와 대조합니다."),
                hl("grep app role /var/log/app.log",
                        "앱이 assume하는 role ARN이 bucket Principal과 일치하는지 확인합니다. 잘못된 role이면 전 자산 403."),
                hl("iam attach-policy <s3-read> && s3 allow-role <app-role-arn>",
                        "정적 자산 전면 Deny는 양쪽 allow로 풉니다. CDN만 purge해도 origin 403이면 JS·이미지는 그대로입니다.")));

        HINTS.put(28, h(
                hl("docker ps --format '{{.Names}} {{.Ports}}' (노드별)",
                        "K8s 노드마다 DaemonSet publish drift면 일부 노드만 timeout입니다. PORTS 컬럼을 노드 간 diff합니다."),
                hl("curl -s http://127.0.0.1:8080/ (문제 노드에서)",
                        "컨테이너 내부 app down vs host port wrong을 분리합니다. localhost 실패면 컨테이너, 외부만 실패면 publish."),
                hl("docker remap app 8080:8080 && systemctl restart app",
                        "drift 노드만 remap+restart합니다. 전 클러스터 rolling restart 전에 포트 매핑부터 표준화합니다.")));

        HINTS.put(29, h(
                hl("grep -i 'access denied' /var/log/app/application.log",
                        "Secrets rotation 후 미재기동이면 DB auth API가 전면 500입니다. 로그로 credential mismatch를 확인합니다."),
                hl("config show db && mysql-connect-test",
                        "config의 password와 Secrets 최신값, mysql-connect-test 성공 여부를 triangulate합니다."),
                hl("config set db_password <new> && systemctl restart app",
                        "rotation runbook: secret update → config → restart all tiers. 한 tier만 restart면 인증 API만 살아남습니다.")));

        HINTS.put(30, h(
                hl("curl-test && curl localhost:8080 (시간 압박 전 조사)",
                        "워룸 시나리오는 blind fix 금지입니다. 외부/내부 curl로 4겹 네트워크 vs 앱을 2분 안에 분리합니다."),
                hl("check-sg && check-nacl && network route-table",
                        "변경 전 investigation: CEO 포털 timeout은 퍼블릭 경로 regression일 확률이 높습니다. 4레이어 체크리스트."),
                hl("sg allow 80 && nacl allow 80 && route add igw && ec2 assign-public-ip",
                        "확정 후 4 fixes 일괄 적용합니다. 한 개씩 hotfix하면 on-call bridge 시간만 늘고 RCA가 흐려집니다.")));

        HINTS.put(31, h(
                hl("aws elbv2 describe-target-health",
                        "LB 뒤 3대 중 1 unhealthy면 간헐적 503입니다. 어떤 target이 out인지 ID를 특정합니다."),
                hl("각 target에서 curl -s http://127.0.0.1:8080/health",
                        "노드별 localhost health로 nginx upstream drift를 찾습니다. healthy 노드와 unhealthy만 diff합니다."),
                hl("nginx set upstream localhost:8080 && systemctl restart nginx && alb set-health-path /health",
                        "부분 장애는 bad node의 upstream+health path 정렬이 최소 blast radius입니다. ASG 전체 replace는 과합니다.")));

        HINTS.put(32, h(
                hl("deployment status",
                        "스케일 아웃 실패+남은 인스턴스 pool 고갈이면 ASG 이벤트와 배포 상태를 같이 봅니다."),
                hl("db connections && config show | grep pool",
                        "인스턴스 수는 늘지 않는데 connection만 saturated면 pool=5 regression입니다. CPU는 정상일 수 있습니다."),
                hl("deployment rollback 또는 config set max_pool_size 30 && systemctl restart app",
                        "증설 실패 시 rollback으로 known-good, pool fix로 capacity를 회복합니다. 무한 scale retry는 DB를 압박합니다.")));

        HINTS.put(33, h(
                hl("Monitoring 5xx rate && top -bn1",
                        "14:04 5xx 2→18%는 배포·pool·트래픽 중 하나입니다. CPU와 5xx를 같은 타임라인에 겹칩니다."),
                hl("db connections",
                        "HTTP 5xx 급증인데 CPU 정상이면 pool/DB timeout 쪽을 의심합니다. scale-up만 하면 비용만 늘 수 있습니다."),
                hl("config set max_pool_size 30 && systemctl restart app (또는 deployment rollback)",
                        "피크 5xx 연쇄는 pool 확장 또는 rollback입니다. 트래픽이 진짜 원인일 때만 scale-out을 추가합니다.")));

        HINTS.put(34, h(
                hl("db connections (web + worker tier)",
                        "웹·워커 모두 pool=5면 mesh 전체 slow/500입니다. tier별 connection count를 합산합니다."),
                hl("config show | grep max_pool",
                        "retry storm은 pool 고갈→timeout→retry로 증폭됩니다. max_pool_size가 전 tier 동일 regression인지 확인."),
                hl("config set max_pool_size 30 && systemctl restart app (각 tier)",
                        "전면 고갈은 모든 tier restart가 필요할 수 있습니다. 한 tier만 올리면 worker가 DB를 계속 잡아먹습니다.")));

        HINTS.put(35, h(
                hl("top && db connections",
                        "Redis down 가정 시 캐시 miss→DB 직격은 pool과 동일 엔진입니다. CPU보다 connection saturation을 봅니다."),
                hl("config show | grep -i pool",
                        "캐시 tier 복구 전 임시로 pool을 늘려 catalog latency를 줄입니다. 근본은 cache이지만 DB 보호가 우선."),
                hl("config set max_pool_size 30 && systemctl restart app",
                        "Redis fallback 장애는 pool misconfig와 겹치면 30초+ slow가 납니다. restart로 새 pool size를 반영합니다.")));

        HINTS.put(36, h(
                hl("kubectl get pods -o wide (또는 docker ps 노드별)",
                        "여러 AZ Pod 장애는 host port publish drift입니다. AZ-b만 timeout이면 해당 노드 PORTS를 집중."),
                hl("ss -lntp | grep 8080 (문제 노드)",
                        "노드별 listen 포트 diff로 drift를 찾습니다. 일부 AZ만 영향이면 네트워크 SG보다 publish가 원인일 때가 많습니다."),
                hl("docker remap app 8080:8080 && systemctl restart app",
                        "문제 노드만 remap합니다. 전 AZ rolling 전에 포트 표준을 맞춰 재발을 막습니다.")));

        HINTS.put(37, h(
                hl("network route-table (AZ-b worker subnet)",
                        "특정 AZ만 webhook 실패면 그 subnet NAT route regression입니다. AZ별 route diff가 핵심."),
                hl("check-nacl (AZ-b egress 443)",
                        "한 AZ NACL egress DENY면 multi-AZ에서도 AZ-b 배치만 500입니다. SG는 AZ를 구분하지 않지만 route/NACL은 subnet 단위."),
                hl("route add nat-gateway && nacl allow 443",
                        "AZ-b subnet에 NAT route+NACL egress 복구합니다. 다른 AZ를 건드리지 않아 blast radius가 작습니다.")));

        HINTS.put(38, h(
                hl("config show | grep -i api",
                        "큐 consumer가 staging API URL이면 적체처럼 보입니다. downstream 500이 ack 지연을 만듭니다."),
                hl("journalctl -u consumer -n 50 | grep -i http",
                        "consumer 로그에 staging host·500을 찾습니다. queue depth만 보면 worker scale이 잘못된 처방입니다."),
                hl("config set API_BASE_URL https://api.production.local && systemctl restart app",
                        "production URL+restart로 consumer를 맞춥니다. 메시지 purge 없이도 lag가 줄어야 정상입니다.")));

        HINTS.put(39, h(
                hl("deployment rollback? (최근 release 확인)",
                        "카나리 5분 후 502 급증은 배포 regression 1순위입니다. rollback 가능 여부를 먼저 확인합니다."),
                hl("db connections && top -bn1",
                        "배포가 pool·CPU를 동시에 망가뜨리면 connection saturated+502입니다. rollback vs pool fix를 데이터로 고릅니다."),
                hl("deployment rollback 또는 config set max_pool_size 30 && systemctl restart app",
                        "전체 오류율 증가는 known-good로 돌리거나 pool을 복구합니다. 두 트랙을 병행 hotfix는 혼란만 키웁니다.")));

        HINTS.put(40, h(
                hl("결제→정산 서비스 간 curl https://settlement.internal/health",
                        "마이크로서비스 mesh는 private tier HTTPS egress입니다. 서비스 간 curl로 hop을 한 단계씩 좁힙니다."),
                hl("network route-table && check-nacl (443 egress)",
                        "Private 간 호출도 NAT+NACL regression이면 결제만 실패할 수 있습니다. SG만 열었다고 끝이 아닙니다."),
                hl("route add nat-gateway && nacl allow 443",
                        "payment mesh egress 복구는 #17과 동일 패턴입니다. 정산만 영향이면 route/NACL이 settlement subnet에 있음.")));

        HINTS.put(41, h(
                hl("df -h → systemctl status nginx → systemctl status app",
                        "스토리지→nginx→app→LB unhealthy 연쇄는 df부터 timeline을 잡습니다. truncate 전 LB health도 기록."),
                hl("aws elbv2 describe-target-health",
                        "디스크 full로 app dead면 TG unhealthy→리전 전체 500처럼 보입니다. root cause는 storage입니다."),
                hl("truncate -s 0 /var/log/application.log && systemctl restart nginx && systemctl restart app",
                        "연쇄 복구 순서: 공간→nginx→app. LB는 health가 돌아오면 자동 recovery되는 경우가 많습니다.")));

        HINTS.put(42, h(
                hl("5xx dashboard vs CPU graph 분리",
                        "CPU 정상·DB connection 98%면 pool/DB가 원인입니다. scale CPU 알람에 끌려가지 않습니다."),
                hl("db connections",
                        "대규모 502는 connection wait queue입니다. RDS CPU가 낮아도 app pool이 고갈되면 5xx는 계속 납니다."),
                hl("config set max_pool_size 30 && systemctl restart app",
                        "pool 확장+restart가 1차 완화입니다. RDS limit에 닿았으면 app pool만 늘리면 안 되지만 시뮬은 pool fix.")));

        HINTS.put(43, h(
                hl("nc -zv db-server 3306 (여러 app tier)",
                        "다중 tier DB timeout 동시 발생은 RDS SG regression 또는 RDS 과부하입니다. reachability부터."),
                hl("check-sg (RDS + each EC2 SG)",
                        "배포가 SG를 rollback했을 수 있습니다. RDS inbound와 each app egress 3306을 checklist로."),
                hl("rds allow web-sg 3306 && sg allow 3306",
                        "RDS mesh 장애는 양방향 SG 복구가 표준입니다. tier별 restart는 SG deny가 남으면 무의미합니다.")));

        HINTS.put(44, h(
                hl("nslookup (해외 PoP) vs ec2 describe-instances",
                        "DNS DR 후 edge만 구 IP면 PoP별 NXDOMAIN입니다. geo DNS와 실제 IP를 대조합니다."),
                hl("curl-test from edge perspective",
                        "일부 edge만 실패면 partial DNS update입니다. describe-instances로 canonical Public IP를 확정."),
                hl("dns set cloudops.local <IP> && ec2 assign-public-ip",
                        "글로벌 DNS DR runbook: all PoP가 같은 A/alias를 가리키게 + EIP attach. 한 리전만 고치면 해외만 깨짐.")));

        HINTS.put(45, h(
                hl("iam list-attached-role-policies (CDN origin role)",
                        "CDN origin S3·IAM 연쇄 403은 origin role+bucket policy입니다. JS/CSS path가 같은 deny를 공유."),
                hl("s3 get-bucket-policy",
                        "CloudFront OAC/OAI principal이 bucket에 allow돼 있는지 확인합니다. API asset path도 같은 bucket이면 같이 403."),
                hl("iam attach-policy <s3-read> && s3 allow-role <origin-role-arn>",
                        "origin 403은 IAM+S3 쌍 수정입니다. CDN invalidate만으로는 화면 깨짐이 지속됩니다.")));

        HINTS.put(46, h(
                hl("network route-table (peering + shared VPC)",
                        "VPC Peering egress 차단은 peering route missing/wrong입니다. shared auth VPC path를 traceroute 개념으로."),
                hl("check-nacl (shared services subnet)",
                        "Peering route가 있어도 NACL deny면 auth unreachable입니다. peering은 SG가 아닌 route+NACL 이슈가 많음."),
                hl("route add nat-gateway (또는 peering route) && nacl allow 443",
                        "공유 서비스 reachable은 route+NACL 복구입니다. auth만 down이면 peering NACL regression을 의심.")));

        HINTS.put(47, h(
                hl("타임라인: 14:03 신고 → 14:04 5xx 28% 이벤트 순 조회",
                        "Production incident는 시간순 correlation입니다. deploy·config change·traffic을 같은 분 단위로."),
                hl("db connections && deployment status",
                        "CPU 정상+5xx spike면 pool vs deploy를 분리합니다. 14:04 직전 release가 있으면 rollback 후보."),
                hl("deployment rollback 또는 config set max_pool_size 30 && systemctl restart app",
                        "Incident #47 복구는 rollback 또는 pool+restart입니다. 타임라인 RCA 후 한 가지 primary fix를 선택.")));

        HINTS.put(48, h(
                hl("curl-test (특정 리전 edge) && curl localhost:8080",
                        "엣지·퍼블릭 AZ 장애는 외부 timeout·내부 OK 패턴입니다. 리전별 curl-test로 범위를 한정."),
                hl("check-sg && check-nacl && network route-table && ec2 describe-instances",
                        "다층 regression: SG·NACL·route·EIP를 VPC map과 함께 봅니다. AZ-specific route table diff."),
                hl("sg allow 80 && nacl allow 80 && route add igw && ec2 assign-public-ip",
                        "엣지 AZ 복구는 4-layer network fix입니다. 한 리전만 timeout이면 그 AZ public subnet만 집중.")));

        HINTS.put(49, h(
                hl("grep -i 'access denied' /var/log/* (다 tier)",
                        "Secrets rotation+다 tier 미재기동이면 identity plane 전면 500입니다. tier별 로그를 같은 timestamp로."),
                hl("config show db (각 app tier)",
                        "rotation runbook 위반: config는 새 password인데 process는 구 password. tier마다 printenv/config diff."),
                hl("config set db_password <new> && systemctl restart app (모든 tier)",
                        "인증 연쇄는 all tier restart입니다. login tier만 올리면 API token tier는 여전히 500.")));

        HINTS.put(50, h(
                hl("Monitoring dashboard + 터미널 병행 (14:05 bridge)",
                        "워룸 프로덕션 연쇄는 메트릭과 curl-test를 동시에 봅니다. blind restart는 on-call bridge에서 금지."),
                hl("curl-test && check-sg && check-nacl && network route-table (조사 후)",
                        "퍼블릭 경로+타임라인 압박: investigation checklist 완료 전 fix하지 않습니다. 4-layer 증상이면 네트워크 우선."),
                hl("sg allow 80 && nacl allow 80 && route add igw && ec2 assign-public-ip",
                        "대규모 war room 최종 복구는 엔진 #16급 4 fixes입니다. 부분 hotfix는 연쇄 장애를 prolong합니다.")));
    }

    private ScenarioHintLibrary() {
    }

    public static ScenarioHint[] forCatalog(int catalogId) {
        ScenarioHint[] hints = HINTS.get(catalogId);
        return hints != null ? hints : new ScenarioHint[0];
    }

    private static ScenarioHint[] h(ScenarioHint a, ScenarioHint b, ScenarioHint c) {
        return new ScenarioHint[] { a, b, c };
    }

    private static ScenarioHint hl(String action, String rationale) {
        return new ScenarioHint(action, rationale);
    }
}
