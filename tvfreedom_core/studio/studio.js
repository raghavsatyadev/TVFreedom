(() => {
  const csrfMeta = document.querySelector('meta[name="csrf-token"]');
  const T = csrfMeta ? csrfMeta.getAttribute("content") || "" : "";
  const SAMPLES = window.TVFREEDOM_SAMPLES || {};

  const editor = document.getElementById("a2ui");
  const badge = document.getElementById("jsonBadge");
  const statBytes = document.getElementById("statBytes");
  const statKeys = document.getElementById("statKeys");
  const statRtt = document.getElementById("statRtt");
  const stBox = document.getElementById("st");
  const stText = document.getElementById("stText");
  const stTime = document.getElementById("stTime");
  const img = document.getElementById("img");
  const emptyState = document.getElementById("emptyState");
  const frameMeta = document.getElementById("frameMeta");
  const pushBtn = document.getElementById("pushBtn");
  const shotBtn = document.getElementById("shotBtn");
  const formatBtn = document.getElementById("formatBtn");
  const undoSampleBtn = document.getElementById("undoSampleBtn");
  const showOnTv = document.getElementById("showOnTv");
  const themeBtn = document.getElementById("themeBtn");

  let busy = false;
  let lastBlobUrl = null;
  let lastShotTime = "";
  let prevSampleText = null;
  let activeSampleText = null;

  function fmtBytes(n) { return n < 1024 ? n + " B" : (n / 1024).toFixed(1) + " KB"; }

  function setStatus(msg, kind = "neutral") {
    stBox.classList.remove("is-error", "is-ok");
    if (kind === "error") {
      stBox.classList.add("is-error");
      stBox.setAttribute("role", "alert");
      stBox.setAttribute("aria-live", "assertive");
    } else {
      if (kind === "ok") stBox.classList.add("is-ok");
      stBox.setAttribute("role", "status");
      stBox.setAttribute("aria-live", "polite");
    }
    stText.textContent = msg;
    stTime.textContent = new Date().toLocaleTimeString();
  }

  function setBusy(on) {
    busy = on;
    pushBtn.disabled = on;
    shotBtn.disabled = on;
  }

  function countComponents(parsed) {
    const msgs = Array.isArray(parsed) ? parsed : (parsed && typeof parsed === "object" ? [parsed] : []);
    let n = 0;
    for (const m of msgs) {
      if (m && typeof m === "object") {
        if (m.createSurface && Array.isArray(m.createSurface.components)) n += m.createSurface.components.length;
        if (m.updateComponents && Array.isArray(m.updateComponents.components)) n += m.updateComponents.components.length;
      }
    }
    return n;
  }

  function inspectJson() {
    const raw = editor.value.trim();
    statBytes.textContent = fmtBytes(new TextEncoder().encode(raw).length);
    if (!raw) {
      badge.className = "pill-badge caution tnum";
      badge.textContent = "Empty draft";
      statKeys.textContent = "0";
      return;
    }
    try {
      const parsed = JSON.parse(raw);
      statKeys.textContent = String(countComponents(parsed));
      badge.className = "pill-badge tnum";
      badge.textContent = "Valid JSON";
    } catch (_) {
      badge.className = "pill-badge error tnum";
      badge.textContent = "Syntax error";
      statKeys.textContent = "—";
    }
  }

  function loadSample(name, recordUndo = true) {
    if (!SAMPLES[name]) return;
    const nextText = JSON.stringify(SAMPLES[name], null, 2);
    if (recordUndo && editor.value.trim() && editor.value !== activeSampleText) {
      prevSampleText = editor.value;
      undoSampleBtn.hidden = false;
    }
    editor.value = nextText;
    activeSampleText = nextText;
    inspectJson();
  }

  function undoSample() {
    if (prevSampleText === null) return;
    editor.value = prevSampleText;
    prevSampleText = null;
    activeSampleText = null;
    undoSampleBtn.hidden = true;
    inspectJson();
    setStatus("Restored previous draft.");
  }

  function formatJson() {
    try {
      editor.value = JSON.stringify(JSON.parse(editor.value), null, 2);
      inspectJson();
    } catch (e) {
      setStatus("Cannot format: " + e.message, "error");
    }
  }

  async function captureFrame() {
    frameMeta.textContent = "Capturing screenshot…";
    try {
      const r = await fetch("/api/screenshot", {
        method: "GET",
        headers: { "X-CSRF-Token": T },
        cache: "no-store",
      });
      if (!r.ok) {
        const err = (await r.text()).trim() || ("HTTP " + r.status);
        if (img.style.display === "block") {
          img.classList.add("is-stale");
          frameMeta.textContent = "Capture failed (" + err + ") · showing " + lastShotTime;
        } else {
          frameMeta.textContent = "Capture failed: " + err;
        }
        return false;
      }
      const blob = await r.blob();
      const nextUrl = URL.createObjectURL(blob);
      img.onload = () => {
        if (lastBlobUrl && lastBlobUrl !== nextUrl) URL.revokeObjectURL(lastBlobUrl);
        lastBlobUrl = nextUrl;
        emptyState.style.display = "none";
        img.style.display = "block";
        img.classList.remove("is-stale");
        lastShotTime = new Date().toLocaleTimeString();
        frameMeta.textContent = img.naturalWidth + "×" + img.naturalHeight + " · " + lastShotTime;
      };
      img.onerror = () => {
        URL.revokeObjectURL(nextUrl);
        if (img.style.display === "block") {
          img.classList.add("is-stale");
          frameMeta.textContent = "Invalid image · showing " + lastShotTime;
        } else {
          frameMeta.textContent = "Screenshot unavailable";
        }
      };
      img.src = nextUrl;
      return true;
    } catch (e) {
      const msg = e && e.message ? e.message : "server unreachable";
      if (img.style.display === "block") {
        img.classList.add("is-stale");
        frameMeta.textContent = "Capture failed (" + msg + ") · showing " + lastShotTime;
      } else {
        frameMeta.textContent = "Capture failed: " + msg;
      }
      return false;
    }
  }

  async function push() {
    if (busy) return;
    setBusy(true);
    const t0 = performance.now();
    setStatus("Pushing A2UI layout over ADB…");
    try {
      const show = showOnTv && showOnTv.checked ? "1" : "0";
      const r = await fetch("/api/a2ui?show=" + show, {
        method: "POST",
        headers: { "X-CSRF-Token": T, "Content-Type": "application/json; charset=utf-8" },
        body: editor.value,
      });
      statRtt.textContent = Math.round(performance.now() - t0) + " ms";
      const text = (await r.text()).trim() || ("HTTP " + r.status);
      if (!r.ok) {
        setStatus(text, "error");
        return;
      }
      setStatus(text, "ok");
      await captureFrame();
    } catch (e) {
      statRtt.textContent = Math.round(performance.now() - t0) + " ms";
      setStatus("Could not reach local studio server: " + (e && e.message ? e.message : "disconnected"), "error");
    } finally {
      setBusy(false);
    }
  }

  async function shot() {
    if (busy) return;
    setBusy(true);
    try {
      await captureFrame();
    } finally {
      setBusy(false);
    }
  }

  // Theme handling (respects system preference + remembers choice, with circular reveal).
  const THEME_KEY = "tvfreedom-studio-theme";
  const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)");
  const REVEAL_MS = 1000;
  const REVEAL_FEATHER = 36;
  const GROW_TO = 0.10, EASE_BACK = 0.02, GROW_END = 0.30, BACK_END = 0.55;
  let activeVt = null;
  let fallbackTimer = 0;

  function revealEase(n = 96) {
    const out = (u) => Math.sin((u * Math.PI) / 2);
    const io = (u) => (1 - Math.cos(u * Math.PI)) / 2;
    const pts = [];
    for (let i = 0; i <= n; i++) {
      const p = i / n;
      const v = p < GROW_END ? GROW_TO * out(p / GROW_END)
        : p < BACK_END ? GROW_TO - EASE_BACK * io((p - GROW_END) / (BACK_END - GROW_END))
        : (GROW_TO - EASE_BACK) + (1 - GROW_TO + EASE_BACK) * io((p - BACK_END) / (1 - BACK_END));
      pts.push((i === n ? 1 : v).toFixed(4));
    }
    return "linear(" + pts.join(",") + ")";
  }

  function applyTheme(next, persist = true) {
    document.documentElement.setAttribute("data-theme", next);
    themeBtn.textContent = next === "dark" ? "Light theme" : "Dark theme";
    if (persist) {
      try { localStorage.setItem(THEME_KEY, next); } catch (_) {}
    }
  }

  function endSwitch() {
    activeVt = null;
    clearTimeout(fallbackTimer);
    document.documentElement.classList.remove("theme-switching");
    const st = document.getElementById("vt-origin");
    if (st) st.remove();
  }

  function toggleTheme() {
    const root = document.documentElement;
    const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
    clearTimeout(fallbackTimer);
    if (activeVt) {
      try { activeVt.skipTransition(); } catch (_) {}
      activeVt = null;
    }
    if (!document.startViewTransition || reducedMotion.matches) {
      root.classList.remove("theme-switching");
      const stale = document.getElementById("vt-origin");
      if (stale) stale.remove();
      applyTheme(next);
      return;
    }
    const r = themeBtn.getBoundingClientRect();
    const x = r.left + r.width / 2, y = r.top + r.height / 2;
    const viewH = Math.max(innerHeight, root.clientHeight);
    const viewW = Math.max(innerWidth, root.clientWidth);
    const radius = Math.ceil(Math.hypot(Math.max(x, viewW - x), Math.max(y, viewH - y)));
    const cx = Math.round(x), cy = Math.round(y);
    let st = document.getElementById("vt-origin");
    if (!st) {
      st = document.createElement("style");
      st.id = "vt-origin";
      document.head.appendChild(st);
    }
    const end = radius + REVEAL_FEATHER;
    const grad = "radial-gradient(circle at " + cx + "px " + cy + "px,#000 calc(var(--vt-r) - " + REVEAL_FEATHER + "px),transparent var(--vt-r))";
    st.textContent = "@keyframes theme-reveal{from{--vt-r:0px}to{--vt-r:" + end + "px}}::view-transition-new(root){--vt-r:0px;-webkit-mask-image:" + grad + ";mask-image:" + grad + ";animation:theme-reveal " + REVEAL_MS + "ms " + revealEase() + " both}";
    root.classList.add("theme-switching");
    let applied = false;
    const applyOnce = () => {
      if (applied) return;
      applied = true;
      clearTimeout(fallbackTimer);
      applyTheme(next);
    };
    const vt = document.startViewTransition(applyOnce);
    activeVt = vt;
    fallbackTimer = setTimeout(() => {
      if (!applied && activeVt === vt) { applyOnce(); endSwitch(); }
    }, REVEAL_MS + 400);
    vt.finished.catch(() => {}).then(() => {
      if (activeVt === vt) endSwitch();
    });
  }

  // Init theme from storage or system preference.
  let savedTheme = null;
  try { savedTheme = localStorage.getItem(THEME_KEY); } catch (_) {}
  if (savedTheme === "dark" || savedTheme === "light") {
    applyTheme(savedTheme, false);
  } else {
    applyTheme(matchMedia("(prefers-color-scheme: light)").matches ? "light" : "dark", false);
  }

  document.querySelectorAll("[data-sample]").forEach((btn) => {
    btn.addEventListener("click", () => loadSample(btn.getAttribute("data-sample"), true));
  });
  formatBtn.addEventListener("click", formatJson);
  undoSampleBtn.addEventListener("click", undoSample);
  pushBtn.addEventListener("click", push);
  shotBtn.addEventListener("click", shot);
  themeBtn.addEventListener("click", toggleTheme);
  editor.addEventListener("input", inspectJson);
  document.addEventListener("keydown", (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key === "Enter") {
      e.preventDefault();
      push();
    }
  });
  loadSample("cinema", false);
})();
