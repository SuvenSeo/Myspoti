/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

/**
 * The page a guest's phone loads: one file, its styles and script inline, no image but the
 * covers Spotify already serves, and nothing fetched but this server. It is built with the DOM
 * API and `textContent` throughout, so a song title or a guest's name can never be read as HTML.
 */
internal object PartyPage {
    fun html(code: String): String = PAGE.replace("__CODE__", code)

    private val PAGE = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="color-scheme" content="dark">
<meta name="theme-color" content="#0b0b0d">
<title>Spotless Party</title>
<style>
  *{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
  html,body{margin:0;min-height:100%;background:#0b0b0d;color:#f2f2f5;
    font:16px/1.4 -apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,Helvetica,Arial,sans-serif}
  body{padding:env(safe-area-inset-top) 0 env(safe-area-inset-bottom)}
  .wrap{max-width:560px;margin:0 auto;padding:16px}
  h1{font-size:20px;margin:0;letter-spacing:-.01em}
  .muted{color:#8a8a8e}
  .small{font-size:13px}
  .row{display:flex;align-items:center;gap:12px}
  .grow{flex:1;min-width:0}
  .ellipsis{white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
  .pill{display:inline-block;padding:5px 11px;border-radius:999px;background:#1c1c1f;
    border:1px solid #2a2a2e;font-size:13px;font-variant-numeric:tabular-nums}
  .card{background:#141416;border:1px solid #232327;border-radius:18px;padding:14px;margin-top:14px}
  .cover{width:76px;height:76px;border-radius:12px;object-fit:cover;background:#232327;flex:none}
  .cover.sm{width:48px;height:48px;border-radius:9px}
  .title{font-weight:650;font-size:17px;margin:0}
  .bar{height:4px;border-radius:2px;background:#2a2a2e;overflow:hidden;margin-top:12px}
  .bar>i{display:block;height:100%;background:#ff2d78;width:0}
  button{font:inherit;color:inherit;background:#232327;border:1px solid #34343a;
    border-radius:999px;padding:9px 16px;cursor:pointer}
  button:active{transform:scale(.97)}
  button.accent{background:#ff2d78;border-color:#ff2d78;color:#fff;font-weight:650}
  button.ghost{background:transparent}
  button:disabled{opacity:.45}
  .list{margin-top:12px;display:flex;flex-direction:column;gap:2px}
  .song{display:flex;align-items:center;gap:11px;padding:8px 6px;border-radius:12px}
  .song .acts{display:flex;gap:6px;flex:none}
  .song button{padding:7px 11px;font-size:13px}
  .who{color:#ff83ad;font-size:12px}
  .votes{color:#8a8a8e;font-size:12px}
  .vote{display:inline-flex;align-items:center;gap:5px;padding:7px 12px;font-size:13px;
    font-variant-numeric:tabular-nums;flex:none}
  .vote.on{background:#ff2d78;border-color:#ff2d78;color:#fff;font-weight:650}
  .notice{display:flex;gap:8px;align-items:center;margin-top:10px;padding:10px 14px;
    border-radius:12px;background:#231820;border:1px solid #3a2430;color:#ffb3c9;font-size:13px}
  .notice[hidden]{display:none}
  input{font:inherit;color:inherit;background:#1a1a1d;border:1px solid #2c2c31;
    border-radius:12px;padding:12px 14px;width:100%}
  input:focus{outline:none;border-color:#ff2d78}
  .codes{display:flex;gap:8px;justify-content:center;margin:18px 0 10px}
  .codes input{width:56px;text-align:center;font-size:24px;font-variant-numeric:tabular-nums;padding:12px 0}
  .toast{position:fixed;left:50%;bottom:22px;transform:translateX(-50%) translateY(20px);
    background:#ff2d78;color:#fff;padding:10px 18px;border-radius:999px;font-size:14px;
    opacity:0;transition:.22s ease;pointer-events:none;max-width:90vw}
  .toast.on{opacity:1;transform:translateX(-50%) translateY(0)}
  .split{display:flex;justify-content:space-between;align-items:baseline;margin:26px 0 4px}
  .split h2{font-size:14px;text-transform:uppercase;letter-spacing:.08em;color:#8a8a8e;margin:0}
  .empty{padding:18px 6px;color:#6d6d72;font-size:14px}
</style>
</head>
<body>
<div class="wrap" id="join" hidden>
  <h1>Spotless Party</h1>
  <p class="muted small">Type the code on the TV to join the queue.</p>
  <div class="codes"><input id="c" inputmode="numeric" maxlength="6" autocomplete="one-time-code" aria-label="Room code"></div>
  <div class="row"><input id="name" placeholder="Your name" maxlength="24" aria-label="Your name"><button class="accent" id="enter">Join</button></div>
  <p class="muted small" id="joinerr"></p>
</div>
<div class="wrap" id="app" hidden>
  <div class="row">
    <h1 class="grow">Spotless Party</h1>
    <span class="pill" id="people">1</span>
  </div>
  <div class="card">
    <div class="row">
      <img class="cover" id="cover" alt="">
      <div class="grow">
        <p class="title ellipsis" id="title">Nothing playing</p>
        <div class="muted small ellipsis" id="artist"></div>
      </div>
    </div>
    <div class="bar"><i id="prog"></i></div>
    <div class="row" style="margin-top:12px">
      <span class="muted small grow" id="clock"></span>
      <button id="skip">Vote to skip</button>
    </div>
  </div>
  <div class="split"><h2>Up next</h2><span class="muted small" id="qcount"></span></div>
  <div class="notice" id="locked" hidden>The host locked the queue: you can still vote.</div>
  <div class="list" id="queue"></div>
  <div class="split"><h2>Add a song</h2></div>
  <input id="q" placeholder="Search Spotify" autocomplete="off" aria-label="Search">
  <div class="list" id="results"></div>
</div>
<div class="toast" id="toast" role="status"></div>
<script>
(function () {
  var CODE = "__CODE__";
  var state = null, searching = 0, timer = null;
  function el(id) { return document.getElementById(id); }
  function toast(text) {
    var t = el("toast"); t.textContent = text; t.classList.add("on");
    clearTimeout(t._h); t._h = setTimeout(function () { t.classList.remove("on"); }, 2200);
  }
  function form(data) {
    var p = new URLSearchParams();
    Object.keys(data).forEach(function (k) { p.set(k, data[k]); });
    return p;
  }
  function get(path) {
    return fetch(path, { credentials: "same-origin", headers: { "Accept": "application/json" } });
  }
  function post(path, data) {
    return fetch(path, { method: "POST", credentials: "same-origin",
      headers: { "Content-Type": "application/x-www-form-urlencoded" }, body: form(data) });
  }
  function mmss(ms) {
    if (!ms || ms < 0) return "0:00";
    var s = Math.floor(ms / 1000);
    return Math.floor(s / 60) + ":" + ("0" + (s % 60)).slice(-2);
  }
  function songNode(s, showActs, locked) {
    var row = document.createElement("div"); row.className = "song";
    var img = document.createElement("img"); img.className = "cover sm"; img.alt = "";
    if (s.cover) img.src = s.cover;
    var box = document.createElement("div"); box.className = "grow";
    var t = document.createElement("div"); t.className = "title ellipsis"; t.textContent = s.title;
    var a = document.createElement("div"); a.className = "muted small ellipsis"; a.textContent = s.artist || "";
    box.appendChild(t);
    if (s.guest) {
      var w = document.createElement("div"); w.className = "who ellipsis";
      var votes = s.votes || 0;
      w.textContent = "added by " + s.guest + (votes ? " \u00b7 " + votes + (votes === 1 ? " vote" : " votes") : "");
      box.appendChild(w);
    } else box.appendChild(a);
    row.appendChild(img); row.appendChild(box);
    if (showActs) {
      var acts = document.createElement("div"); acts.className = "acts";
      var add = document.createElement("button"); add.textContent = "Queue"; add.disabled = !!locked;
      add.onclick = function () { send("/api/add", { uri: s.uri, next: "0" }, add); };
      var next = document.createElement("button"); next.className = "accent"; next.textContent = "Next"; next.disabled = !!locked;
      next.onclick = function () { send("/api/add", { uri: s.uri, next: "1" }, next); };
      acts.appendChild(add); acts.appendChild(next); row.appendChild(acts);
    } else if (s.guest) {
      var vote = document.createElement("button"); vote.className = "vote" + (s.mine ? " on" : "");
      vote.textContent = "\u25b2 " + (s.votes || "Vote");
      vote.setAttribute("aria-pressed", s.mine ? "true" : "false");
      vote.onclick = function () { send("/api/vote", { uri: s.uri, on: s.mine ? "0" : "1" }, vote); };
      row.appendChild(vote);
    }
    return row;
  }
  function send(path, data, button) {
    if (button) button.disabled = true;
    post(path, data).then(function (r) { return r.json().catch(function () { return {}; }).then(function (j) {
      if (r.status === 401) { showJoin(); return j; }
      toast(j.message || j.error || (j.ok ? "Done" : "Not allowed"));
      return j;
    }); }).then(function () { if (button) button.disabled = false; poll(); });
  }
  function render() {
    if (!state) return;
    el("people").textContent = state.guests === 1 ? "you" : state.guests + " here";
    var now = state.now || {};
    el("title").textContent = now.title || "Nothing playing";
    el("artist").textContent = now.artist || "";
    if (now.cover) el("cover").src = now.cover; else el("cover").removeAttribute("src");
    var pct = now.durationMs > 0 ? Math.min(100, (now.positionMs / now.durationMs) * 100) : 0;
    el("prog").style.width = pct + "%";
    el("clock").textContent = mmss(now.positionMs) + " / " + mmss(now.durationMs);
    var skip = el("skip"), info = state.skip || {};
    skip.textContent = info.votes ? "Skip " + info.votes + "/" + info.needed : "Vote to skip";
    skip.disabled = !!info.mine;
    el("locked").hidden = !state.locked;
    var q = el("queue"); q.textContent = "";
    var rows = state.next || [];
    rows.forEach(function (s) { q.appendChild(songNode(s, false, state.locked)); });
    if (!rows.length) { var e = document.createElement("div"); e.className = "empty"; e.textContent = "The queue is empty. Add the first song."; q.appendChild(e); }
    el("qcount").textContent = rows.length ? rows.length + " songs" : "";
  }
  function showJoin() { el("join").hidden = false; el("app").hidden = true; }
  function showApp() { el("join").hidden = true; el("app").hidden = false; }
  function poll() {
    get("/api/state").then(function (r) {
      if (r.status === 401) { showJoin(); return null; }
      return r.json();
    }).then(function (j) { if (j && j.joined !== false) { state = j; showApp(); render(); } else if (j) showJoin(); })
      .catch(function () {});
  }
  el("enter").onclick = function () {
    var code = el("c").value.replace(/\D/g, "");
    el("joinerr").textContent = "";
    post("/api/join", { code: code, name: el("name").value }).then(function (r) { return r.json(); }).then(function (j) {
      if (j.ok) { showApp(); poll(); } else el("joinerr").textContent = j.error || "Could not join.";
    }).catch(function () { el("joinerr").textContent = "Could not reach the TV."; });
  };
  el("c").addEventListener("input", function () {
    if (el("c").value.length === 6) el("enter").click();
  });
  el("skip").onclick = function () { send("/api/skip", {}, el("skip")); };
  el("q").addEventListener("input", function () {
    clearTimeout(timer);
    var text = el("q").value.trim();
    var out = el("results"); out.textContent = "";
    if (text.length < 2) return;
    timer = setTimeout(function () {
      var mine = ++searching;
      get("/api/search?q=" + encodeURIComponent(text)).then(function (r) { return r.json(); }).then(function (j) {
        if (mine !== searching) return;
        out.textContent = "";
        (j.songs || []).forEach(function (s) { out.appendChild(songNode(s, true, state && state.locked)); });
        if (!(j.songs || []).length) { var e = document.createElement("div"); e.className = "empty"; e.textContent = "No song found."; out.appendChild(e); }
      }).catch(function () {});
    }, 320);
  });
  el("c").value = CODE;
  poll();
  setInterval(poll, 2000);
})();
</script>
</body>
</html>
""".trimIndent()
}
