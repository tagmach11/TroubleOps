(function () {
  const input = document.getElementById("terminal-input");
  const output = document.getElementById("terminal-output");
  const screen = document.getElementById("terminal-screen");
  if (!input || !output) return;

  const body = document.body;
  const scenarioId = parseInt(body.dataset.scenarioId, 10);
  let sessionId = body.dataset.sessionId || "";
  const historyKey = "cloudops-history-" + scenarioId;

  let history = loadHistory();
  let historyIndex = history.length;
  let busy = false;
  let tabCycle = { matches: [], index: 0, prefix: "" };

  const completions = window.CloudOpsGameData?.TAB_COMPLETIONS || ["help", "clear"];

  function loadHistory() {
    try {
      const raw = sessionStorage.getItem(historyKey);
      if (raw) return JSON.parse(raw);
    } catch (e) {
      /* ignore */
    }
    return [];
  }

  function saveHistory() {
    try {
      sessionStorage.setItem(historyKey, JSON.stringify(history.slice(-100)));
    } catch (e) {
      /* ignore */
    }
  }

  function appendLine(text, className) {
    const div = document.createElement("div");
    div.className = "terminal-line " + (className || "out");
    div.textContent = text;
    if (className === "rec-cmd") {
      div.title = "클릭하면 입력창에 불러옵니다";
      div.addEventListener("click", function () {
        input.value = text.replace(/^\s*›\s*/, "").trim();
        input.focus();
      });
    }
    output.appendChild(div);
    screen.scrollTop = screen.scrollHeight;
  }

  function appendCommand(cmd) {
    appendLine("cloudops@web-server:~$ " + cmd, "cmd");
  }

  function setBusy(on) {
    busy = on;
    input.disabled = on;
    screen.classList.toggle("terminal-busy", on);
  }

  async function executeCommand(cmd) {
    const trimmed = cmd.trim();
    if (!trimmed) return;

    if (trimmed === "clear") {
      output.innerHTML = "";
      return;
    }

    if (busy) return;

    appendCommand(trimmed);
    setBusy(true);
    const waitId = "wait-" + Date.now();
    appendLine("…", "out");

    try {
      const res = await fetch("/api/terminal/execute", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          scenarioId: scenarioId,
          command: trimmed,
          sessionId: sessionId,
        }),
      });

      const last = output.lastChild;
      if (last && last.textContent === "…") last.remove();

      if (!res.ok) {
        let errText = "Error: server returned " + res.status;
        try {
          const errJson = await res.json();
          if (errJson.error) errText = errJson.error;
        } catch (e) {
          /* ignore */
        }
        appendLine(errText, "err");
        return;
      }
      const data = await res.json();
      if (data.output) {
        data.output.split("\n").forEach(function (line) {
          const cls = line.startsWith("  › ") ? "rec-cmd" : "out";
          appendLine(line, cls);
        });
      }
      if (data.scoreDelta != null && data.scoreDelta !== 0 && window.CloudOpsGame?.applyScoreDelta) {
        window.CloudOpsGame.applyScoreDelta(data.scoreDelta);
      }
      if (typeof data.currentScore === "number" && window.CloudOpsGame?.setScore) {
        window.CloudOpsGame.setScore(data.currentScore);
      }
      if (data.newlyResolved && data.message) {
        if (window.CloudOpsGame?.setIncidentResolved) {
          window.CloudOpsGame.setIncidentResolved(true);
        }
        appendLine(data.message + " — 장애 해결됨", "out resolved-msg");
      }
      if (data.browserStatus && window.CloudOpsGame?.setBrowserStatus) {
        window.CloudOpsGame.setBrowserStatus(data.browserStatus);
      }
      if (window.CloudOpsGame?.refreshState) {
        window.CloudOpsGame.refreshState();
      }
      if (window.CloudOpsGame?.refreshLogs) {
        window.CloudOpsGame.refreshLogs();
      }
    } catch (e) {
      appendLine("Network error: " + e.message, "err");
    } finally {
      setBusy(false);
    }
  }

  function matchingCompletions(prefix) {
    const p = prefix.toLowerCase();
    return completions.filter(function (c) {
      return c.toLowerCase().startsWith(p) && c.toLowerCase() !== p;
    });
  }

  function applyCompletion(match, parts) {
    if (parts.length <= 1) {
      input.value = match + (match.indexOf(" ") > -1 ? "" : " ");
    } else {
      const segs = match.split(" ");
      parts[parts.length - 1] = segs[segs.length - 1];
      input.value = parts.join(" ") + " ";
    }
  }

  input.addEventListener("keydown", function (e) {
    if (e.key === "Enter") {
      const cmd = input.value;
      if (cmd.trim()) {
        history.push(cmd);
        historyIndex = history.length;
        saveHistory();
      }
      input.value = "";
      tabCycle = { matches: [], index: 0, prefix: "" };
      executeCommand(cmd);
      e.preventDefault();
      return;
    }

    if (e.ctrlKey && (e.key === "l" || e.key === "L")) {
      e.preventDefault();
      output.innerHTML = "";
      return;
    }

    if (e.ctrlKey && e.key === "c") {
      e.preventDefault();
      input.value = "";
      appendLine("^C", "err");
      return;
    }

    if (e.key === "ArrowUp") {
      e.preventDefault();
      if (history.length === 0) return;
      if (historyIndex <= 0) historyIndex = 0;
      else historyIndex -= 1;
      input.value = history[historyIndex] || "";
      return;
    }

    if (e.key === "ArrowDown") {
      e.preventDefault();
      if (historyIndex >= history.length - 1) {
        historyIndex = history.length;
        input.value = "";
      } else {
        historyIndex += 1;
        input.value = history[historyIndex] || "";
      }
      return;
    }

    if (e.key === "Tab") {
      e.preventDefault();
      const val = input.value;
      const parts = val.split(/\s+/);
      const prefix = parts[parts.length - 1];
      if (tabCycle.prefix !== prefix) {
        tabCycle.matches = matchingCompletions(prefix);
        tabCycle.index = 0;
        tabCycle.prefix = prefix;
      }
      if (tabCycle.matches.length === 0) return;
      const match = tabCycle.matches[tabCycle.index % tabCycle.matches.length];
      tabCycle.index += 1;
      applyCompletion(match, parts);
    }
  });

  screen.addEventListener("click", function () {
    input.focus();
  });
  input.focus();

  appendLine("TroubleOps CloudShell · help 로 명령 목록 · ↑↓ 이전 명령", "out");

  window.CloudOpsTerminal = { appendLine: appendLine, executeCommand: executeCommand };
})();
