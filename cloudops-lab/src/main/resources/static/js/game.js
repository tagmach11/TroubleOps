(function () {
  const body = document.body;
  if (!body.classList.contains("game-body")) return;

  const scenarioId = parseInt(body.dataset.scenarioId, 10);
  const sessionId = body.dataset.sessionId || "";
  let score = parseInt(body.dataset.initialScore, 10) || 1000;
  let timerSec = 0;
  let browserStatus = body.dataset.browserSymptom || "connection_timeout";

  const scoreEl = document.getElementById("game-score");
  const timerEl = document.getElementById("game-timer");
  const serviceStatusEl = document.getElementById("service-status");
  const browserViewport = document.getElementById("browser-viewport");
  const cwLogGroups = document.getElementById("cw-log-groups");
  const cwLogStream = document.getElementById("cw-log-stream");
  const cwLogEventsBody = document.getElementById("cw-log-events-body");
  const cwLogFilter = document.getElementById("cw-log-filter");
  const cwLogLive = document.getElementById("cw-log-live");
  const cwBanner = document.getElementById("cw-alarm-banner");
  const monitoringSummary = document.getElementById("monitoring-summary");
  const cwRange = document.getElementById("cw-range");
  const cwPeriod = document.getElementById("cw-period");
  const cwStatistic = document.getElementById("cw-statistic");
  const cwMetricSelect = document.getElementById("cw-metric-select");
  const cwSimClock = document.getElementById("cw-sim-clock");
  const cwAlarmsBody = document.getElementById("cw-alarms-body");
  const cwAlarmHistoryList = document.getElementById("cw-alarm-history-list");
  const urlBar = document.querySelector(".url-bar");
  const incidentAlert = document.getElementById("incident-alert");
  const incidentAlertTitle = document.getElementById("incident-alert-title");
  const incidentResolvedBadge = document.getElementById("incident-resolved-badge");
  const incidentPulseDot = document.getElementById("incident-pulse-dot");
  const incidentSeverityBadge = document.getElementById("incident-severity-badge");
  const incidentResolutionSummary = document.getElementById("incident-resolution-summary");
  const incidentAlarmSummary = document.getElementById("incident-alarm-summary");
  const incidentCloudWatchJump = document.getElementById("incident-cloudwatch-jump");
  const incidentVerifyBanner = document.getElementById("incident-verify-banner");
  const incidentVerifyText = document.getElementById("incident-verify-text");
  const recentChangesPanel = document.getElementById("recent-changes-panel");
  const recentChangesList = document.getElementById("recent-changes-list");
  const decisionLogPanel = document.getElementById("decision-log-panel");
  const decisionLogList = document.getElementById("decision-log-list");
  const decisionLogCount = document.getElementById("decision-log-count");
  const debriefPathMetrics = document.getElementById("debrief-path-metrics");
  const debriefAssumptions = document.getElementById("debrief-assumptions");
  const debriefDecisionLog = document.getElementById("debrief-decision-log");
  const evidencePanel = document.getElementById("evidence-panel");
  const evidenceSummary = document.getElementById("evidence-summary");
  const evidenceWrongLayer = document.getElementById("evidence-wrong-layer");
  const debriefPathComparisonMsg = document.getElementById("debrief-path-comparison-msg");
  const pathComparisonGrid = document.getElementById("path-comparison-grid");
  const hypothesisPanel = document.getElementById("hypothesis-panel");
  const hypothesisGrid = document.getElementById("hypothesis-grid");
  const hypothesisFocusLabel = document.getElementById("hypothesis-focus-label");
  const debriefHypothesisMsg = document.getElementById("debrief-hypothesis-msg");
  const debriefHypothesisList = document.getElementById("debrief-hypothesis-list");
  const internalNoteLabel = document.getElementById("internal-note-label");
  const internalNote = document.getElementById("internal-note");
  const debriefPanel = document.getElementById("debrief-panel");
  const debriefGrade = document.getElementById("debrief-grade");
  const debriefRca = document.getElementById("debrief-rca");
  const debriefPattern = document.getElementById("debrief-pattern");
  const debriefAlarmHistory = document.getElementById("debrief-alarm-history");
  const debriefInsights = document.getElementById("debrief-insights");
  const reasoningPanel = document.getElementById("reasoning-panel");
  const reasoningGrade = document.getElementById("reasoning-grade");
  const reasoningPattern = document.getElementById("reasoning-pattern");
  const reasoningSteps = document.getElementById("reasoning-steps");
  const reasoningTimeline = document.getElementById("reasoning-timeline");
  const incidentCustomerQuote = document.querySelector("#panel-incident .incident-dl .quote");
  const incidentIdEl = document.querySelector(".incident-id");
  let incidentResolved = false;

  const charts = {};
  let chartsReady = false;
  let monitorPollTimer = null;
  let cachedFullSeries = null;
  let cachedFullTimestamps = null;
  let logsCatalog = null;
  let selectedLogGroup = "";
  let selectedLogStream = "";
  let lastLogEventCount = 0;
  let logsPollTimer = null;
  let logsMode = "streams";
  let monitorMode = "dashboards";
  const dashboardCharts = {};

  const cwDashboardGrid = document.getElementById("cw-dashboard-grid");
  const cwDashboardName = document.getElementById("cw-dashboard-name");
  const cwDashboardDesc = document.getElementById("cw-dashboard-desc");
  const cwDashboardView = document.getElementById("cw-dashboard-view");
  const cwMetricsView = document.getElementById("cw-metrics-view");

  const cwInsightsGroup = document.getElementById("cw-insights-group");
  const cwInsightsQuery = document.getElementById("cw-insights-query");
  const cwInsightsRun = document.getElementById("cw-insights-run");
  const cwInsightsBody = document.getElementById("cw-insights-body");
  const cwInsightsHead = document.getElementById("cw-insights-head");
  const cwInsightsStats = document.getElementById("cw-insights-stats");
  const cwStreamsView = document.querySelector(".cw-streams-view");
  const cwInsightsView = document.querySelector(".cw-insights-view");
  const cwInsightsChartWrap = document.querySelector(".cw-insights-chart-wrap");
  let insightsChart = null;

  const INSIGHTS_PRESETS = {
    errors: "fields @timestamp, @message\n| filter @message like /ERROR/\n| sort @timestamp desc\n| limit 20",
    "5xx": "stats count() by @message\n| filter @message like / 5\\d\\d /\n| limit 10",
    pool: "stats count() by @message\n| filter @message like /Connection|Timeout|pool/\n| limit 15",
  };

  const DASHBOARD_LOG_PRESETS = {
    errors: INSIGHTS_PRESETS.errors,
    disk: "fields @timestamp, @message\n| filter @message like /No space/\n| sort @timestamp desc\n| limit 20",
    pool: INSIGHTS_PRESETS.pool,
  };

  const CHART_MAP = [
    { id: "chart-cpu", seriesKey: "cpu", metricId: "metric-cpu", suffix: "%", color: "#d13212" },
    { id: "chart-memory", seriesKey: "memory", metricId: "metric-memory", suffix: "%", color: "#0073bb" },
    { id: "chart-disk", seriesKey: "disk", metricId: "metric-disk", suffix: "%", color: "#ff9900" },
    { id: "chart-http", seriesKey: "http5xx", metricId: "metric-http", suffix: "/min", color: "#d13212" },
    { id: "chart-latency", seriesKey: "responseTimeMs", metricId: "metric-latency", suffix: "ms", color: "#8456ce" },
    { id: "chart-db", seriesKey: "dbConnections", metricId: "metric-db", suffix: "", color: "#037f0c" },
  ];

  function pad(n) {
    return n < 10 ? "0" + n : "" + n;
  }

  setInterval(function () {
    timerSec += 1;
    const m = Math.floor(timerSec / 60);
    const s = timerSec % 60;
    if (timerEl) timerEl.textContent = pad(m) + ":" + pad(s);
  }, 1000);

  document.querySelectorAll("#sidebar-nav .nav-item").forEach(function (btn) {
    btn.addEventListener("click", function () {
      document.querySelectorAll("#sidebar-nav .nav-item").forEach(function (b) {
        b.classList.remove("active");
      });
      document.querySelectorAll(".ops-main .panel").forEach(function (p) {
        p.classList.remove("active");
      });
      btn.classList.add("active");
      const panel = document.getElementById("panel-" + btn.dataset.panel);
      if (panel) panel.classList.add("active");

      if (btn.dataset.panel === "monitoring") {
        fetchGameState().then(function () {
          resizeCharts();
        });
        startMonitorPoll();
        stopLogsPoll();
      } else if (btn.dataset.panel === "logs") {
        stopMonitorPoll();
        fetchGameState().then(function () {
          if (logsMode === "streams") {
            fetchLogEvents(true);
            if (cwLogLive && cwLogLive.checked) {
              startLogsPoll();
            }
          }
        });
      } else if (btn.dataset.panel === "architecture") {
        fetchGameState();
        stopMonitorPoll();
        stopLogsPoll();
      } else {
        stopMonitorPoll();
        stopLogsPoll();
      }
    });
  });

  function startMonitorPoll() {
    stopMonitorPoll();
    monitorPollTimer = setInterval(fetchGameState, 4000);
  }

  function stopLogsPoll() {
    if (logsPollTimer) {
      clearInterval(logsPollTimer);
      logsPollTimer = null;
    }
  }

  function startLogsPoll() {
    stopLogsPoll();
    logsPollTimer = setInterval(function () {
      fetchLogEvents(true);
    }, 2000);
  }

  function renderLogGroups(catalog) {
    if (!cwLogGroups || !catalog || !Array.isArray(catalog.logGroups)) return;
    logsCatalog = catalog;
    if (!selectedLogGroup) {
      selectedLogGroup = catalog.defaultGroup || "";
      selectedLogStream = catalog.defaultStream || "";
    }
    cwLogGroups.innerHTML = catalog.logGroups
      .map(function (g) {
        const name = g.logGroupName || "";
        const active = name === selectedLogGroup ? " active" : "";
        return (
          '<li><button type="button" class="cw-log-group-btn' +
          active +
          '" data-group="' +
          escapeHtml(name) +
          '">' +
          escapeHtml(name) +
          "</button></li>"
        );
      })
      .join("");
    cwLogGroups.querySelectorAll(".cw-log-group-btn").forEach(function (btn) {
      btn.addEventListener("click", function () {
        selectedLogGroup = btn.getAttribute("data-group") || "";
        const group = catalog.logGroups.find(function (g) {
          return g.logGroupName === selectedLogGroup;
        });
        if (group && group.logStreams && group.logStreams.length) {
          selectedLogStream = group.logStreams[0].logStreamName;
        }
        renderLogGroups(catalog);
        fetchLogEvents(true);
      });
    });
    populateLogStreams(catalog);
    populateInsightsGroups(catalog);
  }

  function populateInsightsGroups(catalog) {
    if (!cwInsightsGroup || !catalog || !Array.isArray(catalog.logGroups)) return;
    cwInsightsGroup.innerHTML = catalog.logGroups
      .map(function (g) {
        const name = g.logGroupName || "";
        return (
          '<option value="' +
          escapeHtml(name) +
          '"' +
          (name === selectedLogGroup ? " selected" : "") +
          ">" +
          escapeHtml(name) +
          "</option>"
        );
      })
      .join("");
  }

  function setLogsMode(mode) {
    logsMode = mode;
    document.querySelectorAll(".cw-logs-subtab").forEach(function (btn) {
      btn.classList.toggle("active", btn.dataset.logsMode === mode);
    });
    if (cwStreamsView) cwStreamsView.hidden = mode !== "streams";
    if (cwInsightsView) cwInsightsView.hidden = mode !== "insights";
    document.querySelectorAll(".cw-streams-only").forEach(function (el) {
      el.hidden = mode !== "streams";
    });
    if (cwLogFilter) cwLogFilter.hidden = mode !== "streams";
    if (mode === "insights") {
      stopLogsPoll();
    } else if (cwLogLive && cwLogLive.checked) {
      startLogsPoll();
    }
  }

  function runInsightsQuery() {
    if (!sessionId || !cwInsightsQuery) return Promise.resolve();
    const logGroup = cwInsightsGroup ? cwInsightsGroup.value : selectedLogGroup;
    const query = cwInsightsQuery.value.trim();
    return fetch(
      "/api/game/logs/insights/query?sessionId=" +
        encodeURIComponent(sessionId) +
        "&scenarioId=" +
        scenarioId +
        "&logGroup=" +
        encodeURIComponent(logGroup || "") +
        "&query=" +
        encodeURIComponent(query)
    )
      .then(function (r) {
        return r.ok ? r.json() : null;
      })
      .then(function (data) {
        renderInsightsResults(data);
      })
      .catch(function () {});
  }

  function renderInsightsResults(data) {
    if (!cwInsightsBody || !data) return;
    const rows = data.results || [];
    const stats = data.statistics || {};
    if (cwInsightsStats) {
      cwInsightsStats.textContent =
        "Scanned " +
        (stats.recordsScanned != null ? stats.recordsScanned : 0) +
        " · Matched " +
        (stats.recordsMatched != null ? stats.recordsMatched : rows.length);
    }
    if (!rows.length) {
      cwInsightsBody.innerHTML = '<tr><td colspan="2" class="muted">No results</td></tr>';
      if (cwInsightsChartWrap) cwInsightsChartWrap.hidden = true;
      return;
    }
    const keys = Object.keys(rows[0]).filter(function (k) {
      return k !== "_stats";
    });
    const isStats = rows[0].count != null;
    if (cwInsightsHead) {
      cwInsightsHead.innerHTML =
        "<tr>" + keys.map(function (k) {
          return "<th>" + escapeHtml(k) + "</th>";
        }).join("") + "</tr>";
    }
    cwInsightsBody.innerHTML = rows
      .map(function (row) {
        return (
          "<tr>" +
          keys
            .map(function (k) {
              return "<td>" + escapeHtml(String(row[k] != null ? row[k] : "")) + "</td>";
            })
            .join("") +
          "</tr>"
        );
      })
      .join("");
    if (isStats && cwInsightsChartWrap && typeof Chart !== "undefined") {
      cwInsightsChartWrap.hidden = false;
      const labels = rows.map(function (r) {
        const msg = r["@message"] || "";
        return msg.length > 40 ? msg.substring(0, 40) + "…" : msg;
      });
      const values = rows.map(function (r) {
        return Number(r.count || 0);
      });
      if (insightsChart) insightsChart.destroy();
      const canvas = document.getElementById("cw-insights-chart");
      if (canvas) {
        insightsChart = new Chart(canvas, {
          type: "bar",
          data: {
            labels: labels,
            datasets: [{ label: "count", data: values, backgroundColor: "#d13212" }],
          },
          options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: { x: { ticks: { maxRotation: 45, minRotation: 45 } } },
          },
        });
      }
    } else if (cwInsightsChartWrap) {
      cwInsightsChartWrap.hidden = true;
    }
  }

  function populateLogStreams(catalog) {
    if (!cwLogStream || !catalog) return;
    const group = catalog.logGroups.find(function (g) {
      return g.logGroupName === selectedLogGroup;
    });
    const streams = group && group.logStreams ? group.logStreams : [];
    cwLogStream.innerHTML = streams
      .map(function (s) {
        const name = s.logStreamName || "";
        return (
          '<option value="' +
          escapeHtml(name) +
          '"' +
          (name === selectedLogStream ? " selected" : "") +
          ">" +
          escapeHtml(name) +
          "</option>"
        );
      })
      .join("");
  }

  function fetchLogEvents(highlightNew) {
    if (!sessionId || !selectedLogGroup) return Promise.resolve();
    const filter = cwLogFilter ? cwLogFilter.value.trim() : "";
    return fetch(
      "/api/game/logs/events?sessionId=" +
        encodeURIComponent(sessionId) +
        "&scenarioId=" +
        scenarioId +
        "&logGroup=" +
        encodeURIComponent(selectedLogGroup) +
        "&logStream=" +
        encodeURIComponent(selectedLogStream || "") +
        "&filter=" +
        encodeURIComponent(filter) +
        "&limit=200"
    )
      .then(function (r) {
        return r.ok ? r.json() : null;
      })
      .then(function (data) {
        renderLogEvents(data, highlightNew);
      })
      .catch(function () {});
  }

  function renderLogEvents(data, highlightNew) {
    if (!cwLogEventsBody || !data) return;
    const events = data.events || [];
    const isNewBatch = events.length > lastLogEventCount;
    lastLogEventCount = events.length;
    if (!events.length) {
      cwLogEventsBody.innerHTML = '<tr><td colspan="2" class="muted">No events</td></tr>';
      return;
    }
    cwLogEventsBody.innerHTML = events
      .map(function (e, idx) {
        const isNew = highlightNew && isNewBatch && idx >= events.length - 3;
        return (
          '<tr class="' +
          (isNew ? "log-event-new" : "") +
          '"><td>' +
          escapeHtml(e.displayTime || "") +
          "</td><td>" +
          escapeHtml(e.message || "") +
          "</td></tr>"
        );
      })
      .join("");
    const wrap = cwLogEventsBody.closest(".cw-log-table-wrap");
    if (wrap && highlightNew) {
      wrap.scrollTop = wrap.scrollHeight;
    }
  }

  function stopMonitorPoll() {
    if (monitorPollTimer) {
      clearInterval(monitorPollTimer);
      monitorPollTimer = null;
    }
  }

  function renderBrowser(status) {
    if (!browserViewport) return;
    browserViewport.innerHTML = "";

    if (status === "ok" || status === "200") {
      browserViewport.innerHTML =
        '<div class="browser-ok"><h2>200 OK</h2><p>CloudOps Production — Service is healthy</p></div>';
      if (serviceStatusEl) {
        serviceStatusEl.textContent = incidentResolved ? "RESOLVED" : "HEALTHY";
        serviceStatusEl.className = "status-ok-text";
      }
      return;
    }

    if (serviceStatusEl && !incidentResolved) {
      serviceStatusEl.textContent = "DEGRADED";
      serviceStatusEl.className = "status-bad";
    }

    const map = {
      connection_timeout: { code: "⏱", title: "Connection timed out", desc: "cloudops.local took too long to respond." },
      "502": { code: "502", title: "Bad Gateway", desc: "The server received an invalid response from an upstream server." },
      "500": { code: "500", title: "Internal Server Error", desc: "Something went wrong on the server." },
      "503": { code: "503", title: "Service Unavailable", desc: "The server is temporarily unable to handle the request." },
      "403": { code: "403", title: "Forbidden", desc: "You don't have permission to access this resource." },
      dns_nxdomain: { code: "DNS", title: "DNS_PROBE_FINISHED_NXDOMAIN", desc: "cloudops.local's server IP address could not be found." },
      slow: { code: "…", title: "Page is slow", desc: "Still loading — response time exceeds 4 seconds." },
    };

    const info = map[status] || map.connection_timeout;
    const wrap = document.createElement("div");
    wrap.className = "browser-error";
    wrap.innerHTML =
      '<p class="err-code">' +
      info.code +
      '</p><p class="err-title">' +
      info.title +
      '</p><p class="err-desc">' +
      info.desc +
      "</p>";
    browserViewport.appendChild(wrap);
  }

  function applyScoreDelta(delta) {
    score = Math.max(0, score + delta);
    if (scoreEl) scoreEl.textContent = score;
  }

  function setScore(value) {
    score = Math.max(0, value);
    if (scoreEl) scoreEl.textContent = score;
  }

  function setBrowserStatus(status) {
    browserStatus = status;
    renderBrowser(status);
    if (status === "ok" || status === "200") {
      setIncidentResolved(true);
    }
  }

  function setIncidentResolved(resolved) {
    if (!resolved) return;

    incidentResolved = true;

    if (serviceStatusEl) {
      serviceStatusEl.textContent = "RESOLVED";
      serviceStatusEl.className = "status-ok-text";
    }
    if (incidentAlertTitle) {
      incidentAlertTitle.textContent = "장애 해결됨 · Incident Resolved";
    }
    if (incidentResolvedBadge) {
      incidentResolvedBadge.classList.remove("hidden");
    }
    if (incidentSeverityBadge) {
      incidentSeverityBadge.classList.add("hidden");
    }
    if (incidentResolutionSummary) {
      incidentResolutionSummary.classList.remove("hidden");
    }
    const panelStatus = document.getElementById("incident-panel-status");
    if (panelStatus) {
      panelStatus.innerHTML = '<span class="incident-status-resolved">Resolved · Monitoring</span>';
    }
    if (incidentCustomerQuote) {
      incidentCustomerQuote.classList.add("quote-resolved");
    }
    if (incidentAlert) {
      incidentAlert.classList.add("incident-resolved");
    }
    if (internalNoteLabel) {
      internalNoteLabel.classList.remove("spoiler-hidden");
      internalNoteLabel.classList.add("spoiler-revealed");
    }
    if (internalNote) {
      internalNote.classList.remove("spoiler-hidden");
      internalNote.classList.add("spoiler-revealed");
    }
    if (debriefPanel) {
      debriefPanel.classList.remove("hidden");
    }
    if (incidentPulseDot) {
      incidentPulseDot.classList.add("resolved-dot");
    }
    if (incidentIdEl && !/\s·\s*RESOLVED$/.test(incidentIdEl.textContent)) {
      incidentIdEl.textContent = incidentIdEl.textContent.replace(/\s*·\s*RESOLVED$/, "") + " · RESOLVED";
    }
  }

  function chartOptions(showTimeAxis) {
    return {
      responsive: true,
      maintainAspectRatio: false,
      animation: false,
      plugins: { legend: { display: false } },
      scales: {
        x: {
          display: !!showTimeAxis,
          grid: { color: "rgba(255,255,255,0.04)" },
          ticks: {
            color: "#8b949e",
            font: { size: 9 },
            maxTicksLimit: 6,
            maxRotation: 0,
          },
        },
        y: {
          beginAtZero: true,
          grid: { color: "rgba(255,255,255,0.06)" },
          ticks: { color: "#8b949e", font: { size: 10 }, maxTicksLimit: 4 },
        },
      },
    };
  }

  function metricsQueryString() {
    const period = cwPeriod ? cwPeriod.value : "1";
    const range = cwRange ? cwRange.value : "15";
    const statistic = cwStatistic ? cwStatistic.value : "Average";
    return (
      "&period=" +
      encodeURIComponent(period) +
      "&range=" +
      encodeURIComponent(range) +
      "&statistic=" +
      encodeURIComponent(statistic)
    );
  }

  function populateMetricCatalog(catalog) {
    if (!cwMetricSelect || !Array.isArray(catalog)) return;
    const current = cwMetricSelect.value;
    cwMetricSelect.innerHTML = '<option value="">Dashboard (6 charts)</option>';
    catalog.forEach(function (item) {
      const val = item.namespace + "|" + item.metricName;
      const opt = document.createElement("option");
      opt.value = val;
      opt.textContent = item.label || val;
      cwMetricSelect.appendChild(opt);
    });
    if (current) {
      cwMetricSelect.value = current;
    }
  }

  function upsertCharts(series, seriesTimestamps, options) {
    if (typeof Chart === "undefined" || !series) return;

    const merge = options && options.merge;
    const highlightKey = options && options.highlightKey;

    if (!merge && Object.keys(series).length >= 4) {
      cachedFullSeries = {};
      CHART_MAP.forEach(function (cfg) {
        if (series[cfg.seriesKey]) {
          cachedFullSeries[cfg.seriesKey] = series[cfg.seriesKey].slice();
        }
      });
      cachedFullTimestamps = seriesTimestamps ? JSON.parse(JSON.stringify(seriesTimestamps)) : null;
    }

    const effectiveSeries = merge && cachedFullSeries ? Object.assign({}, cachedFullSeries, series) : series;
    const effectiveTs =
      merge && cachedFullTimestamps && seriesTimestamps
        ? Object.assign({}, cachedFullTimestamps, seriesTimestamps)
        : seriesTimestamps;

    CHART_MAP.forEach(function (cfg) {
      const canvas = document.getElementById(cfg.id);
      if (!canvas) return;
      const data = effectiveSeries[cfg.seriesKey];
      if (data == null || data.length === 0) {
        return;
      }
      const labels =
        (effectiveTs && effectiveTs[cfg.seriesKey]) ||
        (effectiveTs && effectiveTs.default) ||
        data.map(function (_, i) {
          return i;
        });
      const card = canvas.closest(".chart-card");
      if (card) {
        card.classList.toggle("chart-highlight", highlightKey === cfg.seriesKey);
      }
      if (charts[cfg.id]) {
        charts[cfg.id].data.labels = labels.slice();
        charts[cfg.id].data.datasets[0].data = data.slice();
        charts[cfg.id].options = chartOptions(true);
        charts[cfg.id].update("none");
        return;
      }
      charts[cfg.id] = new Chart(canvas, {
        type: "line",
        data: {
          labels: labels.slice(),
          datasets: [
            {
              label: cfg.seriesKey,
              data: data.slice(),
              borderColor: cfg.color,
              backgroundColor: cfg.color + "22",
              fill: true,
              tension: 0.35,
              pointRadius: 0,
              borderWidth: 2,
            },
          ],
        },
        options: chartOptions(true),
      });
    });
    chartsReady = true;
  }

  function updateMetricLabels(metrics) {
    if (!metrics) return;
    CHART_MAP.forEach(function (cfg) {
      const el = document.getElementById(cfg.metricId);
      if (!el) return;
      const v = metrics[cfg.seriesKey];
      if (v == null) {
        el.textContent = "—";
        return;
      }
      el.textContent = v + cfg.suffix;
    });
  }

  function resizeCharts() {
    Object.keys(charts).forEach(function (id) {
      if (charts[id]) charts[id].resize();
    });
  }

  function archStatusLabel(st) {
    if (st === "error") return "Critical";
    if (st === "warn") return "Impaired";
    if (st === "fixed") return "Resolved";
    return "Healthy";
  }

  function applyUiState(ui) {
    if (!ui) return;

    updateIncidentPagerBanner(ui);

    if (ui.cloudWatchAlarm && cwBanner) {
      cwBanner.textContent = ui.cloudWatchAlarm;
      cwBanner.classList.remove("ok", "insufficient");
      if (ui.cloudWatchAlarm.startsWith("OK")) {
        cwBanner.classList.add("ok");
      } else if (ui.cloudWatchAlarm.startsWith("INSUFFICIENT")) {
        cwBanner.classList.add("insufficient");
      }
    }

    if (ui.alarms) {
      renderAlarmsTable(ui.alarms);
    }
    if (ui.alarmHistory && cwAlarmHistoryList) {
      cwAlarmHistoryList.innerHTML = ui.alarmHistory
        .slice()
        .reverse()
        .map(function (h) {
          return (
            "<li><strong>" +
            escapeHtml(h.alarmName || "") +
            "</strong> " +
            escapeHtml(h.from || "—") +
            " → " +
            escapeHtml(h.to || "") +
            " @ " +
            escapeHtml(h.at || "") +
            "</li>"
          );
        })
        .join("");
    }

    if (ui.aws) {
      setAwsTile("aws-ec2-status", ui.aws.ec2);
      setAwsTile("aws-rds-status", ui.aws.rds);
      setAwsTile("aws-elb-status", ui.aws.elb);
      const firing = ui.alarms ? ui.alarms.filter(function (a) { return a.state === "ALARM"; }).length : 0;
      setAwsTile("aws-cw-status", firing > 0 ? "In alarm" : ui.aws.cloudwatch || "OK");
      const cwDetail = document.getElementById("aws-cw-detail");
      if (cwDetail) {
        cwDetail.textContent = firing > 0 ? firing + " alarm(s) firing" : ui.cloudWatchAlarm || "Alarms";
      }
    }

    if (ui.browserUrl && urlBar) {
      urlBar.value = ui.browserUrl;
    }

    if (ui.layers) {
      document.querySelectorAll("[data-layer]").forEach(function (node) {
        const key = node.getAttribute("data-layer");
        const st = ui.layers[key] || "ok";
        node.classList.remove("layer-ok", "layer-warn", "layer-error", "layer-fixed");
        node.classList.add("layer-" + st);
        const badge = node.querySelector(".arch-status-badge");
        if (badge) {
          badge.textContent = archStatusLabel(st);
          badge.classList.remove("status-ok", "status-warn", "status-error", "status-fixed");
          badge.classList.add("status-" + (st === "fixed" ? "fixed" : st));
        }
      });
    }
  }

  function formatDimensions(dims) {
    if (!dims || typeof dims !== "object") return "—";
    return Object.keys(dims)
      .map(function (k) {
        return k + "=" + dims[k];
      })
      .join(", ");
  }

  function renderAlarmsTable(alarms) {
    if (!cwAlarmsBody) return;
    if (!alarms.length) {
      cwAlarmsBody.innerHTML = '<tr><td colspan="6" class="muted">No alarms</td></tr>';
      return;
    }
    cwAlarmsBody.innerHTML = alarms
      .map(function (a) {
        const stateClass =
          a.state === "ALARM" ? "alarm" : a.state === "INSUFFICIENT_DATA" ? "insufficient" : "ok";
        return (
          '<tr data-namespace="' +
          escapeHtml(a.metricNamespace || "") +
          '" data-metric="' +
          escapeHtml(a.metricName || "") +
          '">' +
          "<td>" +
          escapeHtml(a.alarmName || "") +
          "</td>" +
          '<td><span class="cw-alarm-state ' +
          stateClass +
          '">' +
          escapeHtml(a.state || "") +
          "</span></td>" +
          "<td>" +
          escapeHtml(a.metricLabel || "") +
          "</td>" +
          '<td class="cw-dimensions mono">' +
          escapeHtml(formatDimensions(a.dimensions)) +
          "</td>" +
          "<td>" +
          escapeHtml(a.comparisonOperator || "") +
          " " +
          escapeHtml(String(a.threshold != null ? a.threshold : "")) +
          "</td>" +
          "<td>" +
          escapeHtml(a.stateUpdatedAt || "") +
          "</td>" +
          "</tr>"
        );
      })
      .join("");

    cwAlarmsBody.querySelectorAll("tr[data-namespace]").forEach(function (row) {
      row.addEventListener("click", function () {
        fetchMetricByName(row.getAttribute("data-namespace"), row.getAttribute("data-metric"));
      });
    });
  }

  function fetchMetricByName(namespace, metric) {
    if (!namespace || !metric || !sessionId) return;
    if (cwMetricSelect) {
      cwMetricSelect.value = namespace + "|" + metric;
    }
    fetch(
      "/api/game/metrics?sessionId=" +
        encodeURIComponent(sessionId) +
        "&scenarioId=" +
        scenarioId +
        "&namespace=" +
        encodeURIComponent(namespace) +
        "&metric=" +
        encodeURIComponent(metric) +
        metricsQueryString()
    )
      .then(function (r) {
        return r.ok ? r.json() : null;
      })
      .then(function (data) {
        applyMetricQueryResult(data);
      })
      .catch(function () {});
  }

  function applyMetricQueryResult(data) {
    if (!data || !data.MetricDataResults || !data.MetricDataResults[0]) return;
    const row = data.MetricDataResults[0];
    const keyMap = {
      CPUUtilization: "cpu",
      mem_used_percent: "memory",
      DiskUtilization: "disk",
      HTTPCode_Target_5XX_Count: "http5xx",
      HTTPCode_ELB_502_Count: "http5xx",
      HTTPCode_ELB_503_Count: "http5xx",
      TargetConnectionErrorCount: "http5xx",
      TargetResponseTime: "responseTimeMs",
      DatabaseConnections: "dbConnections",
      UnHealthyHostCount: "unhealthyHostCount",
      HealthyHostCount: "healthyHostCount",
      RequestCount: "requestCount",
      Application5xxCount: "application5xxCount",
    };
    const key = keyMap[row.Label] || "cpu";
    const series = {};
    series[key] = row.Values || [];
    const ts = { default: row.Timestamps || [] };
    ts[key] = row.Timestamps || [];
    upsertCharts(series, ts, { merge: true, highlightKey: key });
    updateMetricLabelsFromSeries(key, row.Values);
  }

  function updateMetricLabelsFromSeries(key, values) {
    if (!values || !values.length) return;
    const last = values[values.length - 1];
    const idMap = {
      cpu: "metric-cpu",
      memory: "metric-memory",
      disk: "metric-disk",
      http5xx: "metric-http",
      responseTimeMs: "metric-latency",
      dbConnections: "metric-db",
    };
    const suffixMap = {
      cpu: "%",
      memory: "%",
      disk: "%",
      http5xx: "/min",
      responseTimeMs: "ms",
      dbConnections: "",
    };
    const el = document.getElementById(idMap[key]);
    if (el) {
      el.textContent = last + (suffixMap[key] || "");
    }
  }

  function setAwsTile(id, text) {
    const el = document.getElementById(id);
    if (!el || !text) return;
    el.textContent = text;
    el.className = "aws-status " + awsClassFor(text);
  }

  function awsClassFor(text) {
    const t = text.toLowerCase();
    if (t.includes("ok") || t.includes("healthy") || t.includes("available") && !t.includes("auth") && !t.includes("timeout")) {
      if (t.includes("unhealthy") || t.includes("error") || t.includes("critical") || t.includes("502") || t.includes("timeout") || t.includes("blocking")) {
        return "warn";
      }
      return "ok";
    }
    if (t.includes("alarm") || t.includes("critical") || t.includes("502") || t.includes("timeout") || t.includes("unhealthy")) {
      return t.includes("502") || t.includes("timeout") ? "warn" : "bad";
    }
    return "warn";
  }

  function applyReasoning(reasoning, timeline) {
    if (!reasoningPanel || !reasoning || !reasoning.available) {
      if (reasoningPanel) reasoningPanel.hidden = true;
      return;
    }
    reasoningPanel.hidden = false;
    if (reasoningGrade) {
      reasoningGrade.textContent =
        (reasoning.completenessPercent != null ? reasoning.completenessPercent + "% · " : "") +
        (reasoning.grade || "—");
    }
    if (reasoningPattern) {
      if (reasoning.realWorldPatternRevealed && reasoning.realWorldPattern) {
        reasoningPattern.textContent = reasoning.realWorldPattern;
        reasoningPattern.hidden = false;
      } else {
        reasoningPattern.textContent = "Hint L2 이후 또는 debrief에서 real-world 패턴이 공개됩니다.";
        reasoningPattern.hidden = false;
      }
    }
    if (reasoningSteps && Array.isArray(reasoning.steps)) {
      reasoningSteps.innerHTML = reasoning.steps
        .map(function (s) {
          const cls = s.satisfied ? "done" : "";
          return (
            "<li class=\"" +
            cls +
            "\">" +
            (s.satisfied ? "✓ " : "○ ") +
            escapeHtml(s.label || "") +
            "</li>"
          );
        })
        .join("");
    }
    if (reasoningTimeline && timeline && Array.isArray(timeline.events)) {
      reasoningTimeline.innerHTML = timeline.events
        .map(function (e) {
          return "<li>" + escapeHtml(e) + "</li>";
        })
        .join("");
    }
  }

  function renderDebrief(debrief) {
    if (!debriefPanel || !debrief) return;
    const r = debrief.reasoning || {};
    if (debriefGrade) {
      debriefGrade.textContent =
        "Inference grade: " +
        (r.grade || "—") +
        (r.completenessPercent != null ? " · " + r.completenessPercent + "% chain" : "");
    }
    if (debriefRca) {
      if (debrief.rcaMessage) {
        debriefRca.textContent = debrief.rcaMessage;
        debriefRca.classList.remove("hidden", "rca-complete", "rca-incomplete");
        debriefRca.classList.add(debrief.rcaComplete ? "rca-complete" : "rca-incomplete");
      } else {
        debriefRca.classList.add("hidden");
      }
    }
    if (debriefPattern) {
      debriefPattern.textContent = r.realWorldPattern || "";
    }
    if (debriefAlarmHistory && Array.isArray(debrief.alarmHistory)) {
      debriefAlarmHistory.innerHTML = debrief.alarmHistory.length
        ? debrief.alarmHistory
            .slice()
            .reverse()
            .map(function (h) {
              return (
                "<li><strong>" +
                escapeHtml(h.alarmName || "") +
                "</strong> " +
                escapeHtml(h.from || "—") +
                " → " +
                escapeHtml(h.to || "") +
                " @ " +
                escapeHtml(h.at || "") +
                "</li>"
              );
            })
            .join("")
        : "<li class=\"muted\">No alarm transitions recorded</li>";
    }
    if (debriefInsights && Array.isArray(debrief.insightsQueries)) {
      debriefInsights.innerHTML = debrief.insightsQueries.length
        ? debrief.insightsQueries
            .map(function (q) {
              return (
                "<li><code>" +
                escapeHtml((q.query || "").slice(0, 80)) +
                "</code> — " +
                escapeHtml(q.status || "") +
                " (" +
                (q.recordsMatched != null ? q.recordsMatched : 0) +
                " matched)</li>"
              );
            })
            .join("")
        : "<li class=\"muted\">No Insights queries run</li>";
    }
    renderDebriefDecisionPath(debrief);
    renderDebriefPathComparison(debrief);
    renderDebriefHypothesis(debrief);
  }

  function applyEvidence(evidence) {
    if (!evidencePanel) return;
    if (!evidence || !evidence.available) {
      evidencePanel.hidden = true;
      return;
    }
    evidencePanel.hidden = false;
    const first = evidence.firstLayerExamined || "—";
    const recommended = evidence.recommendedFirstLayer || "—";
    const layers = Array.isArray(evidence.layersExamined) ? evidence.layersExamined.join(", ") : "—";
    const noise = evidence.noiseRatio != null ? Math.round(evidence.noiseRatio * 100) + "%" : "—";
    if (evidenceSummary) {
      evidenceSummary.textContent =
        "First layer: " + first + " · Recommended: " + recommended + " · Examined: " + layers + " · Noise: " + noise;
    }
    if (evidenceWrongLayer) {
      if (evidence.wrongLayerFirst) {
        evidenceWrongLayer.classList.remove("hidden");
        evidenceWrongLayer.textContent =
          "⚠ Started at " + first + " — try " + recommended + " layer first for higher-signal clues.";
      } else {
        evidenceWrongLayer.classList.add("hidden");
        evidenceWrongLayer.textContent = "";
      }
    }
  }

  function renderDebriefPathComparison(debrief) {
    const pc = debrief && debrief.pathComparison;
    if (!debriefPathComparisonMsg || !pathComparisonGrid) return;
    if (!pc || !pc.available) {
      debriefPathComparisonMsg.textContent = "";
      pathComparisonGrid.innerHTML = "";
      return;
    }
    debriefPathComparisonMsg.textContent = pc.message || "";
    const ideal = Array.isArray(pc.idealSteps) ? pc.idealSteps : [];
    const player = Array.isArray(pc.playerInvestigations) ? pc.playerInvestigations : [];
    const idealHtml = ideal.length
      ? ideal
          .map(function (s) {
            const mark = s.satisfied ? "✓" : "○";
            return "<li>" + mark + " " + escapeHtml(s.label || s.id || "") + "</li>";
          })
          .join("")
      : '<li class="muted">No ideal steps</li>';
    const playerHtml = player.length
      ? player
          .map(function (cmd) {
            return "<li><code>" + escapeHtml(cmd) + "</code></li>";
          })
          .join("")
      : '<li class="muted">No investigations logged</li>';
    pathComparisonGrid.innerHTML =
      '<div class="path-col path-col-ideal"><h5>Recommended path</h5><ul>' +
      idealHtml +
      '</ul><p class="muted path-layer-note">First layer: ' +
      escapeHtml(pc.recommendedFirstLayer || "—") +
      "</p></div>" +
      '<div class="path-col path-col-player"><h5>Your path</h5><ul>' +
      playerHtml +
      '</ul><p class="muted path-layer-note">First layer: ' +
      escapeHtml(pc.playerFirstLayer || "—") +
      (pc.wrongLayerFirst ? ' <span class="path-wrong">(wrong layer first)</span>' : "") +
      "</p></div>";
  }

  function applyVerificationState(verification) {
    if (!incidentVerifyBanner) return;
    const awaiting = verification && verification.awaitingVerification;
    incidentVerifyBanner.classList.toggle("hidden", !awaiting);
    if (awaiting && incidentVerifyText) {
      const fixes = verification.fixStepsApplied != null ? verification.fixStepsApplied : 0;
      const verifs = verification.verificationsPerformed != null ? verification.verificationsPerformed : 0;
      incidentVerifyText.textContent =
        "이전 변경을 검증한 뒤 다음 수정을 적용하세요. (fixes " +
        fixes +
        " · verified " +
        verifs +
        ") — curl-test / localhost /health / target-health";
    }
  }

  function applyHypothesisWorkbench(workbench) {
    if (!hypothesisPanel || !hypothesisGrid) return;
    if (!workbench || !workbench.available || !Array.isArray(workbench.items) || !workbench.items.length) {
      hypothesisPanel.hidden = true;
      return;
    }
    hypothesisPanel.hidden = false;
    if (hypothesisFocusLabel) {
      hypothesisFocusLabel.textContent = workbench.focusedId
        ? "· focus: " + workbench.focusedId
        : "";
    }
    hypothesisGrid.innerHTML = workbench.items
      .map(function (item) {
        const st = item.state || "OPEN";
        const cls = item.focused ? " hypothesis-card focused" : " hypothesis-card";
        const root = item.rootCause ? ' <span class="muted">(root)</span>' : "";
        return (
          '<div class="' +
          cls.trim() +
          '"><span class="hyp-state hyp-state-' +
          escapeHtml(st) +
          '">' +
          escapeHtml(st.replace("_", " ")) +
          "</span><span><strong>" +
          escapeHtml(item.id || "") +
          "</strong> " +
          escapeHtml(item.label || "") +
          root +
          "</span></div>"
        );
      })
      .join("");
  }

  function renderDebriefHypothesis(debrief) {
    const summary = debrief && debrief.hypothesisSummary;
    if (!summary) return;
    if (debriefHypothesisMsg) {
      debriefHypothesisMsg.textContent = summary.message || "";
    }
    if (!debriefHypothesisList) return;
    const lines = [];
    if (Array.isArray(summary.ruledOutCorrectly) && summary.ruledOutCorrectly.length) {
      summary.ruledOutCorrectly.forEach(function (label) {
        lines.push("<li>✓ Ruled out: " + escapeHtml(label) + "</li>");
      });
    }
    if (Array.isArray(summary.missedToRuleOut) && summary.missedToRuleOut.length) {
      summary.missedToRuleOut.forEach(function (label) {
        lines.push('<li class="dec-unnecessary">○ Still open: ' + escapeHtml(label) + "</li>");
      });
    }
    if (summary.confirmedRoot) {
      lines.push("<li>Root cause: <strong>" + escapeHtml(summary.confirmedRoot) + "</strong></li>");
    }
    debriefHypothesisList.innerHTML = lines.length
      ? lines.join("")
      : "<li class=\"muted\">No hypothesis summary</li>";
  }

  function formatDeltaMs(ms) {
    if (ms == null || ms < 0) return "";
    if (ms < 1000) return "+" + ms + "ms";
    return "+" + (ms / 1000).toFixed(1) + "s";
  }

  function renderDecisionEventRow(e, full) {
    const kind = e.kind || "META";
    const cls = e.unnecessary ? " dec-unnecessary" : "";
    const tags =
      e.tagsAdded && e.tagsAdded.length
        ? ' <span class="muted">tags: ' + escapeHtml(e.tagsAdded.join(", ")) + "</span>"
        : "";
    const cmd = e.command && full ? ' <code class="dec-cmd">' + escapeHtml(e.command) + "</code>" : "";
    const delta = e.deltaMs != null ? ' <span class="muted">' + formatDeltaMs(e.deltaMs) + "</span>" : "";
    const sim = e.atSimMinute != null ? ' <span class="muted">T+' + e.atSimMinute + "m</span>" : "";
    const mislead = e.misleading ? ' <span class="dec-misleading">misleading</span>' : "";
    const eq =
      e.evidenceQuality && full
        ? ' <span class="dec-eq dec-eq-' + escapeHtml(e.evidenceQuality) + '">' + escapeHtml(e.evidenceQuality) + "</span>"
        : e.misleading && !full
          ? ' <span class="dec-misleading">⚠</span>'
          : "";
    return (
      '<li class="' +
      cls +
      '"><span class="dec-kind dec-kind-' +
      escapeHtml(kind) +
      '">' +
      escapeHtml(kind) +
      "</span>" +
      escapeHtml(e.label || "") +
      tags +
      cmd +
      delta +
      sim +
      mislead +
      eq +
      "</li>"
    );
  }

  function applyDecisionLog(decisionLog) {
    if (!decisionLogList) return;
    const events = decisionLog && Array.isArray(decisionLog.events) ? decisionLog.events : [];
    if (decisionLogCount) {
      const total = decisionLog && decisionLog.totalEvents != null ? decisionLog.totalEvents : events.length;
      decisionLogCount.textContent = total ? "(" + total + ")" : "";
    }
    if (!events.length) {
      decisionLogList.innerHTML = '<li class="muted">Commands and checks will appear here…</li>';
      return;
    }
    decisionLogList.innerHTML = events.map(function (e) {
      return renderDecisionEventRow(e, false);
    }).join("");
    if (decisionLogPanel && decisionLogPanel.open) {
      decisionLogList.scrollTop = decisionLogList.scrollHeight;
    }
  }

  function renderDebriefDecisionPath(debrief) {
    const dl = debrief && debrief.decisionLog;
    if (!dl) return;
    const pm = dl.pathMetrics || {};
    if (debriefPathMetrics) {
      const parts = [];
      if (pm.timeToFirstInvestigationMs != null) {
        parts.push("first check " + formatDeltaMs(pm.timeToFirstInvestigationMs));
      }
      if (pm.timeToFirstFixMs != null) {
        parts.push("first fix " + formatDeltaMs(pm.timeToFirstFixMs));
      }
      if (pm.investigationCommandCount != null) {
        parts.push(pm.investigationCommandCount + " investigates");
      }
      if (pm.fixCommandCount != null) {
        parts.push(pm.fixCommandCount + " fixes");
      }
      if (pm.blockedAttemptCount != null && pm.blockedAttemptCount > 0) {
        parts.push(pm.blockedAttemptCount + " blocked");
      }
      debriefPathMetrics.textContent = parts.length ? parts.join(" · ") : "No path metrics recorded.";
    }
    const assumptions = dl.unnecessaryAssumptions;
    if (debriefAssumptions) {
      if (assumptions && assumptions.length) {
        debriefAssumptions.classList.remove("hidden");
        debriefAssumptions.innerHTML = assumptions
          .map(function (a) {
            return "<li>⚠ " + escapeHtml(a) + "</li>";
          })
          .join("");
      } else {
        debriefAssumptions.classList.add("hidden");
        debriefAssumptions.innerHTML = "";
      }
    }
    if (debriefDecisionLog && Array.isArray(dl.events)) {
      debriefDecisionLog.innerHTML = dl.events.length
        ? dl.events
            .map(function (e) {
              return renderDecisionEventRow(e, true);
            })
            .join("")
        : "<li class=\"muted\">No decisions logged</li>";
    }
  }

  function applyRecentChanges(recentChanges) {
    if (!recentChangesPanel || !recentChangesList) return;
    const rows = recentChanges && Array.isArray(recentChanges.changes) ? recentChanges.changes : [];
    if (!rows.length) {
      recentChangesPanel.hidden = true;
      recentChangesList.innerHTML = "";
      return;
    }
    recentChangesPanel.hidden = false;
    recentChangesList.innerHTML = rows
      .map(function (row) {
        return "<li>" + escapeHtml(row.label || "") + "</li>";
      })
      .join("");
  }

  function updateIncidentPagerBanner(ui) {
    if (!incidentAlarmSummary) return;
    let firing = 0;
    if (ui && ui.alarms && Array.isArray(ui.alarms)) {
      firing = ui.alarms.filter(function (a) {
        return a.state === "ALARM";
      }).length;
    }
    if (firing > 0) {
      incidentAlarmSummary.textContent =
        firing + " alarm" + (firing > 1 ? "s" : "") + " firing · PagerDuty-style alert";
    } else if (ui && ui.cloudWatchAlarm) {
      incidentAlarmSummary.textContent = ui.cloudWatchAlarm;
    } else {
      incidentAlarmSummary.textContent = "Monitoring CloudWatch alarms";
    }
  }

  function jumpToCloudWatch() {
    document.querySelectorAll(".nav-item").forEach(function (btn) {
      btn.classList.toggle("active", btn.dataset.panel === "monitoring");
    });
    document.querySelectorAll(".panel").forEach(function (p) {
      p.classList.toggle("active", p.id === "panel-monitoring");
    });
    setMonitorMode("dashboards");
    fetchGameState();
  }

  function setMonitorMode(mode) {
    monitorMode = mode;
    document.querySelectorAll(".cw-monitor-subtab").forEach(function (btn) {
      btn.classList.toggle("active", btn.dataset.cwMode === mode);
    });
    if (cwDashboardView) cwDashboardView.hidden = mode !== "dashboards";
    if (cwMetricsView) cwMetricsView.hidden = mode !== "metrics";
    if (mode === "metrics") {
      resizeCharts();
    }
  }

  function widgetStateClass(state) {
    if (state === "alarm" || state === "ALARM") return "dw-alarm";
    if (state === "warn" || state === "INSUFFICIENT_DATA") return "dw-warn";
    return "dw-ok";
  }

  function metricDisplayLabel(w) {
    if (w.namespace && w.metricName) {
      return w.namespace + " · " + w.metricName;
    }
    return w.internalKey || "";
  }

  function metricSuffix(key) {
    const map = {
      cpu: "%",
      memory: "%",
      disk: "%",
      http5xx: "",
      responseTimeMs: " ms",
      dbConnections: "",
      requestCount: "",
      unhealthyHostCount: "",
      healthyHostCount: "",
      rdsCpu: "%",
      natBytesOut: " B",
    };
    return map[key] || "";
  }

  function alarmBadgeClass(state) {
    if (state === "ALARM") return "dw-badge-alarm";
    if (state === "INSUFFICIENT_DATA") return "dw-badge-insufficient";
    return "dw-badge-ok";
  }

  function renderDashboard(dashboard) {
    if (!cwDashboardGrid || !dashboard) return;
    if (cwDashboardName) {
      cwDashboardName.textContent = dashboard.dashboardName || "Operations";
    }
    if (cwDashboardDesc) {
      cwDashboardDesc.textContent = dashboard.description || "";
    }
    const widgets = dashboard.widgets || [];
    if (!widgets.length) {
      cwDashboardGrid.innerHTML = '<p class="muted">No widgets</p>';
      return;
    }
    cwDashboardGrid.innerHTML = widgets
      .map(function (w, idx) {
        const cls = widgetStateClass(w.state);
        let head =
          '<div class="dw-widget-head">' +
          '<span class="dw-widget-title">' +
          escapeHtml(w.title || "") +
          "</span>";
        if (w.type === "alarm") {
          head +=
            '<span class="dw-badge ' +
            alarmBadgeClass(w.state) +
            '">' +
            escapeHtml(w.state || "OK") +
            "</span>";
        }
        head += "</div>";
        let body = "";
        if (w.type === "metric") {
          body =
            '<div class="dw-widget-sub">' +
            escapeHtml(metricDisplayLabel(w)) +
            "</div>" +
            '<div class="dw-widget-chart"><canvas id="dw-spark-' +
            idx +
            '"></canvas></div>' +
            '<div class="dw-widget-stat">' +
            escapeHtml(String(w.currentValue != null ? w.currentValue : "—")) +
            escapeHtml(metricSuffix(w.internalKey)) +
            "</div>";
        } else if (w.type === "alarm") {
          body =
            (w.metricLabel
              ? '<div class="dw-widget-sub">' + escapeHtml(w.metricLabel) + "</div>"
              : "") +
            (w.currentValue != null
              ? '<div class="dw-widget-meta">Value: ' +
                escapeHtml(String(w.currentValue)) +
                " · Threshold: " +
                escapeHtml(String(w.threshold != null ? w.threshold : "—")) +
                "</div>"
              : "");
        } else if (w.type === "crossgraph") {
          body = '<div class="dw-widget-chart dw-cross"><canvas id="dw-chart-' + idx + '"></canvas></div>';
        } else if (w.type === "logs") {
          body =
            '<div class="dw-logs-link">View in CloudWatch Logs →</div>' +
            (w.logGroup
              ? '<div class="dw-widget-sub">' + escapeHtml(w.logGroup) + "</div>"
              : "");
        } else if (w.type === "text") {
          body = '<div class="dw-runbook">' + escapeHtml(w.text || "") + "</div>";
        }
        return (
          '<button type="button" class="dw-widget ' +
          cls +
          " dw-type-" +
          escapeHtml(w.type || "") +
          '" data-dw-type="' +
          escapeHtml(w.type || "") +
          '" data-dw-idx="' +
          idx +
          '">' +
          head +
          body +
          "</button>"
        );
      })
      .join("");

    Object.keys(dashboardCharts).forEach(function (k) {
      if (dashboardCharts[k]) dashboardCharts[k].destroy();
    });
    Object.keys(dashboardCharts).forEach(function (k) {
      delete dashboardCharts[k];
    });

    widgets.forEach(function (w, idx) {
      if (typeof Chart === "undefined") return;
      if (w.type === "metric" && w.sparkline && w.sparkline.length) {
        const canvas = document.getElementById("dw-spark-" + idx);
        if (!canvas) return;
        const color =
          w.state === "alarm" ? "#d13212" : w.state === "warn" ? "#ff9900" : "#0073bb";
        dashboardCharts["spark-" + idx] = new Chart(canvas, {
          type: "line",
          data: {
            labels: w.sparkline.map(function (_, i) {
              return i;
            }),
            datasets: [
              {
                data: w.sparkline,
                borderColor: color,
                backgroundColor: color + "22",
                fill: true,
                tension: 0.35,
                pointRadius: 0,
                borderWidth: 2,
              },
            ],
          },
          options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: { x: { display: false }, y: { display: false } },
          },
        });
      }
      if (w.type === "crossgraph" && w.series) {
        const canvas = document.getElementById("dw-chart-" + idx);
        if (!canvas) return;
        const colors = ["#d13212", "#8456ce", "#0073bb"];
        const datasets = w.series.map(function (line, i) {
          return {
            label: line.internalKey,
            data: line.sparkline || [],
            borderColor: colors[i % colors.length],
            tension: 0.25,
            pointRadius: 0,
          };
        });
        dashboardCharts["dw-" + idx] = new Chart(canvas, {
          type: "line",
          data: {
            labels: (w.series[0] && w.series[0].sparkline || []).map(function (_, i) {
              return i;
            }),
            datasets: datasets,
          },
          options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: true, labels: { boxWidth: 8, font: { size: 9 } } } },
            scales: { x: { display: false }, y: { display: false } },
          },
        });
      }
    });

    cwDashboardGrid.querySelectorAll(".dw-widget").forEach(function (card) {
      card.addEventListener("click", function () {
        const idx = parseInt(card.getAttribute("data-dw-idx"), 10);
        const w = widgets[idx];
        if (!w) return;
        if (w.type === "metric" && w.namespace && w.metricName) {
          setMonitorMode("metrics");
          fetchMetricByName(w.namespace, w.metricName);
        } else if (w.type === "alarm" && w.alarmName) {
          const row = cwAlarmsBody && cwAlarmsBody.querySelector("tr");
          if (cwAlarmsBody) {
            cwAlarmsBody.querySelectorAll("tr").forEach(function (tr) {
              tr.classList.remove("alarm-row-highlight");
              if (tr.textContent.indexOf(w.alarmName) >= 0) {
                tr.classList.add("alarm-row-highlight");
                tr.scrollIntoView({ block: "nearest", behavior: "smooth" });
              }
            });
          }
        } else if (w.type === "logs") {
          document.querySelector('#sidebar-nav .nav-item[data-panel="logs"]')?.click();
          setLogsMode("insights");
          if (w.logGroup && cwInsightsGroup) {
            cwInsightsGroup.value = w.logGroup;
            selectedLogGroup = w.logGroup;
          }
          if (w.logsPreset && cwInsightsQuery && DASHBOARD_LOG_PRESETS[w.logsPreset]) {
            cwInsightsQuery.value = DASHBOARD_LOG_PRESETS[w.logsPreset];
          }
          runInsightsQuery();
        } else if (w.type === "crossgraph") {
          setMonitorMode("metrics");
          resizeCharts();
        }
      });
    });
  }

  function applyGameState(data) {
    if (!data) return;
    if (data.dashboard) {
      renderDashboard(data.dashboard);
    }
    if (data.metrics) updateMetricLabels(data.metrics);
    if (data.series) upsertCharts(data.series, data.seriesTimestamps);
    if (data.observability) {
      if (data.observability.catalog) populateMetricCatalog(data.observability.catalog);
      if (cwSimClock && data.observability.simulationClock) {
        const tr = data.observability.timeRange;
        const end = tr && tr.end ? tr.end : data.observability.simulationClock;
        const start = tr && tr.start ? tr.start : end;
        cwSimClock.textContent = start + " – " + end + " UTC · T+" + data.observability.simulationMinute + "m";
      }
    }
    if (data.cloudWatchLogs) {
      renderLogGroups(data.cloudWatchLogs);
    }
    if (data.browserStatus) setBrowserStatus(data.browserStatus);
    if (typeof data.score === "number") setScore(data.score);
    if (data.ui) applyUiState(data.ui);
    applyReasoning(data.reasoning, data.timeline);
    applyVerificationState(data.verification);
    applyRecentChanges(data.recentChanges);
    applyDecisionLog(data.decisionLog);
    applyEvidence(data.evidence);
    const wb = data.hypothesisWorkbench || (data.reasoning && data.reasoning.hypothesisWorkbench);
    applyHypothesisWorkbench(wb);
    if (data.debrief) {
      renderDebrief(data.debrief);
    }
    if (data.monitoringSummary && monitoringSummary) {
      monitoringSummary.textContent = data.monitoringSummary;
    }
    if (data.resolved) {
      setIncidentResolved(true);
    }
  }

  function fetchGameState() {
    if (!sessionId) return Promise.resolve();
    return fetch(
      "/api/game/state?sessionId=" +
        encodeURIComponent(sessionId) +
        "&scenarioId=" +
        scenarioId +
        metricsQueryString()
    )
      .then(function (r) {
        if (!r.ok) {
          return r.json().then(function (body) {
            return null;
          }).catch(function () {
            return null;
          });
        }
        return r.json();
      })
      .then(function (data) {
        applyGameState(data);
      })
      .catch(function () {});
  }

  document.getElementById("log-refresh")?.addEventListener("click", function () {
    fetchGameState().then(function () {
      fetchLogEvents(true);
    });
  });

  cwLogStream?.addEventListener("change", function () {
    selectedLogStream = cwLogStream.value;
    fetchLogEvents(true);
  });

  cwLogFilter?.addEventListener("keydown", function (e) {
    if (e.key === "Enter") {
      fetchLogEvents(false);
    }
  });

  cwLogLive?.addEventListener("change", function () {
    if (cwLogLive.checked && logsMode === "streams") {
      startLogsPoll();
    } else {
      stopLogsPoll();
    }
  });

  document.querySelectorAll(".cw-monitor-subtab").forEach(function (btn) {
    btn.addEventListener("click", function () {
      setMonitorMode(btn.dataset.cwMode || "dashboards");
    });
  });
  setMonitorMode("dashboards");

  document.querySelectorAll(".cw-logs-subtab").forEach(function (btn) {
    btn.addEventListener("click", function () {
      setLogsMode(btn.dataset.logsMode || "streams");
      if (btn.dataset.logsMode === "insights") {
        fetchGameState();
      }
    });
  });

  document.querySelectorAll("[data-insights-preset]").forEach(function (btn) {
    btn.addEventListener("click", function () {
      const key = btn.getAttribute("data-insights-preset");
      if (cwInsightsQuery && INSIGHTS_PRESETS[key]) {
        cwInsightsQuery.value = INSIGHTS_PRESETS[key];
      }
    });
  });

  cwInsightsRun?.addEventListener("click", runInsightsQuery);

  cwInsightsGroup?.addEventListener("change", function () {
    selectedLogGroup = cwInsightsGroup.value;
  });

  [cwRange, cwPeriod, cwStatistic].forEach(function (el) {
    el?.addEventListener("change", fetchGameState);
  });

  cwMetricSelect?.addEventListener("change", function () {
    const val = cwMetricSelect.value;
    if (!val) {
      document.querySelectorAll(".chart-card").forEach(function (c) {
        c.classList.remove("chart-highlight");
      });
      fetchGameState();
      return;
    }
    const parts = val.split("|");
    if (parts.length !== 2) return;
    fetchMetricByName(parts[0], parts[1]);
  });

  document.querySelectorAll(".hint-btn").forEach(function (btn) {
    btn.addEventListener("click", function () {
      const level = parseInt(btn.dataset.hintLevel, 10);
      const penalty = level === 1 ? 50 : level === 2 ? 100 : 150;
      applyScoreDelta(-penalty);
      if (sessionId) {
        fetch(
          "/api/game/hint?sessionId=" +
            encodeURIComponent(sessionId) +
            "&scenarioId=" +
            scenarioId +
            "&level=" +
            level,
          { method: "POST" }
        )
          .then(function (r) {
            return r.ok ? r.json() : null;
          })
          .then(function (body) {
            if (body && body.reasoning) {
              applyReasoning(body.reasoning, null);
            }
          })
          .catch(function () {});
      }
      const reveal = document.getElementById("hint-reveal");
      const tpl = document.querySelector(
        '#hint-templates .hint-template[data-hint-level="' + level + '"]'
      );
      if (reveal && tpl) {
        const action = tpl.querySelector(".hint-action-text")?.textContent || "";
        const rationale = tpl.querySelector(".hint-rationale-text")?.textContent || "";
        reveal.classList.remove("hidden");
        reveal.innerHTML =
          '<div class="hint-reveal-head">Hint ' +
          level +
          " <span class=\"hint-penalty\">−" +
          penalty +
          " pts</span></div>" +
          '<p class="hint-action"><span class="hint-label">이렇게 보세요</span> ' +
          escapeHtml(action) +
          "</p>" +
          '<p class="hint-rationale"><span class="hint-label">왜?</span> ' +
          escapeHtml(rationale) +
          "</p>";
      }
      btn.disabled = true;
    });
  });

  incidentCloudWatchJump?.addEventListener("click", jumpToCloudWatch);

  function escapeHtml(text) {
    const div = document.createElement("div");
    div.textContent = text;
    return div.innerHTML;
  }

  renderBrowser(browserStatus);
  renderScenarioPlaybook();
  fetchGameState();

  function renderScenarioPlaybook() {
    const host = document.getElementById("scenario-playbook-body");
    const book = window.CloudOpsGameData?.playbookForScenario?.(scenarioId);
    if (!host || !book) {
      if (host) host.textContent = "이 시나리오용 플레이북이 없습니다.";
      return;
    }
    const inv = book.investigate || [];
    host.innerHTML =
      "<p><strong>조사</strong></p><ul>" +
      inv.map(function (c) {
        return "<li><code>" + c + "</code></li>";
      }).join("") +
      "</ul><p><strong>해결</strong></p><p><code>" +
      book.fix +
      "</code></p>";
  }

  function refreshLogsIfActive() {
    const logsPanel = document.getElementById("panel-logs");
    if (logsPanel && logsPanel.classList.contains("active") && logsMode === "streams") {
      fetchLogEvents(true);
    }
  }

  window.CloudOpsGame = {
    applyScoreDelta: applyScoreDelta,
    setScore: setScore,
    setBrowserStatus: setBrowserStatus,
    setIncidentResolved: setIncidentResolved,
    refreshState: fetchGameState,
    refreshLogs: refreshLogsIfActive,
    updateMetrics: function () {
      fetchGameState();
    },
  };
})();
