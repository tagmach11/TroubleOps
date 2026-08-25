<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8"/>
    <meta http-equiv="Cache-Control" content="no-cache, no-store, must-revalidate"/>
    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
    <%@ include file="/WEB-INF/views/includes/asset-version.jspf" %>
    <title>INCIDENT #<fmt:formatNumber value="${scenario.id}" minIntegerDigits="3" pattern="000"/> · TroubleOps</title>
    <link href="https://fonts.googleapis.com/css2?family=IBM+Plex+Mono:wght@400;500&family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/cloudops.css?v=${assetVer}"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/game.css?v=${assetVer}"/>
    <script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.1/dist/chart.umd.min.js"></script>
</head>
<body class="game-body" data-scenario-id="${scenario.id}" data-session-id="${sessionId}"
      data-browser-symptom="${scenario.browserSymptom}" data-initial-score="${initialScore}">

<div class="ops-shell">
    <header class="ops-header">
        <div class="ops-brand">
            <a href="${pageContext.request.contextPath}/dashboard" class="brand-link" title="TroubleOps">
                <%@ include file="/WEB-INF/views/includes/brand-wordmark.jspf" %>
            </a>
            <span class="sep">|</span>
            <span class="incident-id">INCIDENT #<fmt:formatNumber value="${scenario.id}" minIntegerDigits="3" pattern="000"/></span>
        </div>
        <div class="ops-status-row">
            <span class="ops-chip"><span class="label">Severity</span> <strong class="sev-${scenario.severity}"><c:out value="${scenario.severity}"/></strong></span>
            <span class="ops-chip"><span class="label">Service</span> <strong><c:out value="${scenario.serviceName}"/></strong></span>
            <span class="ops-chip"><span class="label">Timer</span> <strong id="game-timer" class="mono">00:00</strong></span>
            <span class="ops-chip"><span class="label">Score</span> <strong id="game-score" class="mono">${initialScore}</strong></span>
            <span class="ops-chip"><span class="label">Status</span> <strong id="service-status" class="status-bad">DEGRADED</strong></span>
        </div>
    </header>
    <div class="ops-subnav">
        <span>Service:</span> <strong><c:out value="${scenario.serviceName}"/></strong>
        <span class="sep">·</span>
        <span>Region:</span> <strong>ap-northeast-2</strong>
        <span class="sep">·</span>
        <span>Account:</span> <strong>1234-5678-9012</strong>
    </div>

    <div class="ops-workspace">
    <div class="ops-body">
        <aside class="ops-sidebar">
            <nav class="sidebar-nav" id="sidebar-nav">
                <button type="button" class="nav-item active" data-panel="incident">Incident</button>
                <button type="button" class="nav-item" data-panel="architecture">VPC &amp; Network</button>
                <button type="button" class="nav-item" data-panel="monitoring">CloudWatch</button>
                <button type="button" class="nav-item" data-panel="logs">Logs</button>
                <button type="button" class="nav-item" data-panel="browser">Browser</button>
                <button type="button" class="nav-item" data-panel="aws">AWS Console</button>
                <button type="button" class="nav-item" data-panel="hint">HINT</button>
                <button type="button" class="nav-item" data-panel="help">COMMAND HELP</button>
            </nav>
        </aside>

        <section class="ops-main">
            <div class="panel active" id="panel-incident">
                <div class="incident-alert glass-panel" id="incident-alert">
                    <div class="alert-head">
                        <span class="pulse-dot" id="incident-pulse-dot"></span>
                        <h2 id="incident-alert-title">Active Incident</h2>
                        <span class="badge badge-high" id="incident-severity-badge"><c:out value="${scenario.severity}"/></span>
                        <span class="badge badge-resolved hidden" id="incident-resolved-badge">RESOLVED</span>
                    </div>
                    <div class="incident-pager-banner" id="incident-pager-banner">
                        <span class="pager-icon" aria-hidden="true">⏰</span>
                        <span id="incident-alarm-summary">Checking alarms…</span>
                        <button type="button" class="incident-cw-jump" id="incident-cloudwatch-jump">View in CloudWatch</button>
                    </div>
                    <div class="incident-verify-banner hidden" id="incident-verify-banner">
                        <span class="verify-icon" aria-hidden="true">⚠</span>
                        <span id="incident-verify-text">이전 변경을 검증한 뒤 다음 수정을 적용하세요.</span>
                    </div>
                    <div class="recent-changes-panel" id="recent-changes-panel" hidden>
                        <h3 class="recent-changes-title">Recent changes</h3>
                        <ul class="recent-changes-list" id="recent-changes-list"></ul>
                    </div>
                    <div class="evidence-panel" id="evidence-panel" hidden>
                        <h3 class="evidence-title">Evidence layers</h3>
                        <p class="evidence-summary" id="evidence-summary"></p>
                        <p class="evidence-wrong-layer hidden" id="evidence-wrong-layer"></p>
                    </div>
                    <details class="decision-log-panel" id="decision-log-panel" open>
                        <summary class="decision-log-summary">Decision log <span class="muted" id="decision-log-count"></span></summary>
                        <ul class="decision-log-list" id="decision-log-list">
                            <li class="muted">Commands and checks will appear here…</li>
                        </ul>
                    </details>
                    <div class="hypothesis-panel" id="hypothesis-panel" hidden>
                        <h3 class="hypothesis-title">Hypotheses <span class="muted" id="hypothesis-focus-label"></span></h3>
                        <div class="hypothesis-grid" id="hypothesis-grid"></div>
                    </div>
                    <dl class="incident-dl">
                        <dt>Scenario</dt><dd><c:out value="${scenario.title}"/></dd>
                        <dt>Started</dt><dd id="incident-started-at">3 minutes ago</dd>
                        <dt>Status</dt><dd id="incident-panel-status"><span class="incident-status-open">Investigating</span></dd>
                        <dt>Customer Report</dt><dd class="quote">"<c:out value="${scenario.customerReport}"/>"</dd>
                        <dt class="spoiler-hidden" id="internal-note-label">Internal Note</dt>
                        <dd class="spoiler-hidden" id="internal-note"><c:out value="${scenario.description}"/></dd>
                    </dl>
                    <div class="reasoning-panel" id="reasoning-panel" hidden>
                        <h3 class="reasoning-title">Inference · <span id="reasoning-grade">—</span></h3>
                        <p class="muted" id="reasoning-pattern"></p>
                        <ul class="reasoning-steps" id="reasoning-steps"></ul>
                        <p class="muted reasoning-timeline-label">Incident timeline</p>
                        <ul class="reasoning-timeline" id="reasoning-timeline"></ul>
                    </div>
                    <p class="incident-resolution-summary hidden" id="incident-resolution-summary">
                        서비스가 정상 복구되었습니다. Browser·CloudWatch·VPC 맵에서 상태를 확인하거나 다른 시나리오로 이동하세요.
                    </p>
                    <div class="debrief-panel hidden" id="debrief-panel">
                        <h3 class="debrief-title">Debrief</h3>
                        <p class="debrief-grade" id="debrief-grade"></p>
                        <p class="debrief-rca hidden" id="debrief-rca"></p>
                        <p class="muted debrief-pattern" id="debrief-pattern"></p>
                        <h4 class="debrief-subtitle">Alarm timeline</h4>
                        <ul class="debrief-alarm-history" id="debrief-alarm-history"></ul>
                        <h4 class="debrief-subtitle">Logs Insights queries</h4>
                        <ul class="debrief-insights" id="debrief-insights"></ul>
                        <h4 class="debrief-subtitle">Decision path</h4>
                        <p class="debrief-path-metrics" id="debrief-path-metrics"></p>
                        <ul class="debrief-assumptions hidden" id="debrief-assumptions"></ul>
                        <ul class="debrief-decision-log" id="debrief-decision-log"></ul>
                        <h4 class="debrief-subtitle">Path comparison</h4>
                        <p class="debrief-path-comparison-msg" id="debrief-path-comparison-msg"></p>
                        <div class="path-comparison-grid" id="path-comparison-grid"></div>
                        <h4 class="debrief-subtitle">Hypothesis review</h4>
                        <p class="debrief-hypothesis-msg" id="debrief-hypothesis-msg"></p>
                        <ul class="debrief-hypothesis-list" id="debrief-hypothesis-list"></ul>
                    </div>
                </div>
            </div>

            <div class="panel" id="panel-architecture">
                <div class="glass-panel vpc-arch-panel">
                    <div class="vpc-arch-header">
                        <div class="vpc-arch-breadcrumb">
                            <span>VPC</span>
                            <span class="sep">›</span>
                            <strong>vpc-prod-01</strong>
                            <span class="sep">›</span>
                            <span>Resource map</span>
                            <span class="vpc-arch-region">ap-northeast-2</span>
                        </div>
                        <p class="muted vpc-arch-desc">AWS 콘솔 VPC 리소스 맵과 유사한 토폴로지입니다. 상태는 CloudWatch·헬스체크·터미널 조사 결과를 반영합니다.</p>
                    </div>
                    <div class="vpc-arch-legend" id="vpc-arch-legend">
                        <span><i class="dot ok"></i> Healthy</span>
                        <span><i class="dot warn"></i> Impaired</span>
                        <span><i class="dot error"></i> Critical</span>
                        <span><i class="dot fixed"></i> Root cause (resolved)</span>
                    </div>

                    <div class="vpc-arch-map" id="arch-diagram">
                        <div class="vpc-global">
                            <div class="arch-resource arch-svc-route53" data-layer="route53">
                                <span class="arch-svc-icon" aria-hidden="true">R53</span>
                                <div class="arch-svc-meta">
                                    <span class="arch-svc-type">Amazon Route 53</span>
                                    <span class="arch-svc-name">cloudops.local</span>
                                    <span class="arch-status-badge status-ok">Healthy</span>
                                </div>
                            </div>
                        </div>

                        <div class="vpc-boundary">
                            <div class="vpc-boundary-label">VPC · 10.0.0.0/16 · vpc-prod-01</div>

                            <div class="vpc-edge-row">
                                <div class="arch-resource arch-svc-internet" data-layer="internet">
                                    <span class="arch-svc-icon">NET</span>
                                    <div class="arch-svc-meta">
                                        <span class="arch-svc-type">Internet</span>
                                        <span class="arch-svc-name">0.0.0.0/0</span>
                                        <span class="arch-status-badge status-ok">Reachable</span>
                                    </div>
                                </div>
                                <span class="vpc-flow-arrow" aria-hidden="true">→</span>
                                <div class="arch-resource arch-svc-igw" data-layer="internet">
                                    <span class="arch-svc-icon">IGW</span>
                                    <div class="arch-svc-meta">
                                        <span class="arch-svc-type">Internet gateway</span>
                                        <span class="arch-svc-name">igw-prod</span>
                                        <span class="arch-status-badge status-ok">Attached</span>
                                    </div>
                                </div>
                            </div>

                            <div class="vpc-subnets">
                                <div class="vpc-subnet vpc-subnet-public">
                                    <div class="subnet-head">
                                        <strong>Public subnet</strong>
                                        <span class="subnet-cidr">subnet-pub-1a · 10.0.1.0/24</span>
                                    </div>
                                    <div class="subnet-resources">
                                        <div class="arch-resource arch-svc-alb" data-layer="alb">
                                            <span class="arch-svc-icon">ELB</span>
                                            <div class="arch-svc-meta">
                                                <span class="arch-svc-type">Application Load Balancer</span>
                                                <span class="arch-svc-name">prod-alb</span>
                                                <span class="arch-status-badge status-ok">Active</span>
                                            </div>
                                        </div>
                                        <div class="arch-resource arch-svc-nat" data-layer="nat">
                                            <span class="arch-svc-icon">NAT</span>
                                            <div class="arch-svc-meta">
                                                <span class="arch-svc-type">NAT Gateway</span>
                                                <span class="arch-svc-name">nat-0abc123</span>
                                                <span class="arch-status-badge status-ok">Available</span>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <div class="vpc-subnet-flow" aria-hidden="true">→</div>

                                <div class="vpc-subnet vpc-subnet-private">
                                    <div class="subnet-head">
                                        <strong>Private subnet</strong>
                                        <span class="subnet-cidr">subnet-prv-1a · 10.0.2.0/24</span>
                                    </div>
                                    <div class="subnet-resources subnet-resources-stack">
                                        <div class="arch-resource arch-svc-sg" data-layer="sg">
                                            <span class="arch-svc-icon">SG</span>
                                            <div class="arch-svc-meta">
                                                <span class="arch-svc-type">Security group</span>
                                                <span class="arch-svc-name">web-server-sg</span>
                                                <span class="arch-status-badge status-ok">Rules OK</span>
                                            </div>
                                        </div>
                                        <div class="arch-resource arch-svc-ec2" data-layer="ec2">
                                            <span class="arch-svc-icon">EC2</span>
                                            <div class="arch-svc-meta">
                                                <span class="arch-svc-type">Amazon EC2</span>
                                                <span class="arch-svc-name">i-0abc123 · web-server</span>
                                                <span class="arch-status-badge status-ok">Running</span>
                                            </div>
                                            <div class="ec2-inner-stack">
                                                <div class="arch-resource arch-resource-compact arch-svc-nginx" data-layer="nginx">
                                                    <span class="arch-svc-type">Nginx</span>
                                                    <span class="arch-status-badge status-ok">:80</span>
                                                </div>
                                                <span class="ec2-inner-arrow">→</span>
                                                <div class="arch-resource arch-resource-compact arch-svc-app" data-layer="app">
                                                    <span class="arch-svc-type">Spring Boot</span>
                                                    <span class="arch-status-badge status-ok">:8080</span>
                                                </div>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <div class="vpc-subnet-flow" aria-hidden="true">→</div>

                                <div class="vpc-subnet vpc-subnet-data">
                                    <div class="subnet-head">
                                        <strong>Database subnet</strong>
                                        <span class="subnet-cidr">subnet-db-1b · 10.0.3.0/24</span>
                                    </div>
                                    <div class="subnet-resources">
                                        <div class="arch-resource arch-svc-rds" data-layer="rds">
                                            <span class="arch-svc-icon">RDS</span>
                                            <div class="arch-svc-meta">
                                                <span class="arch-svc-type">Amazon RDS</span>
                                                <span class="arch-svc-name">db-prod-01 · MySQL</span>
                                                <span class="arch-status-badge status-ok">Available</span>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <div class="panel" id="panel-monitoring">
                <div class="cw-toolbar glass-panel">
                    <label class="cw-control">Range
                        <select id="cw-range">
                            <option value="15" selected>15 minutes</option>
                            <option value="60">1 hour</option>
                            <option value="180">3 hours</option>
                        </select>
                    </label>
                    <label class="cw-control">Period
                        <select id="cw-period">
                            <option value="1" selected>1 minute</option>
                            <option value="5">5 minutes</option>
                        </select>
                    </label>
                    <label class="cw-control">Statistic
                        <select id="cw-statistic">
                            <option value="Average" selected>Average</option>
                            <option value="Sum">Sum</option>
                            <option value="Maximum">Maximum</option>
                        </select>
                    </label>
                    <label class="cw-control cw-metric-picker">Metric
                        <select id="cw-metric-select">
                            <option value="">Dashboard (6 charts)</option>
                        </select>
                    </label>
                    <span class="cw-clock muted" id="cw-sim-clock">— UTC</span>
                </div>
                <p class="monitoring-summary" id="monitoring-summary"></p>
                <div id="cw-alarm-banner" class="cw-alarm-banner">Loading CloudWatch…</div>
                <div class="glass-panel cw-alarms-panel">
                    <h3 class="cw-alarms-title">Alarms</h3>
                    <div class="cw-alarms-table-wrap">
                        <table class="cw-alarms-table" id="cw-alarms-table">
                            <thead>
                                <tr>
                                    <th>Name</th>
                                    <th>State</th>
                                    <th>Metric</th>
                                    <th>Dimensions</th>
                                    <th>Threshold</th>
                                    <th>Updated</th>
                                </tr>
                            </thead>
                            <tbody id="cw-alarms-body">
                                <tr><td colspan="6" class="muted">Loading alarms…</td></tr>
                            </tbody>
                        </table>
                    </div>
                    <details class="cw-alarm-history" id="cw-alarm-history">
                        <summary>State history</summary>
                        <ul id="cw-alarm-history-list"></ul>
                    </details>
                </div>
                <div class="cw-monitor-subnav glass-panel">
                    <button type="button" class="cw-monitor-subtab active" data-cw-mode="dashboards">Dashboards</button>
                    <button type="button" class="cw-monitor-subtab" data-cw-mode="metrics">Metrics</button>
                </div>
                <div id="cw-dashboard-view" class="cw-dashboard-view">
                    <div class="cw-dashboard-header">
                        <h3 class="cw-dashboard-heading" id="cw-dashboard-name">Operations</h3>
                        <p class="cw-dashboard-desc muted" id="cw-dashboard-desc"></p>
                    </div>
                    <div class="cw-dashboard-grid" id="cw-dashboard-grid">
                        <p class="muted">Loading dashboard…</p>
                    </div>
                </div>
                <div id="cw-metrics-view" class="cw-metrics-view" hidden>
                <div class="monitor-grid">
                    <div class="glass-panel chart-card">
                        <h3>CPU Utilization <span class="metric-val" id="metric-cpu">—</span></h3>
                        <div class="chart-wrap"><canvas id="chart-cpu"></canvas></div>
                    </div>
                    <div class="glass-panel chart-card">
                        <h3>Memory <span class="metric-val" id="metric-memory">—</span></h3>
                        <div class="chart-wrap"><canvas id="chart-memory"></canvas></div>
                    </div>
                    <div class="glass-panel chart-card">
                        <h3>Disk Usage <span class="metric-val" id="metric-disk">—</span></h3>
                        <div class="chart-wrap"><canvas id="chart-disk"></canvas></div>
                    </div>
                    <div class="glass-panel chart-card wide">
                        <h3>HTTP / ELB errors <span class="metric-val" id="metric-http">—</span></h3>
                        <div class="chart-wrap chart-wrap-wide"><canvas id="chart-http"></canvas></div>
                    </div>
                    <div class="glass-panel chart-card wide">
                        <h3>Response Time (ms) <span class="metric-val" id="metric-latency">—</span></h3>
                        <div class="chart-wrap chart-wrap-wide"><canvas id="chart-latency"></canvas></div>
                    </div>
                    <div class="glass-panel chart-card wide">
                        <h3>DB Connections <span class="metric-val" id="metric-db">—</span></h3>
                        <div class="chart-wrap chart-wrap-wide"><canvas id="chart-db"></canvas></div>
                    </div>
                </div>
                </div>
            </div>

            <div class="panel" id="panel-logs">
                <div class="glass-panel cw-logs-shell">
                    <div class="cw-logs-toolbar">
                        <span class="cw-logs-title">CloudWatch Logs</span>
                        <div class="cw-logs-subnav">
                            <button type="button" class="cw-logs-subtab active" data-logs-mode="streams">Log streams</button>
                            <button type="button" class="cw-logs-subtab" data-logs-mode="insights">Insights</button>
                        </div>
                        <input type="text" id="cw-log-filter" class="cw-log-filter" placeholder="Filter pattern (e.g. ERROR)" />
                        <label class="cw-log-live-label cw-streams-only">
                            <input type="checkbox" id="cw-log-live" /> Live tail
                        </label>
                        <button type="button" class="btn btn-sm btn-ghost" id="log-refresh">Refresh</button>
                    </div>
                    <div class="cw-logs-layout cw-streams-view">
                        <aside class="cw-log-groups-panel">
                            <h4>Log groups</h4>
                            <ul id="cw-log-groups" class="cw-log-groups"></ul>
                        </aside>
                        <div class="cw-log-events-panel">
                            <div class="cw-log-stream-bar">
                                <label>Stream
                                    <select id="cw-log-stream"></select>
                                </label>
                            </div>
                            <div class="cw-log-table-wrap">
                                <table class="cw-log-events-table" id="cw-log-events-table">
                                    <thead>
                                        <tr><th>Time (UTC)</th><th>Message</th></tr>
                                    </thead>
                                    <tbody id="cw-log-events-body">
                                        <tr><td colspan="2" class="muted">Select a log group…</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>
                    <div class="cw-insights-view" hidden>
                        <div class="cw-insights-toolbar">
                            <label>Log group
                                <select id="cw-insights-group"></select>
                            </label>
                            <div class="cw-insights-presets">
                                <button type="button" class="btn btn-sm btn-ghost" data-insights-preset="errors">Errors last 15m</button>
                                <button type="button" class="btn btn-sm btn-ghost" data-insights-preset="5xx">5xx by message</button>
                                <button type="button" class="btn btn-sm btn-ghost" data-insights-preset="pool">Pool timeouts</button>
                            </div>
                            <button type="button" class="btn btn-sm btn-primary" id="cw-insights-run">Run query</button>
                        </div>
                        <textarea id="cw-insights-query" class="cw-insights-query" rows="4">fields @timestamp, @message
| filter @message like /ERROR/
| sort @timestamp desc
| limit 20</textarea>
                        <div class="cw-insights-stats muted" id="cw-insights-stats"></div>
                        <div class="cw-insights-results-wrap">
                            <table class="cw-insights-table" id="cw-insights-table">
                                <thead id="cw-insights-head">
                                    <tr><th>Field</th><th>Value</th></tr>
                                </thead>
                                <tbody id="cw-insights-body">
                                    <tr><td colspan="2" class="muted">Run a query to see results</td></tr>
                                </tbody>
                            </table>
                        </div>
                        <div class="cw-insights-chart-wrap" hidden>
                            <canvas id="cw-insights-chart"></canvas>
                        </div>
                    </div>
                </div>
            </div>

            <div class="panel" id="panel-browser">
                <div class="browser-chrome glass-panel">
                    <div class="browser-bar">
                        <span class="dot red"></span><span class="dot yellow"></span><span class="dot green"></span>
                        <input type="text" class="url-bar" readonly value="https://cloudops.local/"/>
                    </div>
                    <div class="browser-viewport" id="browser-viewport"></div>
                </div>
            </div>

            <div class="panel" id="panel-aws">
                <div class="aws-console glass-panel">
                    <div class="aws-topbar">AWS Management Console · EC2 · VPC · RDS (Simulated)</div>
                    <div class="aws-grid">
                        <div class="aws-tile"><h4>EC2</h4><p>2 instances</p><span class="aws-status ok" id="aws-ec2-status">Running</span></div>
                        <div class="aws-tile"><h4>RDS</h4><p>db-prod-01</p><span class="aws-status ok" id="aws-rds-status">Available</span></div>
                        <div class="aws-tile"><h4>ELB</h4><p>prod-alb</p><span class="aws-status warn" id="aws-elb-status">Checking</span></div>
                        <div class="aws-tile"><h4>CloudWatch</h4><p id="aws-cw-detail">Alarms</p><span class="aws-status bad" id="aws-cw-status">In alarm</span></div>
                    </div>
                    <p class="muted aws-note">터미널에서 <code>aws ec2|rds|elbv2 …</code> 로 상세 리소스 상태를 조회하세요.</p>
                </div>
            </div>

            <div class="panel" id="panel-hint">
                <div class="glass-panel hint-panel">
                    <h2>Hints</h2>
                    <p class="muted">단계별로 <strong>무엇을 할지</strong>와 <strong>왜 그렇게 하는지</strong> 설명합니다. 사용 시 점수 −50 / −100 / −150.</p>
                    <div class="hint-list">
                        <c:forEach var="hint" items="${scenario.hintDetails}" varStatus="st">
                            <button type="button" class="hint-btn" data-hint-level="${st.index + 1}">
                                Hint ${st.index + 1}
                            </button>
                        </c:forEach>
                    </div>
                    <div id="hint-templates" class="hint-templates" hidden aria-hidden="true">
                        <c:forEach var="hint" items="${scenario.hintDetails}" varStatus="st">
                            <div class="hint-template" data-hint-level="${st.index + 1}">
                                <p class="hint-action-text"><c:out value="${hint.action}"/></p>
                                <p class="hint-rationale-text"><c:out value="${hint.rationale}"/></p>
                            </div>
                        </c:forEach>
                    </div>
                    <div id="hint-reveal" class="hint-reveal hidden"></div>
                </div>
            </div>

            <div class="panel" id="panel-help">
                <div class="glass-panel help-panel">
                    <h2>Command Help</h2>
                    <div class="help-scenario-playbook" id="scenario-playbook">
                        <h3>이 시나리오 (최소 명령)</h3>
                        <p class="muted">조사 → 해결 순서. 자세한 표는 <code>docs/SCENARIO_COMMANDS.md</code></p>
                        <div id="scenario-playbook-body"></div>
                    </div>
                    <div class="help-columns">
                        <div>
                            <h3>Linux</h3>
                            <ul><li>ping, curl, ps, top, df, du, ss, netstat</li><li>systemctl, tail, cat, grep, printenv</li><li>nslookup, dig, nc, traceroute</li></ul>
                        </div>
                        <div>
                            <h3>AWS CLI (virtual)</h3>
                            <ul><li>aws ec2 describe-instances</li><li>aws ec2 describe-security-groups</li><li>aws rds describe-db-instances</li><li>aws elbv2 describe-target-health</li><li>aws iam / aws s3 / aws sts</li></ul>
                        </div>
                        <div>
                            <h3>Game commands</h3>
                            <ul><li>sg, rds, dns, config, nginx, alb</li><li>iam, s3, route, docker, deployment</li></ul>
                        </div>
                    </div>
                </div>
            </div>
        </section>
    </div>

    <footer class="ops-terminal">
        <div class="terminal-header">
            <span>CloudShell</span>
            <span class="muted">cloudops@web-server · ap-northeast-2</span>
        </div>
        <div class="terminal-screen" id="terminal-screen" tabindex="0">
            <div id="terminal-output"></div>
            <div class="terminal-input-line">
                <span class="prompt">cloudops@web-server:~$</span>
                <input type="text" id="terminal-input" class="terminal-input" autocomplete="off" spellcheck="false" aria-label="Terminal command input"/>
            </div>
            <div class="terminal-keys-hint muted">↑ ↓ 이전·다음 명령 · Tab 자동완성 · Ctrl+L 화면 지우기</div>
        </div>
    </footer>
    </div><!-- ops-workspace -->
</div>

<script src="${pageContext.request.contextPath}/js/game-data.js?v=${assetVer}"></script>
<script src="${pageContext.request.contextPath}/js/terminal.js?v=${assetVer}"></script>
<script src="${pageContext.request.contextPath}/js/game.js?v=${assetVer}"></script>
</body>
</html>
