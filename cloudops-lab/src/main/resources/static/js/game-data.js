/**
 * Scenario-specific static log lines and command playbook (simulator whitelist only).
 */
const CloudOpsGameData = (function () {
  const LOGS = {
    1: [
      "2026-08-07 14:00:01 INFO  Nginx listening on 0.0.0.0:80",
      "2026-08-07 14:00:02 INFO  Health check OK on 127.0.0.1:8080",
      "2026-08-07 14:01:44 WARN  No external HTTP requests recorded in access log",
      "2026-08-07 14:02:10 INFO  Local curl checks succeeding from localhost",
    ],
    2: [
      "2026-08-07 14:03:05 ERROR upstream prematurely closed connection",
      "2026-08-07 14:03:06 ERROR Application process terminated unexpectedly.",
      "2026-08-07 14:03:07 WARN  Nginx proxy to 127.0.0.1:8080 failed",
    ],
    default: [
      "2026-08-07 14:03:11 ERROR Request processing failed",
      "2026-08-07 14:03:12 WARN  Retrying downstream dependency",
      "2026-08-07 14:03:17 ERROR Request failed /api/orders",
    ],
  };

  /** Catalog id → simulation engine profile */
  const CATALOG_ENGINE = {
    1: 19, 2: 16, 3: 17, 4: 18, 5: 20, 6: 5, 7: 9, 8: 14, 9: 2, 10: 3,
    11: 4, 12: 6, 13: 7, 14: 8, 15: 10, 16: 1, 17: 13, 18: 11, 19: 12, 20: 15,
    21: 1, 22: 13, 23: 6, 24: 10, 25: 8, 26: 15, 27: 11, 28: 14, 29: 7, 30: 1,
  };

  /** Per-engine investigate + fix */
  const ENGINE_PLAYBOOK = {
    1: {
      investigate: [
        "curl-test",
        "check-sg",
        "check-nacl",
        "check-route-table",
      ],
      fix: "sg allow 80 → nacl allow 80 → route add igw-public → ec2 assign-public-ip",
    },
    2: {
      investigate: ["systemctl status app", "ps aux", "curl localhost"],
      fix: "systemctl reset-failed app → systemctl restart app",
    },
    3: {
      investigate: ["df -h", "du -sh /var/log", "systemctl status nginx"],
      fix: "truncate -s 0 /var/log/application.log → systemctl restart nginx → systemctl restart app",
    },
    4: {
      investigate: ["top", "config show datasource"],
      fix: "config set max_pool_size 30 → systemctl restart app",
    },
    5: {
      investigate: ["printenv", "config show", "tail -n 50 /var/log/application.log"],
      fix: "config set API_BASE_URL https://api.production.local → systemctl restart app",
    },
    6: {
      investigate: ["nc -zv db-server 3306", "check-sg", "tail -n 50 /var/log/application.log"],
      fix: "rds allow web-sg 3306 → sg allow 3306",
    },
    7: {
      investigate: ["config show db", "mysql-connect-test", "systemctl status app"],
      fix: "config set db_password <value> → systemctl restart app",
    },
    8: {
      investigate: ["nslookup cloudops.local", "aws ec2 describe-instances", "curl-test"],
      fix: "dns set cloudops.local <IP> → ec2 assign-public-ip",
    },
    9: {
      investigate: [
        "cat /etc/nginx/sites-enabled/app.conf",
        "tail /var/log/nginx/error.log",
        "ss -lntp",
      ],
      fix: "nginx set upstream localhost:8080 → systemctl restart nginx",
    },
    10: {
      investigate: [
        "aws elbv2 describe-target-health",
        "curl http://localhost/health",
        "cat /etc/nginx/sites-enabled/app.conf",
      ],
      fix: "nginx set upstream localhost:8080 → systemctl restart nginx → alb set-health-path /health",
    },
    11: {
      investigate: [
        "aws iam list-attached-role-policies",
        "aws s3api get-bucket-policy",
        "tail -n 50 /var/log/application.log",
      ],
      fix: "iam attach-policy S3ReadOnly → s3 allow-role app-role",
    },
    12: {
      investigate: ["aws s3api get-bucket-policy", "aws iam list-attached-role-policies"],
      fix: "iam attach-policy S3ReadOnly → s3 allow-role app-role",
    },
    13: {
      investigate: ["network route-table", "check-nacl", "curl external-api"],
      fix: "route add 0.0.0.0/0 nat-gateway → nacl allow 443",
    },
    14: {
      investigate: ["docker ps", "ss -lntp", "systemctl status app"],
      fix: "docker remap app 8080:8080 → systemctl restart app",
    },
    15: {
      investigate: ["db connections", "top", "tail -n 50 /var/log/application.log"],
      fix: "config set max_pool_size 30 → systemctl restart app  (또는 deployment rollback)",
    },
    16: {
      investigate: ["systemctl status nginx", "curl localhost"],
      fix: "systemctl restart nginx",
    },
    17: {
      investigate: ["curl-test", "check-sg"],
      fix: "sg allow 80",
    },
    18: {
      investigate: ["curl-test", "check-sg"],
      fix: "sg allow 443",
    },
    19: {
      investigate: ["systemctl status app", "curl localhost"],
      fix: "systemctl restart app",
    },
    20: {
      investigate: ["df -h", "tail -n 50 /var/log/application.log"],
      fix: "truncate -s 0 /var/log/application.log → systemctl restart app",
    },
  };

  const TAB_COMPLETIONS = [
    "help",
    "clear",
    "whoami",
    "hostname",
    "ping",
    "curl",
    "curl http://cloudops.local/",
    "curl http://localhost/health",
    "ps",
    "top",
    "df -h",
    "du -sh /var/log",
    "ss -lntp",
    "netstat -lntp",
    "systemctl status app",
    "systemctl status nginx",
    "systemctl restart app",
    "tail -n 50 /var/log/application.log",
    "tail /var/log/nginx/error.log",
    "cat /opt/app/application.properties",
    "cat /etc/nginx/sites-enabled/app.conf",
    "ls -lh /var/log/",
    "printenv",
    "nslookup cloudops.local",
    "dig cloudops.local",
    "nc -zv db-server 3306",
    "traceroute",
    "truncate -s 0 /var/log/application.log",
    "mysql-connect-test",
    "aws ec2 describe-instances",
    "aws ec2 describe-security-groups",
    "aws rds describe-db-instances",
    "aws elbv2 describe-target-health",
    "describe-target-health",
    "aws sts get-caller-identity",
    "aws iam list-attached-role-policies",
    "aws s3 ls",
    "aws s3api get-bucket-policy",
    "sg allow 80",
    "rds allow web-sg 3306",
    "dns set cloudops.local",
    "config show",
    "config show db",
    "config set API_BASE_URL https://api.production.local",
    "config set db_password",
    "config set max_pool_size 30",
    "nginx set upstream localhost:8080",
    "alb set-health-path /health",
    "iam attach-policy S3ReadOnly",
    "s3 allow-role app-role",
    "route add 0.0.0.0/0 nat-gateway",
    "network route-table",
    "network nat-status",
    "docker ps",
    "docker remap app 8080:8080",
    "deployment rollback",
    "db connections",
  ];

  function logsForScenario(id) {
    return LOGS[id] || LOGS.default;
  }

  function playbookForScenario(catalogId) {
    const engine = CATALOG_ENGINE[catalogId];
    return engine ? ENGINE_PLAYBOOK[engine] || null : null;
  }

  return { logsForScenario, TAB_COMPLETIONS, ENGINE_PLAYBOOK, CATALOG_ENGINE, playbookForScenario };
})();
