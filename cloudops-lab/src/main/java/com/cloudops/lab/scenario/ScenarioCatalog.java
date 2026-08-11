package com.cloudops.lab.scenario;

import com.cloudops.lab.model.Scenario;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 50 missions: Basic Troubleshooting (30) + Large-Scale Infrastructure (20).
 * {@code catalogId} is what players select; {@code engineId} drives simulation logic.
 */
public final class ScenarioCatalog {

    /** Learning path grouping for UI copy */
    public enum Track {
        BASIC("Basic Troubleshooting"),
        INFRA_SCALE("Large-Scale Infrastructure");

        private final String label;

        Track(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum Tier {
        BEGINNER("초급"),
        INTERMEDIATE("중급"),
        ADVANCED("고급"),
        INFRA_SCALE("대규모 인프라");

        private final String label;

        Tier(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** AWS-style learning track for dashboard preview */
    public enum Topic {
        NETWORK("네트워크"),
        COMPUTE("컴퓨팅"),
        STORAGE("스토리지"),
        SECURITY("보안");

        private final String label;

        Topic(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record Entry(
            int catalogId,
            Tier tier,
            int difficulty,
            int engineId,
            String code,
            String title,
            String severity,
            String description,
            String customerReport,
            String serviceName,
            String browserSymptom
    ) {
        public Scenario toScenario() {
            ScenarioHint[] hintDetails = ScenarioHintLibrary.forCatalog(catalogId);
            return new Scenario(catalogId, title, code, difficulty, severity, description,
                    customerReport, serviceName, browserSymptom, hintDetails, tier.name(), tier.label());
        }
    }

    private static final List<Entry> ENTRIES = List.of(
            // ── 초급 10 ──
            e(1, Tier.BEGINNER, 1, 19, "APP_RESTART", "앱 프로세스 중지 (단순 재기동)",
                    "MEDIUM", "Java 프로세스만 내려간 상태. systemd는 정상.",
                    "메인 화면이 502 Bad Gateway입니다.", "Production Web", "502"
                    ),
            e(2, Tier.BEGINNER, 1, 16, "NGINX_DOWN", "Nginx 서비스 중지",
                    "HIGH", "애플리케이션은 떠 있으나 리버스 프록시가 dead.",
                    "웹사이트 접속이 안 됩니다.", "Production Web", "502"
                    ),
            e(3, Tier.BEGINNER, 2, 17, "SG_HTTP_ONLY", "Security Group — HTTP(80)만 차단",
                    "HIGH", "단일 SG 규칙 누락. NACL·라우트·Public IP는 정상.",
                    "외부에서 사이트가 타임아웃됩니다.", "Production Web", "connection_timeout"
                    ),
            e(4, Tier.BEGINNER, 2, 18, "SG_HTTPS", "Security Group — HTTPS(443) 차단",
                    "HIGH", "TLS는 443, SG에 443이 없음.",
                    "HTTPS 접속 시 연결 실패.", "Production Web", "503"
                    ),
            e(5, Tier.BEGINNER, 2, 20, "DISK_LOG_TRIM", "디스크 full — 로그 truncate 후 앱 재기동",
                    "HIGH", "/var/log/application.log가 디스크를 가득 채움.",
                    "API가 500을 반환합니다.", "Production Web", "500"
                    ),
            e(6, Tier.BEGINNER, 2, 5, "ENV_STAGING", "잘못된 API URL (staging)",
                    "MEDIUM", "설정 파일은 staging URL, 재기동 전까지 프로세스 env 미반영.",
                    "외부 API 연동이 실패합니다.", "Production Web", "500"
                    ),
            e(7, Tier.BEGINNER, 2, 9, "NGINX_UPSTREAM", "Nginx upstream 포트 불일치",
                    "HIGH", "proxy_pass가 8081, 앱은 8080.",
                    "502 Bad Gateway", "Production Web", "502"
                    ),
            e(8, Tier.BEGINNER, 2, 14, "DOCKER_PORT", "Docker 호스트 포트 매핑 오류",
                    "HIGH", "컨테이너는 8081→8080으로 publish 됨.",
                    "컨테이너 running인데 웹 접속 불가", "Container Host", "connection_timeout"
                    ),
            e(9, Tier.BEGINNER, 2, 2, "APP_SYSTEMD_FAILED", "앱 crash + systemd failed",
                    "HIGH", "unit failed 상태라 restart가 거부됨.",
                    "502 Bad Gateway", "Production Web", "502"
                    ),
            e(10, Tier.BEGINNER, 2, 3, "DISK_FULL_STACK", "디스크 100% + nginx/app 중단",
                    "CRITICAL", "로그로 디스크 full → nginx·app 연쇄 중단.",
                    "사이트 전면 500", "Production Web", "500"
                    ),

            // ── 중급 10 ──
            e(11, Tier.INTERMEDIATE, 3, 4, "CPU_POOL", "CPU 과부하 + DB connection pool 부족",
                    "HIGH", "pool=5로 retry storm → CPU 98%.",
                    "페이지 로딩이 매우 느립니다.", "Production Web", "slow"
                    ),
            e(12, Tier.INTERMEDIATE, 3, 6, "RDS_APP_SG", "RDS SG + 앱 SG egress 3306",
                    "HIGH", "RDS와 EC2 양쪽 SG 모두 수정 필요.",
                    "주문 API 500", "Production Web", "500"
                    ),
            e(13, Tier.INTERMEDIATE, 3, 7, "DB_PASSWORD", "DB 비밀번호 + 앱 reload",
                    "HIGH", "Secrets rotation 후 앱이 구 비밀번호 사용.",
                    "대시보드 데이터 로드 실패", "Production Web", "500"
                    ),
            e(14, Tier.INTERMEDIATE, 3, 8, "DNS_PUBLIC_IP", "DNS A레코드 + EC2 Public IP",
                    "HIGH", "DNS가 구 IP, 인스턴스는 Public IP 없음.",
                    "cloudops.local 접속 불가", "Route53 / DNS", "dns_nxdomain"
                    ),
            e(15, Tier.INTERMEDIATE, 3, 10, "ALB_NGINX", "ALB health path + nginx upstream",
                    "HIGH", "Target unhealthy + upstream 8081.",
                    "503 Service Unavailable", "Production Web", "503"
                    ),
            e(16, Tier.INTERMEDIATE, 3, 1, "NET_FOUR_LAYER", "퍼블릭 HTTP 4겹 장애 (SG·NACL·RT·EIP)",
                    "CRITICAL", "외부 HTTP 경로 전 구간 점검 필요.",
                    "웹사이트 접속 타임아웃", "Production Web", "connection_timeout"
                    ),
            e(17, Tier.INTERMEDIATE, 3, 13, "NAT_NACL_EGRESS", "Private NAT + NACL HTTPS egress",
                    "HIGH", "NAT 라우트 없음 + NACL 443 DENY.",
                    "외부 API·패키지 설치 실패", "Private App", "500"
                    ),
            e(18, Tier.INTERMEDIATE, 3, 11, "IAM_S3", "IAM 정책 + S3 버킷 정책",
                    "MEDIUM", "Role에 정책 없음 + bucket deny.",
                    "파일 다운로드 500", "Production Web", "500"
                    ),
            e(19, Tier.INTERMEDIATE, 3, 12, "S3_IAM", "S3 버킷 정책 + IAM (크로스 체크)",
                    "MEDIUM", "버킷 정책과 role 모두 수정 필요.",
                    "정적 파일 403", "S3 Assets", "403"
                    ),
            e(20, Tier.INTERMEDIATE, 3, 15, "DEPLOY_POOL_CPU", "배포 후 pool 고갈 + CPU",
                    "CRITICAL", "잘못된 pool 설정 + CPU spike.",
                    "502 + DB timeout", "Production Stack", "502"
                    ),

            // ── 고급 10 (실무 빈도 높은 복합/장애) ──
            e(21, Tier.ADVANCED, 4, 1, "ADV_NET_EDGE", "[고급] 엣지 HTTP 전 구간 장애",
                    "CRITICAL", "침투 테스트 전 공개 경로 전면 차단.",
                    "전 세계 사용자 접속 불가", "Global Web", "connection_timeout"
                    ),
            e(22, Tier.ADVANCED, 4, 13, "ADV_EGRESS", "[고급] 프라이빗 서브넷 아웃바운드 전면",
                    "CRITICAL", "배치·결제 webhook 모두 실패.",
                    "배치 잡 대량 실패", "Private Workers", "500"
                    ),
            e(23, Tier.ADVANCED, 4, 6, "ADV_DB_CUTOFF", "[고급] 프로덕션 DB 연결 두절",
                    "CRITICAL", "Black Friday DB SG regression.",
                    "주문·결제 전면 장애", "Production Web", "500"
                    ),
            e(24, Tier.ADVANCED, 4, 10, "ADV_ALB_CUTOVER", "[고급] 블루/그린 ALB cutover 실패",
                    "CRITICAL", "새 TG unhealthy + nginx misconfig.",
                    "503 지속", "Production Web", "503"
                    ),
            e(25, Tier.ADVANCED, 4, 8, "ADV_DNS_FAILOVER", "[고급] DNS 장애 조치 후 IP 불일치",
                    "CRITICAL", "Failover 후에도 구 IP + EIP 미연결.",
                    "DNS는 되나 연결 timeout", "Route53", "dns_nxdomain"
                    ),
            e(26, Tier.ADVANCED, 5, 15, "ADV_PEAK_TRAFFIC", "[고급] 피크 트래픽 pool+CPU",
                    "CRITICAL", "Auto scale 한계 + pool misconfig.",
                    "502 폭증", "Production Stack", "502"
                    ),
            e(27, Tier.ADVANCED, 5, 11, "ADV_S3_ASSETS", "[고급] 정적 자산 S3 전면 Deny",
                    "HIGH", "CDN origin 403 연쇄.",
                    "이미지·JS 전부 403", "Static CDN", "500"
                    ),
            e(28, Tier.ADVANCED, 5, 14, "ADV_K8S_NODE", "[고급] K8s 노드 Docker publish 장애",
                    "HIGH", "DaemonSet 포트 drift.",
                    "일부 노드만 timeout", "K8s Node", "connection_timeout"
                    ),
            e(29, Tier.ADVANCED, 5, 7, "ADV_SECRETS_ROTATION", "[고급] Secrets rotation DB 인증",
                    "CRITICAL", "Rotation 후 앱 미재기동.",
                    "인증 API 전면 500", "Production Web", "500"
                    ),
            e(30, Tier.ADVANCED, 5, 1, "ADV_WAR_ROOM", "[고급] 워룸 — 퍼블릭 경로 + 운영 압박",
                    "CRITICAL", "동일 4겹 네트워크, 시간 압박 시나리오.",
                    "CEO 대시보드 접속 불가", "Executive Portal", "connection_timeout"
                    ),

            // ── 대규모 인프라 20 (Level 3·4 — 분산·프로덕션 장애) ──
            e(31, Tier.INFRA_SCALE, 4, 10, "INF_LB_PARTIAL", "LB 뒤 일부 서버만 장애",
                    "CRITICAL", "Target group 3대 중 1대 unhealthy, nginx upstream drift.",
                    "쇼핑몰 결제만 간헐적 503", "Shop ALB Stack", "503"
                    ),
            e(32, Tier.INFRA_SCALE, 4, 15, "INF_ASG_FAIL", "Auto Scaling 증설 실패 + pool",
                    "CRITICAL", "스케일 아웃은 실패, 남은 인스턴스 pool 고갈.",
                    "피크 시간 장바구니 타임아웃", "E-commerce ASG", "502"
                    ),
            e(33, Tier.INFRA_SCALE, 4, 15, "INF_TRAFFIC_SPIKE", "트래픽 급증 — 5xx 연쇄",
                    "CRITICAL", "HTTP 5xx 급증, CPU·pool 동시 포화.",
                    "14:04 5xx 2%→18%", "Peak Traffic", "502"
                    ),
            e(34, Tier.INFRA_SCALE, 4, 4, "INF_POOL_EXHAUST", "DB Connection Pool 전면 고갈",
                    "CRITICAL", "웹·워커 tier 모두 pool=5, retry storm.",
                    "API 전 구간 slow/500", "Order Service Mesh", "500"
                    ),
            e(35, Tier.INFRA_SCALE, 4, 4, "INF_REDIS_FALLBACK", "Redis 장애 → DB 직격",
                    "HIGH", "캐시 miss 폭증으로 DB connection 급증(동일 pool 엔진).",
                    "상품 목록 로딩 30초+", "Catalog Service", "slow"
                    ),
            e(36, Tier.INFRA_SCALE, 4, 14, "INF_K8S_PODS", "Kubernetes Pod 대량 장애",
                    "CRITICAL", "여러 노드에서 host port publish drift.",
                    "일부 AZ만 timeout", "K8s Prod", "connection_timeout"
                    ),
            e(37, Tier.INFRA_SCALE, 4, 13, "INF_AZ_EGRESS", "특정 AZ 아웃바운드·NAT 장애",
                    "CRITICAL", "한 AZ worker subnet NAT·NACL regression.",
                    "AZ-b 배치만 webhook 실패", "Multi-AZ Workers", "500"
                    ),
            e(38, Tier.INFRA_SCALE, 4, 5, "INF_QUEUE_LAG", "메시지 큐 적체 (downstream API)",
                    "HIGH", "Consumer가 staging API URL로 호출 — 적체 시뮬레이션.",
                    "주문 상태 갱신 10분 지연", "Order Queue", "500"
                    ),
            e(39, Tier.INFRA_SCALE, 4, 15, "INF_DEPLOY_REGRESSION", "배포 후 전체 오류율 증가",
                    "CRITICAL", "카나리 배포 후 pool·CPU regression.",
                    "배포 5분 후 502 급증", "Release Pipeline", "502"
                    ),
            e(40, Tier.INFRA_SCALE, 4, 17, "INF_MS_EGRESS", "마이크로서비스 간 네트워크 단절",
                    "CRITICAL", "Private tier 간 HTTPS egress·NAT 복합.",
                    "결제→정산 서비스만 실패", "Payment Mesh", "500"
                    ),
            e(41, Tier.INFRA_SCALE, 5, 3, "INF_CASCADE_DISK", "연쇄 장애 — 스토리지→웹 전면",
                    "CRITICAL", "로그 disk full → nginx·app·LB unhealthy 연쇄.",
                    "전체 리전 사용자 500", "Core Web Tier", "500"
                    ),
            e(42, Tier.INFRA_SCALE, 5, 4, "INF_CPU_5XX", "대규모 5xx — CPU 정상·DB 98%",
                    "CRITICAL", "모니터링: CPU 정상, DB connection 98%.",
                    "14:06 DB Connection 98%", "Production Incident", "502"
                    ),
            e(43, Tier.INFRA_SCALE, 5, 6, "INF_RDS_MESH", "RDS 과부하 + SG regression",
                    "CRITICAL", "다중 앱 tier에서 DB timeout 동시 발생.",
                    "14:03 사용자 신고 급증", "RDS Primary", "500"
                    ),
            e(44, Tier.INFRA_SCALE, 5, 8, "INF_DNS_DR", "DNS DR·Public IP 불일치",
                    "CRITICAL", "Failover 후 일부 edge만 구 IP.",
                    "해외 PoP만 NXDOMAIN", "Global DNS", "dns_nxdomain"
                    ),
            e(45, Tier.INFRA_SCALE, 5, 11, "INF_CDN_ORIGIN", "CDN origin S3·IAM 연쇄 403",
                    "CRITICAL", "정적·API asset path 전면 403.",
                    "JS/CSS 전부 403 → 화면 깨짐", "CDN Origin", "500"
                    ),
            e(46, Tier.INFRA_SCALE, 5, 13, "INF_VPC_PEER", "VPC Peering egress 전면 차단",
                    "CRITICAL", "Shared services VPC 경로·NACL regression.",
                    "공유 auth 서비스 unreachable", "VPC Peering", "500"
                    ),
            e(47, Tier.INFRA_SCALE, 5, 20, "INF_TIMELINE_5XX", "Production Incident — 타임라인 5xx",
                    "CRITICAL", "14:03 신고 → 14:04 5xx 28%, CPU 정상.",
                    "현재 서비스 장애 원인을 찾아 복구하십시오.", "Incident #47", "502"
                    ),
            e(48, Tier.INFRA_SCALE, 5, 1, "INF_EDGE_AZ", "엣지·퍼블릭 경로 AZ 장애",
                    "CRITICAL", "외부 HTTP 4겹 중 다층 regression.",
                    "특정 리전만 connection timeout", "Edge POP", "connection_timeout"
                    ),
            e(49, Tier.INFRA_SCALE, 5, 7, "INF_AUTH_CASCADE", "Secrets rotation + 인증 연쇄",
                    "CRITICAL", "Rotation 후 다 tier 앱 미재기동.",
                    "로그인·API 토큰 전면 500", "Identity Plane", "500"
                    ),
            e(50, Tier.INFRA_SCALE, 5, 1, "INF_WAR_PROD", "워룸 — 대규모 프로덕션 연쇄",
                    "CRITICAL", "퍼블릭 경로 + 운영 타임라인 압박 (엔진 #16급).",
                    "14:05 On-call bridge open", "Production War Room", "connection_timeout"
                    )
    );

    private static final Map<Integer, Entry> BY_ID = new LinkedHashMap<>();

    static {
        for (Entry entry : ENTRIES) {
            BY_ID.put(entry.catalogId(), entry);
        }
    }

    private ScenarioCatalog() {
    }

    private static Entry e(int catalogId, Tier tier, int difficulty, int engineId, String code,
                           String title, String severity, String desc, String customer, String service,
                           String browser) {
        return new Entry(catalogId, tier, difficulty, engineId, code, title, severity, desc,
                customer, service, browser);
    }

    public static List<Entry> all() {
        return ENTRIES;
    }

    public static Optional<Entry> find(int catalogId) {
        return Optional.ofNullable(BY_ID.get(catalogId));
    }

    public static int engineId(int catalogId) {
        return find(catalogId).map(Entry::engineId).orElse(catalogId);
    }

    public static List<Entry> byTier(Tier tier) {
        return ENTRIES.stream().filter(e -> e.tier() == tier).toList();
    }

    public static Track track(int catalogId) {
        return find(catalogId).map(e -> e.tier() == Tier.INFRA_SCALE ? Track.INFRA_SCALE : Track.BASIC)
                .orElse(Track.BASIC);
    }

    public static List<Entry> byTrack(Track track) {
        return ENTRIES.stream().filter(e -> track(e.catalogId()) == track).toList();
    }

    public static int basicTroubleshootingCount() {
        return (int) ENTRIES.stream().filter(e -> e.tier() != Tier.INFRA_SCALE).count();
    }

    public static int infraScaleCount() {
        return byTier(Tier.INFRA_SCALE).size();
    }

    public static int totalCount() {
        return ENTRIES.size();
    }

    private static final Map<Integer, String> FIX_HINTS = Map.ofEntries(
            Map.entry(1, "systemctl restart app"),
            Map.entry(2, "systemctl restart nginx"),
            Map.entry(3, "sg allow 80"),
            Map.entry(4, "sg allow 443"),
            Map.entry(5, "truncate -s 0 /var/log/application.log → systemctl restart app"),
            Map.entry(6, "config set API_BASE_URL https://api.production.local → systemctl restart app"),
            Map.entry(7, "nginx set upstream localhost:8080 → systemctl restart nginx"),
            Map.entry(8, "docker remap app 8080:8080 → systemctl restart app"),
            Map.entry(9, "systemctl reset-failed app → systemctl restart app"),
            Map.entry(10, "truncate … → systemctl restart nginx → systemctl restart app"),
            Map.entry(11, "config set max_pool_size 30 → systemctl restart app"),
            Map.entry(12, "rds allow web-sg 3306 → sg allow 3306"),
            Map.entry(13, "config set db_password … → systemctl restart app"),
            Map.entry(14, "dns set cloudops.local <IP> → ec2 assign-public-ip"),
            Map.entry(15, "nginx upstream → restart nginx → alb set-health-path /health"),
            Map.entry(16, "sg → nacl → route igw → ec2 assign-public-ip"),
            Map.entry(17, "route add nat-gateway → nacl allow 443"),
            Map.entry(18, "iam attach-policy → s3 allow-role"),
            Map.entry(19, "iam attach-policy → s3 allow-role"),
            Map.entry(20, "config max_pool_size 30 → restart app (or deployment rollback)"),
            Map.entry(21, "동일 #16 (4겹 네트워크)"),
            Map.entry(22, "동일 #17 (NAT+NACL)"),
            Map.entry(23, "동일 #12 (RDS+SG)"),
            Map.entry(24, "동일 #15 (ALB+nginx)"),
            Map.entry(25, "동일 #14 (DNS+Public IP)"),
            Map.entry(26, "동일 #20 (pool+CPU)"),
            Map.entry(27, "동일 #18 (IAM+S3)"),
            Map.entry(28, "동일 #8 (Docker)"),
            Map.entry(29, "동일 #13 (DB password)"),
            Map.entry(30, "동일 #16 (4겹 네트워크)"),
            Map.entry(31, "동일 #15 (ALB+nginx)"),
            Map.entry(32, "동일 #20 (pool/rollback)"),
            Map.entry(33, "동일 #20 (pool/rollback)"),
            Map.entry(34, "동일 #11 (max_pool_size 30 → restart app)"),
            Map.entry(35, "동일 #11 (pool)"),
            Map.entry(36, "동일 #8 (Docker remap)"),
            Map.entry(37, "동일 #17 (NAT+NACL)"),
            Map.entry(38, "동일 #6 (API URL + restart)"),
            Map.entry(39, "동일 #20 (rollback 또는 pool)"),
            Map.entry(40, "동일 #17 (NAT+NACL)"),
            Map.entry(41, "동일 #10 (disk → nginx → app)"),
            Map.entry(42, "동일 #11 (pool)"),
            Map.entry(43, "동일 #12 (RDS+SG)"),
            Map.entry(44, "동일 #14 (DNS+Public IP)"),
            Map.entry(45, "동일 #18 (IAM+S3)"),
            Map.entry(46, "동일 #17 (NAT+NACL)"),
            Map.entry(47, "동일 #20 (rollback 또는 pool+restart)"),
            Map.entry(48, "동일 #16 (4겹 네트워크)"),
            Map.entry(49, "동일 #13 (DB password)"),
            Map.entry(50, "동일 #16 (4겹 네트워크)")
    );

    public static String fixHint(int catalogId) {
        return FIX_HINTS.get(catalogId);
    }

    private static final Map<Integer, Topic> TOPIC_BY_ID = Map.ofEntries(
            Map.entry(1, Topic.COMPUTE), Map.entry(2, Topic.COMPUTE), Map.entry(3, Topic.SECURITY),
            Map.entry(4, Topic.SECURITY), Map.entry(5, Topic.STORAGE), Map.entry(6, Topic.COMPUTE),
            Map.entry(7, Topic.NETWORK), Map.entry(8, Topic.COMPUTE), Map.entry(9, Topic.COMPUTE),
            Map.entry(10, Topic.STORAGE), Map.entry(11, Topic.COMPUTE), Map.entry(12, Topic.STORAGE),
            Map.entry(13, Topic.SECURITY), Map.entry(14, Topic.NETWORK), Map.entry(15, Topic.NETWORK),
            Map.entry(16, Topic.NETWORK), Map.entry(17, Topic.NETWORK), Map.entry(18, Topic.SECURITY),
            Map.entry(19, Topic.STORAGE), Map.entry(20, Topic.COMPUTE), Map.entry(21, Topic.NETWORK),
            Map.entry(22, Topic.NETWORK), Map.entry(23, Topic.NETWORK), Map.entry(24, Topic.NETWORK),
            Map.entry(25, Topic.NETWORK), Map.entry(26, Topic.STORAGE), Map.entry(27, Topic.STORAGE),
            Map.entry(28, Topic.COMPUTE), Map.entry(29, Topic.SECURITY), Map.entry(30, Topic.SECURITY),
            Map.entry(31, Topic.NETWORK), Map.entry(32, Topic.COMPUTE), Map.entry(33, Topic.COMPUTE),
            Map.entry(34, Topic.STORAGE), Map.entry(35, Topic.STORAGE), Map.entry(36, Topic.COMPUTE),
            Map.entry(37, Topic.NETWORK), Map.entry(38, Topic.COMPUTE), Map.entry(39, Topic.COMPUTE),
            Map.entry(40, Topic.NETWORK), Map.entry(41, Topic.STORAGE), Map.entry(42, Topic.COMPUTE),
            Map.entry(43, Topic.STORAGE), Map.entry(44, Topic.NETWORK), Map.entry(45, Topic.STORAGE),
            Map.entry(46, Topic.NETWORK), Map.entry(47, Topic.COMPUTE), Map.entry(48, Topic.NETWORK),
            Map.entry(49, Topic.SECURITY), Map.entry(50, Topic.NETWORK)
    );

    public static Topic topic(int catalogId) {
        return TOPIC_BY_ID.getOrDefault(catalogId, Topic.COMPUTE);
    }

    public static List<Entry> byTopic(Topic topic) {
        return ENTRIES.stream().filter(e -> topic(e.catalogId()) == topic).toList();
    }

    public static Map<Topic, Integer> countByTopic() {
        Map<Topic, Integer> counts = new LinkedHashMap<>();
        for (Topic t : Topic.values()) {
            counts.put(t, (int) ENTRIES.stream().filter(e -> topic(e.catalogId()) == t).count());
        }
        return counts;
    }
}
