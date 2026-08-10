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
  const logContent = document.getElementById("log-content");
  const cwBanner = document.getElementById("cw-alarm-banner");
  const monitoringSummary = document.getElementById("monitoring-summary");
  const urlBar = document.querySelector(".url-bar");
  const incidentAlert = document.getElementById("incident-alert");
  const incidentAlertTitle = document.getElementById("incident-alert-title");
  const incidentResolvedBadge = document.getElementById("incident-resolved-badge");
  const incidentPulseDot = document.getElementById("incident-pulse-dot");
  const incidentSeverityBadge = document.getElementById("incident-severity-badge");
  const incidentResolutionSummary = document.getElementById("incident-resolution-summary");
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
      } else if (btn.dataset.panel === "architecture") {
        fetchGameState();
        stopMonitorPoll();
      } else {
        stopMonitorPoll();
      }
    });
  });

  function startMonitorPoll() {
    stopMonitorPoll();
    monitorPollTimer = setInterval(fetchGameState, 4000);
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
    if (incidentPulseDot) {
      incidentPulseDot.classList.add("resolved-dot");
    }
    if (incidentIdEl && !/\s·\s*RESOLVED$/.test(incidentIdEl.textContent)) {
      incidentIdEl.textContent = incidentIdEl.textContent.replace(/\s*·\s*RESOLVED$/, "") + " · RESOLVED";
    }
  }

  function chartOptions() {
    return {
      responsive: true,
      maintainAspectRatio: false,
      animation: false,
      plugins: { legend: { display: false } },
      scales: {
        x: { display: false },
        y: {
          beginAtZero: true,
          grid: { color: "rgba(255,255,255,0.06)" },
          ticks: { color: "#8b949e", font: { size: 10 }, maxTicksLimit: 4 },
        },
      },
    };
  }

  function upsertCharts(series) {
    if (typeof Chart === "undefined" || !series) return;

    CHART_MAP.forEach(function (cfg) {
      const canvas = document.getElementById(cfg.id);
      if (!canvas) return;
      const data = series[cfg.seriesKey] || [];
      if (charts[cfg.id]) {
        charts[cfg.id].data.datasets[0].data = data.slice();
        charts[cfg.id].update("none");
        return;
      }
      charts[cfg.id] = new Chart(canvas, {
        type: "line",
        data: {
          labels: data.map(function (_, i) {
            return i;
          }),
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
        options: chartOptions(),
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

    if (ui.cloudWatchAlarm && cwBanner) {
      cwBanner.textContent = ui.cloudWatchAlarm;
      cwBanner.classList.toggle("ok", ui.cloudWatchAlarm.startsWith("OK"));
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

    if (ui.aws) {
      setAwsTile("aws-ec2-status", ui.aws.ec2);
      setAwsTile("aws-rds-status", ui.aws.rds);
      setAwsTile("aws-elb-status", ui.aws.elb);
      setAwsTile("aws-cw-status", ui.aws.cloudwatch);
      const cwDetail = document.getElementById("aws-cw-detail");
      if (cwDetail) cwDetail.textContent = ui.cloudWatchAlarm || "Alarms";
    }

    if (ui.browserUrl && urlBar) {
      urlBar.value = ui.browserUrl;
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
    if (reasoningPattern) reasoningPattern.textContent = reasoning.realWorldPattern || "";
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

  function applyGameState(data) {
    if (!data) return;
    if (data.metrics) updateMetricLabels(data.metrics);
    if (data.series) upsertCharts(data.series);
    if (data.logs && logContent) logContent.textContent = data.logs;
    if (data.browserStatus) setBrowserStatus(data.browserStatus);
    if (typeof data.score === "number") setScore(data.score);
    if (data.ui) applyUiState(data.ui);
    applyReasoning(data.reasoning, data.timeline);
    if (data.monitoringSummary && monitoringSummary) {
      monitoringSummary.textContent = data.monitoringSummary;
    }
    if (data.resolved) {
      setIncidentResolved(true);
    }
  }

  function fetchGameState() {
    if (!sessionId) return Promise.resolve();
    return fetch("/api/game/state?sessionId=" + encodeURIComponent(sessionId) + "&scenarioId=" + scenarioId)
      .then(function (r) {
        if (!r.ok) {
          return r.json().then(function (body) {
            if (body && body.error && logContent) {
              logContent.textContent = body.error;
            }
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

  document.getElementById("log-refresh")?.addEventListener("click", fetchGameState);

  document.querySelectorAll(".hint-btn").forEach(function (btn) {
    btn.addEventListener("click", function () {
      const level = parseInt(btn.dataset.hintLevel, 10);
      const penalty = level === 1 ? 50 : level === 2 ? 100 : 150;
      applyScoreDelta(-penalty);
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

  window.CloudOpsGame = {
    applyScoreDelta: applyScoreDelta,
    setScore: setScore,
    setBrowserStatus: setBrowserStatus,
    setIncidentResolved: setIncidentResolved,
    refreshState: fetchGameState,
    updateMetrics: function () {
      fetchGameState();
    },
  };
})();
