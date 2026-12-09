/* الوردية — المحرك */
(function () {
  "use strict";
  var ST = window.STORY;
  var APP_VERSION = (window.Android && window.Android.version) ? window.Android.version() : "1.0.0";
  var SAVE_KEY = "nightward.v1";

  function $(s) { return document.querySelector(s); }
  function ar(s) { return String(s).replace(/[0-9]+/g, function (m) { return '<span class="num">' + m + "</span>"; }); }
  function esc(s) { return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;"); }
  function txt(s) { return ar(esc(s)); }
  function paras(list, cls) {
    return (list || []).map(function (p) {
      if (p && typeof p === "object" && p.sound) return '<p class="p sound">' + txt(p.sound) + "</p>";
      return '<p class="p ' + (cls || "") + '">' + txt(p) + "</p>";
    }).join("");
  }
  function buzz(ms) { try { if (window.Android && window.Android.vibrate) window.Android.vibrate(ms || 12); } catch (e) {} }

  /* ---------------- state ---------------- */
  var st = { unlocked: 1, cleared: [], clues: [], clueSet: {}, logs: [], seen: {}, ending: null, started: false };

  function save() {
    var raw = JSON.stringify(st);
    try { if (window.Android && window.Android.saveData) { window.Android.saveData(raw); return; } } catch (e) {}
    try { localStorage.setItem(SAVE_KEY, raw); } catch (e) {}
  }
  function load() {
    var raw = "";
    try { if (window.Android && window.Android.loadData) raw = window.Android.loadData() || ""; } catch (e) {}
    if (!raw) { try { raw = localStorage.getItem(SAVE_KEY) || ""; } catch (e) {} }
    if (!raw) return;
    try {
      var o = JSON.parse(raw);
      if (o && typeof o === "object") {
        st.unlocked = Math.min(7, Math.max(1, o.unlocked || 1));
        st.cleared = Array.isArray(o.cleared) ? o.cleared : [];
        st.clues = Array.isArray(o.clues) ? o.clues : [];
        st.logs = Array.isArray(o.logs) ? o.logs : [];
        st.seen = o.seen && typeof o.seen === "object" ? o.seen : {};
        st.ending = o.ending || null;
        st.started = !!o.started;
        st.clues.forEach(function (c) { st.clueSet[c.id] = 1; });
      }
    } catch (e) {}
  }

  function addClue(c, n) {
    if (!c || st.clueSet[c.id]) return false;
    st.clueSet[c.id] = 1;
    st.clues.push({ id: c.id, t: c.t, b: c.b, n: n });
    save();
    return true;
  }
  function addLog(entry, n) {
    st.logs.push({ h: entry.h, b: entry.b, other: entry.other || "", n: n });
    save();
  }

  /* ---------------- navigation ---------------- */
  var cur = null, backTo = "hub";
  function go(id) {
    Array.prototype.forEach.call(document.querySelectorAll(".screen"), function (el) {
      el.classList.toggle("show", el.id === "sc-" + id);
    });
    var sc = $("#sc-" + id);
    if (sc) { var s = sc.querySelector(".scroll"); if (s) s.scrollTop = 0; }
  }
  Array.prototype.forEach.call(document.querySelectorAll("[data-back]"), function (b) {
    b.addEventListener("click", function () {
      var t = b.getAttribute("data-back");
      if (t === "hub" && cur) t = "hub";
      go(t);
      if (t === "hub") renderHub();
    });
  });

  var toastT = null;
  function toast(msg) {
    var el = $("#toast");
    el.innerHTML = txt(msg);
    el.classList.add("on");
    clearTimeout(toastT);
    toastT = setTimeout(function () { el.classList.remove("on"); }, 1900);
  }

  /* ---------------- title ---------------- */
  function renderTitle() {
    $("#title-art").innerHTML = SCENES.title();
    $("#about-ver").textContent = APP_VERSION;
    var cv = document.querySelector(".credit-line.ver");
    if (cv) cv.textContent = "v" + APP_VERSION;
    var us = $("#update-state");
    if (us) us.innerHTML = txt("إنت على آخر إصدار — v" + APP_VERSION);
    var can = st.cleared.length > 0 || st.unlocked > 1;
    var cb = $("#btn-continue");
    cb.hidden = !can;
    if (can) {
      var last = Math.min(7, (st.cleared.length ? Math.max.apply(null, st.cleared) + 1 : st.unlocked));
      if (last > 7) last = 7;
      cb.innerHTML = "كمّل من الليلة " + ar(String(last));
    }
    var sb = $("#btn-start");
    sb.innerHTML = can ? "ابدأ من الأول" : "ابدأ الوردية";
    go("title");
  }

  $("#btn-start").addEventListener("click", function () {
    if (st.cleared.length || st.unlocked > 1) {
      st = { unlocked: 1, cleared: [], clues: [], clueSet: {}, logs: [], seen: {}, ending: null, started: true };
      save();
    }
    st.started = true;
    save();
    renderIntro();
  });
  $("#btn-continue").addEventListener("click", function () { renderHub(); });
  $("#btn-about").addEventListener("click", function () {
    $("#update-state").innerHTML = "إنت على آخر إصدار — v" + ar(APP_VERSION);
    go("about");
  });
  $("#btn-check").addEventListener("click", function () {
    $("#update-state").innerHTML = "بيدور على تحديث…";
    try { if (window.Android && window.Android.checkUpdate) window.Android.checkUpdate(); else $("#update-state").innerHTML = "مفيش نت في النسخة دي."; } catch (e) {}
  });
  window.updateState = function (msg) { $("#update-state").innerHTML = txt(msg); };

  /* ---------------- intro ---------------- */
  function renderIntro() {
    $("#intro-body").innerHTML = paras(ST.prologue);
    go("intro");
  }
  $("#btn-enter").addEventListener("click", function () { renderHub(); });

  /* ---------------- hub ---------------- */
  function renderHub() {
    var host = $("#doors");
    host.innerHTML = "";
    ST.stages.forEach(function (s) {
      var done = st.cleared.indexOf(s.n) >= 0;
      var open = s.n <= st.unlocked;
      var b = document.createElement("button");
      b.className = "door " + (done ? "done" : open ? "open" : "locked");
      b.innerHTML =
        '<div class="door-n">' + ar(String(s.n)) + "</div>" +
        '<div class="door-main"><div class="door-t">' + txt(s.title) + "</div>" +
        '<div class="door-p">' + txt(s.place) + " · " + txt(s.clock) + "</div></div>" +
        '<div class="door-s">' + (done ? "خلصت" : open ? "مفتوح" : "مقفول") + "</div>";
      b.addEventListener("click", function () {
        if (!open) { toast("الباب ده لسه مقفول. خلّص اللي قبله."); buzz(20); return; }
        openStage(s.n);
      });
      host.appendChild(b);
    });
    var cleared = st.cleared.length;
    $("#hub-foot").innerHTML = cleared >= 7
      ? txt("خلّصت الليالي السبع. النهاية اتكتبت.")
      : txt("خلصت " + cleared + " من 7 ليالٍ · " + st.clues.length + " حاجة في الدفتر");
    $("#hub-sub").innerHTML = txt(ST.hubSub);
    go("hub");
  }
  $("#hub-note").addEventListener("click", function () { renderNotebook("clues"); });

  /* ---------------- notebook ---------------- */
  var nbTab = "clues";
  function renderNotebook(tab) {
    nbTab = tab || nbTab;
    Array.prototype.forEach.call(document.querySelectorAll(".nb-tab"), function (b) {
      b.classList.toggle("on", b.getAttribute("data-tab") === nbTab);
    });
    var host = $("#nb-body"), html = "";
    if (nbTab === "clues") {
      if (!st.clues.length) {
        html = '<div class="nb-empty">' + txt("الدفتر فاضي. دوس على أي حاجة في المشهد عشان تتكتب هنا.") + "</div>";
      } else {
        st.clues.forEach(function (c) {
          html += '<div class="nb-card"><div class="nb-t">' + txt(c.t) + '</div><div class="nb-b">' + txt(c.b) +
            '</div><div class="nb-s">' + txt("الليلة " + c.n) + "</div></div>";
        });
      }
      $("#nb-count").innerHTML = ar(String(st.clues.length));
    } else {
      if (!st.logs.length) {
        html = '<div class="nb-empty">' + txt("مفيش سجلات لسه. كل ليلة بتخلص بتكتب سطر.") + "</div>";
      } else {
        st.logs.forEach(function (l) {
          html += '<div class="log-entry"><div class="le-h">' + txt(l.h) + '</div><div class="le-b">' + txt(l.b) + "</div>" +
            (l.other ? '<div class="log-entry other" style="margin:9px 0 0;padding:10px 12px"><div class="le-b">' + txt(l.other) + "</div></div>" : "") +
            "</div>";
        });
      }
      $("#nb-count").innerHTML = ar(String(st.logs.length));
    }
    host.innerHTML = html;
    go("notebook");
  }
  Array.prototype.forEach.call(document.querySelectorAll(".nb-tab"), function (b) {
    b.addEventListener("click", function () { renderNotebook(b.getAttribute("data-tab")); });
  });
  $("#btn-notebook").addEventListener("click", function () { backTo = "stage"; renderNotebook("clues"); });
  $("#btn-ending-notebook").addEventListener("click", function () { renderNotebook("clues"); });
  $("#btn-ending-restart").addEventListener("click", function () {
    st = { unlocked: 1, cleared: [], clues: [], clueSet: {}, logs: [], seen: {}, ending: null, started: true };
    save();
    renderTitle();
  });

  /* ---------------- stage ---------------- */
  var phase = "task"; // task | solved
  function openStage(n) {
    cur = n;
    var s = ST.stages[n - 1];
    $("#stage-title").textContent = s.title;
    $("#stage-chip").textContent = s.place;
    $("#stage-clock").innerHTML = txt(s.clock);
    $("#scene").innerHTML = SCENES[s.art]();
    var wrap = $(".scene-wrap");
    Array.prototype.forEach.call(wrap.querySelectorAll(".hot"), function (h) { h.remove(); });
    s.spots.forEach(function (sp, i) {
      var b = document.createElement("button");
      b.className = "hot" + (st.seen[n + ":" + i] ? " seen" : "");
      b.style.left = sp.x + "%";
      b.style.top = sp.y + "%";
      b.innerHTML = '<div class="dot"></div><div class="lab">' + txt(sp.label) + "</div>";
      b.addEventListener("click", function () { tapSpot(s, sp, i, b); });
      wrap.appendChild(b);
    });
    var log = $("#stage-log");
    log.innerHTML = paras(s.intro) + '<p class="p faint">دوس على النقط اللي في المشهد. كل حاجة تلاقيها بتتكتب في الدفتر.</p>';
    var cleared = st.cleared.indexOf(n) >= 0;
    phase = cleared ? "solved" : "task";
    if (cleared) {
      log.insertAdjacentHTML("beforeend", paras(s.task.done ? [s.task.done] : [], "strong") + paras(s.after));
    }
    $("#btn-task").innerHTML = cleared ? (s.final ? "الدفتر" : "كمّل") : "المهمة";
    $("#btn-hint").innerHTML = "تلميح";
    go("stage");
    log.scrollTop = 0;
  }

  function tapSpot(s, sp, i, btn) {
    var log = $("#stage-log");
    log.insertAdjacentHTML("beforeend", paras(sp.paras));
    st.seen[cur + ":" + i] = 1;
    save();
    btn.classList.add("seen");
    if (sp.clue) {
      if (addClue(sp.clue, cur)) {
        log.insertAdjacentHTML("beforeend", '<p class="p clue">' + txt("اتكتب في الدفتر: " + sp.clue.t) + "</p>");
        toast("اتضاف للدفتر: " + sp.clue.t);
      }
    }
    if (sp.task && st.cleared.indexOf(cur) < 0) openTask();
    setTimeout(function () { log.scrollTop = log.scrollHeight; }, 40);
  }

  $("#btn-task").addEventListener("click", function () {
    var s = ST.stages[cur - 1];
    if (phase === "solved") {
      if (s.final) renderFinale(); else renderInterlude(cur);
      return;
    }
    openTask();
  });
  $("#btn-hint").addEventListener("click", function () {
    if (phase === "solved") { toast("مفيش حاجة تانية هنا."); return; }
    openTask(true);
  });

  /* ---------------- task sheet ---------------- */
  var T = { type: null, val: "", seq: [], hints: 0, done: false };
  var sheet = $("#task-sheet"), sheetBg = $("#task-bg");

  function showSheet() { sheetBg.hidden = false; sheet.hidden = false; }
  function hideSheet() { sheetBg.hidden = true; sheet.hidden = true; }
  sheetBg.addEventListener("click", hideSheet);
  $("#task-close").addEventListener("click", hideSheet);

  function openTask(hintFirst) {
    if (!cur) return;
    var s = ST.stages[cur - 1], t = s.task;
    if (st.cleared.indexOf(cur) >= 0) { toast("الليلة دي خلصت."); return; }
    T = { type: t.type, val: "", seq: [], hints: hintFirst ? 1 : 0, done: false, tries: 0 };
    $("#task-title").textContent = t.title;
    renderTask();
    showSheet();
  }

  function renderTask() {
    var s = ST.stages[cur - 1], t = s.task, host = $("#task-body"), h = "";
    h += '<p class="task-desc">' + txt(t.desc) + "</p>";
    if (t.type === "code") {
      h += '<div class="readout">';
      for (var i = 0; i < t.len; i++) {
        var ch = T.val[i] || "";
        h += '<div class="cell ' + (ch ? "on" : "") + '" id="cell' + i + '">' + (ch ? ar(ch) : "") + "</div>";
      }
      h += "</div>";
      h += '<div class="pad">';
      [1, 2, 3, 4, 5, 6, 7, 8, 9].forEach(function (d) { h += '<button class="key" data-k="' + d + '">' + ar(String(d)) + "</button>"; });
      h += '<button class="key fn" data-k="clear">مسح</button>';
      h += '<button class="key" data-k="0">' + ar("0") + "</button>";
      h += '<button class="key fn" data-k="back">⌫</button>';
      h += "</div>";
    } else if (t.type === "word") {
      h += '<input class="wordbox" id="wordbox" type="text" inputmode="text" autocomplete="off" spellcheck="false" placeholder="اكتب الاسم…">';
      h += '<div style="margin-top:12px"><button class="btn primary wide" id="word-go">افتح الصندوق</button></div>';
    } else if (t.type === "seq") {
      h += '<div class="seq-state" id="seq-state"></div>';
      h += '<div class="lever">';
      t.levers.forEach(function (lv) {
        h += '<button data-lv="' + lv.n + '"><span class="lv-n">' + ar(lv.n) + '</span><span><span class="lv-t">' + txt(lv.t) +
          '</span><br><span class="lv-s">' + txt(lv.s) + "</span></span></button>";
      });
      h += "</div>";
    } else if (t.type === "order") {
      h += '<div class="seq-state" id="seq-state"></div>';
      h += '<div class="cards" id="cards"></div>';
    }
    h += '<div id="task-msg"></div>';
    h += '<div id="hint-slot"></div>';
    h += '<button class="btn ghost wide" id="hint-btn" style="margin-top:14px">تلميح</button>';
    host.innerHTML = h;
    $("#hint-btn").addEventListener("click", showHint);

    if (t.type === "code") {
      Array.prototype.forEach.call(host.querySelectorAll(".key"), function (k) {
        k.addEventListener("click", function () { keyPress(k.getAttribute("data-k")); });
      });
    } else if (t.type === "word") {
      $("#word-go").addEventListener("click", checkWord);
      var wb = $("#wordbox");
      wb.addEventListener("keydown", function (e) { if (e.key === "Enter") checkWord(); });
    } else if (t.type === "seq") {
      Array.prototype.forEach.call(host.querySelectorAll("[data-lv]"), function (b) {
        b.addEventListener("click", function () { leverPress(b); });
      });
    } else if (t.type === "order") {
      renderCards();
    }
    if (T.hints) showHint();
  }

  function showHint() {
    var s = ST.stages[cur - 1], t = s.task;
    var slot = $("#hint-slot");
    if (!slot) return;
    if (T.hints >= t.hints.length) {
      slot.innerHTML = '<div class="task-hint">' + txt(t.hints[t.hints.length - 1]) + "</div>";
      return;
    }
    slot.innerHTML = '<div class="task-hint">' + txt(t.hints[T.hints]) + "</div>";
    T.hints++;
  }

  function msg(html, cls) {
    var m = $("#task-msg");
    if (m) m.innerHTML = '<div class="' + (cls || "task-err") + '">' + html + "</div>";
  }

  function keyPress(k) {
    var t = ST.stages[cur - 1].task;
    if (T.done) return;
    buzz(8);
    if (k === "clear") T.val = "";
    else if (k === "back") T.val = T.val.slice(0, -1);
    else if (T.val.length < t.len) T.val += k;
    $("#task-msg").innerHTML = "";
    for (var i = 0; i < t.len; i++) {
      var c = $("#cell" + i);
      if (!c) continue;
      var ch = T.val[i] || "";
      c.className = "cell " + (ch ? "on" : "");
      c.innerHTML = ch ? ar(ch) : "";
    }
    if (T.val.length === t.len) setTimeout(checkCode, 160);
  }

  function failReset() {
    T.tries = (T.tries || 0) + 1;
    var t = ST.stages[cur - 1].task;
    var w = t.wrong[Math.min(T.tries - 1, t.wrong.length - 1)];
    msg(txt(w));
    buzz(60);
    Array.prototype.forEach.call(document.querySelectorAll(".cell"), function (c) { c.classList.add("bad"); });
    setTimeout(function () {
      T.val = "";
      for (var i = 0; i < t.len; i++) { var c = $("#cell" + i); if (c) { c.className = "cell"; c.innerHTML = ""; } }
    }, 480);
  }

  function checkCode() {
    var t = ST.stages[cur - 1].task;
    if (T.done) return;
    if (T.val === t.answer) solve();
    else failReset();
  }

  function norm(s) {
    return String(s).replace(/[\u064B-\u0652\u0670\u0640]/g, "").replace(/[\s\u200f\u200e]/g, "")
      .replace(/[أإآٱ]/g, "ا").replace(/ى/g, "ي").replace(/ة/g, "ه").replace(/ؤ/g, "و").replace(/ئ/g, "ي");
  }

  function checkWord() {
    var t = ST.stages[cur - 1].task;
    var v = $("#wordbox").value || "";
    if (!norm(v)) { msg(txt("اكتب حاجة الأول.")); return; }
    if (norm(v) === norm(t.answer)) solve();
    else { T.tries = (T.tries || 0) + 1; msg(txt(t.wrong[Math.min(T.tries - 1, t.wrong.length - 1)])); buzz(60); $("#wordbox").value = ""; }
  }

  function drawSeq() {
    var host = $("#seq-state");
    if (!host) return;
    host.innerHTML = T.seq.map(function (x) { return '<div class="seq-chip">' + ar(x) + "</div>"; }).join("");
    Array.prototype.forEach.call(document.querySelectorAll("[data-lv]"), function (b) {
      b.classList.toggle("pulled", T.seq.indexOf(b.getAttribute("data-lv")) >= 0);
    });
  }

  function leverPress(btn) {
    var t = ST.stages[cur - 1].task;
    if (T.done) return;
    var n = btn.getAttribute("data-lv");
    if (T.seq.indexOf(n) >= 0) return;
    buzz(10);
    T.seq.push(n);
    drawSeq();
    if (T.seq.length === t.answer.length) {
      setTimeout(function () {
        if (T.seq.join(",") === t.answer.join(",")) solve();
        else {
          T.tries = (T.tries || 0) + 1;
          msg(txt(t.wrong[Math.min(T.tries - 1, t.wrong.length - 1)]));
          buzz(70);
          T.seq = [];
          setTimeout(drawSeq, 500);
        }
      }, 220);
    }
  }

  function renderCards() {
    var t = ST.stages[cur - 1].task, host = $("#cards");
    if (!host) return;
    host.innerHTML = "";
    t.cards.forEach(function (c) {
      var idx = T.seq.indexOf(c.id);
      var b = document.createElement("button");
      b.className = "card" + (idx >= 0 ? " picked" : "");
      b.innerHTML = '<span class="c-n">' + (idx >= 0 ? ar(String(idx + 1)) : "·") + "</span>" +
        '<span><span class="c-t">' + txt(c.t) + '</span><br><span class="c-s">' + txt(c.s) + "</span></span>";
      b.addEventListener("click", function () { pickCard(c.id); });
      host.appendChild(b);
    });
    drawSeq();
  }

  function pickCard(id) {
    var t = ST.stages[cur - 1].task;
    if (T.done) return;
    buzz(10);
    var i = T.seq.indexOf(id);
    if (i >= 0) T.seq.splice(i, 1);
    else if (T.seq.length < t.cards.length) T.seq.push(id);
    renderCards();
    if (T.seq.length === t.cards.length) {
      setTimeout(function () {
        if (T.seq.join(",") === t.answer.join(",")) solve();
        else {
          T.tries = (T.tries || 0) + 1;
          msg(txt(t.wrong[Math.min(T.tries - 1, t.wrong.length - 1)]));
          buzz(70);
          T.seq = [];
          setTimeout(renderCards, 480);
        }
      }, 240);
    }
  }

  function solve() {
    var s = ST.stages[cur - 1];
    T.done = true;
    buzz(30);
    hideSheet();
    var log = $("#stage-log");
    log.insertAdjacentHTML("beforeend", paras([s.task.done], "strong") + paras(s.after));
    if (st.cleared.indexOf(cur) < 0) { st.cleared.push(cur); st.cleared.sort(function (a, b) { return a - b; }); }
    if (cur < 7) st.unlocked = Math.max(st.unlocked, cur + 1);
    addLog(s.log, cur);
    save();
    phase = "solved";
    $("#btn-task").innerHTML = s.final ? "الدفتر" : "كمّل";
    setTimeout(function () { log.scrollTop = log.scrollHeight; }, 50);
    toast("الليلة خلصت. السجل اتكتب.");
  }

  /* ---------------- interlude ---------------- */
  function hideToast() { var t = $("#toast"); if (t) t.classList.remove("on"); }

  function renderInterlude(n) {
    hideToast();
    var s = ST.stages[n - 1];
    $("#inter-kicker").innerHTML = txt("بين " + s.title + " واللي بعده");
    $("#inter-body").innerHTML = paras(s.interlude || []);
    $("#btn-inter-next").innerHTML = n >= 6 ? "السطح" : "الليلة اللي بعدها";
    $("#btn-inter-next").onclick = function () { renderHub(); };
    go("interlude");
  }

  /* ---------------- finale / ending ---------------- */
  function renderFinale() {
    hideToast();
    var f = ST.finale;
    var h = '<div class="end-kicker">' + txt(f.kicker) + '</div>' +
      '<h2 class="end-title">' + txt(f.title) + '</h2>' +
      '<div class="end-body">' + txt(f.body) + "</div>" +
      '<div class="end-rule"></div><div class="choices">';
    f.choices.forEach(function (c) {
      h += '<button class="choice" data-ch="' + c.id + '"><div class="ch-t">' + txt(c.t) + '</div><div class="ch-s">' + txt(c.s) + "</div></button>";
    });
    h += "</div>";
    $("#ending-body").innerHTML = h;
    Array.prototype.forEach.call(document.querySelectorAll("[data-ch]"), function (b) {
      b.addEventListener("click", function () { chooseEnding(b.getAttribute("data-ch")); });
    });
    $("#btn-ending-restart").hidden = true;
    go("ending");
  }

  function chooseEnding(id) {
    var c = ST.finale.choices.filter(function (x) { return x.id === id; })[0];
    if (!c) return;
    st.ending = id;
    save();
    var h = '<div class="end-kicker">' + txt("نهاية — " + c.t) + '</div>' +
      '<h2 class="end-title">' + txt(c.title) + '</h2>' +
      '<div class="end-rule"></div>' +
      '<div class="end-body">' + txt(c.body) + "</div>" +
      '<div class="end-rule"></div>' +
      '<div class="end-body" style="color:var(--pale-faint);font-size:13px">' + txt(ST.finale.close) + "</div>" +
      '<div class="end-body" style="color:var(--pale-faint);font-size:12px">' +
      txt("الليالي: 7 · اللي لقيته: " + st.clues.length + " · النهاية: " + c.t) + "</div>";
    $("#ending-body").innerHTML = h;
    $("#btn-ending-restart").hidden = false;
    go("ending");
  }

  /* ---------------- scene art ---------------- */
  var SVG = 'xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 300" preserveAspectRatio="xMidYMid slice"';
  function defs(id) {
    return '<defs>' +
      '<linearGradient id="w' + id + '" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#16201B"/><stop offset="1" stop-color="#0A0F0D"/></linearGradient>' +
      '<radialGradient id="g' + id + '" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#C9D2CB" stop-opacity=".5"/><stop offset=".55" stop-color="#6E8B7A" stop-opacity=".16"/><stop offset="1" stop-color="#6E8B7A" stop-opacity="0"/></radialGradient>' +
      '<linearGradient id="c' + id + '" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#C9D2CB" stop-opacity=".2"/><stop offset="1" stop-color="#C9D2CB" stop-opacity="0"/></linearGradient>' +
      "</defs>";
  }
  var SCENES = {
    title: function () {
      var d = defs("t");
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#070B09"/>' +
        '<path d="M0 0 L400 0 L292 104 L108 104 Z" fill="#0B120F"/>' +
        '<path d="M0 300 L400 300 L292 198 L108 198 Z" fill="#101916"/>' +
        '<path d="M0 0 L108 104 L108 198 L0 300 Z" fill="#080E0B"/>' +
        '<path d="M400 0 L292 104 L292 198 L400 300 Z" fill="#080E0B"/>' +
        '<rect x="108" y="104" width="184" height="94" fill="#101916"/>' +
        '<path d="M108 198 L292 198" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<rect x="170" y="116" width="60" height="82" fill="#050807" stroke="#6E8B7A" stroke-opacity=".55"/>' +
        '<rect x="175" y="121" width="50" height="72" fill="#080D0B" stroke="#6E8B7A" stroke-opacity=".25"/>' +
        '<rect x="172" y="196" width="56" height="3" fill="#A8563C" opacity=".55"/>' +
        '<g stroke="#6E8B7A" stroke-opacity=".2"><path d="M0 54 L108 116"/><path d="M400 54 L292 116"/><path d="M0 252 L108 200"/><path d="M400 252 L292 200"/><path d="M200 104 L200 198"/></g>' +
        '<ellipse cx="200" cy="238" rx="96" ry="26" fill="url(#gt)" opacity=".6"/>' +
        '<g class="flicker"><circle cx="200" cy="44" r="30" fill="url(#gt)" opacity=".55"/><rect x="188" y="32" width="24" height="6" rx="3" fill="#C9D2CB" opacity=".55"/></g>' +
        '<path d="M182 38 L218 38 L252 132 L148 132 Z" fill="url(#ct)" opacity=".55"/>' +
        '<circle cx="288" cy="152" r="3.5" fill="#A8563C" opacity=".8"/>' +
        "</svg>";
    },
    reception: function () {
      var d = defs("r");
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#0A100D"/>' +
        '<rect width="400" height="192" fill="url(#wr)"/>' +
        '<rect y="192" width="400" height="108" fill="#101916"/>' +
        '<path d="M0 192 L400 192" stroke="#6E8B7A" stroke-opacity=".45"/>' +
        '<g stroke="#6E8B7A" stroke-opacity=".16"><path d="M0 236 L400 232"/><path d="M0 276 L400 268"/><path d="M120 192 L96 300"/><path d="M280 192 L304 300"/></g>' +
        '<rect x="26" y="34" width="132" height="88" rx="2" fill="#16211C" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<g fill="#C9D2CB" opacity=".2"><rect x="36" y="46" width="44" height="7"/><rect x="36" y="60" width="70" height="4"/><rect x="36" y="70" width="56" height="4"/><rect x="36" y="80" width="64" height="4"/><rect x="36" y="90" width="38" height="4"/><rect x="36" y="100" width="52" height="4"/></g>' +
        '<g fill="#A8563C" opacity=".8"><circle cx="46" cy="42" r="1.8"/><circle cx="46" cy="56" r="1.8"/><circle cx="46" cy="88" r="1.8"/></g>' +
        '<rect x="196" y="30" width="76" height="76" rx="2" fill="#131D19" stroke="#6E8B7A" stroke-opacity=".34"/>' +
        '<path d="M196 68 L272 68 M234 30 L234 106" stroke="#6E8B7A" stroke-opacity=".22"/>' +
        '<circle cx="336" cy="66" r="24" fill="#0E1512" stroke="#6E8B7A" stroke-opacity=".45"/>' +
        '<path d="M336 66 L336 50 M336 66 L348 72" stroke="#C9D2CB" stroke-opacity=".65" stroke-width="2" stroke-linecap="round"/>' +
        '<circle cx="336" cy="66" r="1.8" fill="#C9D2CB" opacity=".8"/>' +
        '<rect x="52" y="196" width="300" height="18" rx="3" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<rect x="60" y="214" width="284" height="58" fill="#131D19" stroke="#6E8B7A" stroke-opacity=".2"/>' +
        '<g stroke="#6E8B7A" stroke-opacity=".22"><path d="M132 214 L132 272"/><path d="M272 214 L272 272"/></g>' +
        '<rect x="236" y="148" width="92" height="48" rx="2" fill="#0C1210" stroke="#6E8B7A" stroke-opacity=".45"/>' +
        '<rect x="242" y="154" width="80" height="36" fill="#1E2C26"/>' +
        '<rect x="248" y="160" width="34" height="3" fill="#C9D2CB" opacity=".45"/>' +
        '<rect x="248" y="168" width="52" height="3" fill="#C9D2CB" opacity=".2"/>' +
        '<rect x="270" y="196" width="22" height="6" fill="#22302A"/>' +
        '<ellipse cx="282" cy="200" rx="64" ry="14" fill="url(#gr)" opacity=".5"/>' +
        '<rect x="104" y="176" width="66" height="20" rx="2" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".3"/>' +
        '<path d="M108 180 L166 180" stroke="#C9D2CB" stroke-opacity=".25"/>' +
        '<rect x="86" y="150" width="40" height="26" rx="3" fill="#1B2722" stroke="#6E8B7A" stroke-opacity=".5"/>' +
        '<g fill="#C9D2CB" opacity=".55"><circle cx="96" cy="163" r="1.6"/><circle cx="106" cy="163" r="1.6"/><circle cx="116" cy="163" r="1.6"/></g>' +
        '<g class="flicker"><rect x="168" y="8" width="72" height="5" rx="2" fill="#C9D2CB" opacity=".4"/><path d="M172 13 L236 13 L262 120 L146 120 Z" fill="url(#cr)" opacity=".4"/></g>' +
        '<rect x="330" y="150" width="52" height="46" rx="2" fill="#131D19" stroke="#6E8B7A" stroke-opacity=".3"/>' +
        '<g fill="#6E8B7A" opacity=".45"><rect x="338" y="160" width="36" height="2"/><rect x="338" y="168" width="26" height="2"/><rect x="338" y="176" width="32" height="2"/></g>' +
        "</svg>";
    },
    ward: function () {
      var d = defs("w");
      var beds = "";
      [[150, 176, 96], [252, 186, 74]].forEach(function (b, i) {
        var x = b[0], y = b[1], w = b[2];
        beds += '<rect x="' + x + '" y="' + (y + 30) + '" width="' + w + '" height="9" fill="#0A100D"/>' +
          '<rect x="' + x + '" y="' + y + '" width="' + w + '" height="30" rx="5" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".45"/>' +
          '<rect x="' + x + '" y="' + (y - 9) + '" width="' + (w * .3) + '" height="11" rx="4" fill="#C9D2CB" opacity=".22"/>' +
          '<rect x="' + (x + w - 8) + '" y="' + (y - 26) + '" width="4" height="28" fill="#6E8B7A" opacity=".45"/>' +
          '<circle cx="' + (x + w - 6) + '" cy="' + (y - 20) + '" r="2.6" fill="#6E8B7A" opacity=".85"/>';
      });
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#0A100D"/>' +
        '<rect width="400" height="186" fill="url(#ww)"/>' +
        '<rect y="186" width="400" height="114" fill="#101916"/>' +
        '<path d="M0 186 L400 186" stroke="#6E8B7A" stroke-opacity=".45"/>' +
        '<g stroke="#6E8B7A" stroke-opacity=".16"><path d="M0 232 L400 228"/><path d="M0 274 L400 266"/><path d="M60 186 L40 300"/><path d="M340 186 L362 300"/></g>' +
        '<rect x="288" y="26" width="92" height="120" rx="2" fill="#22322B" stroke="#6E8B7A" stroke-opacity=".5"/>' +
        '<path d="M334 26 L334 146 M288 86 L380 86" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<rect x="290" y="28" width="42" height="56" fill="#C9D2CB" opacity=".1"/>' +
        '<path d="M270 26 L270 150" stroke="#6E8B7A" stroke-opacity=".3" stroke-width="6"/>' +
        '<rect x="200" y="30" width="62" height="112" rx="2" fill="#16211C" stroke="#6E8B7A" stroke-opacity=".35"/>' +
        '<g fill="#C9D2CB" opacity=".18"><rect x="208" y="42" width="42" height="3"/><rect x="208" y="52" width="30" height="3"/><rect x="208" y="62" width="38" height="3"/><rect x="208" y="72" width="24" height="3"/><rect x="208" y="82" width="34" height="3"/></g>' +
        '<rect x="24" y="30" width="150" height="96" rx="2" fill="#131D19" stroke="#6E8B7A" stroke-opacity=".3"/>' +
        '<g fill="#C9D2CB" opacity=".16"><rect x="34" y="42" width="60" height="5"/><rect x="34" y="56" width="88" height="3"/><rect x="34" y="66" width="72" height="3"/><rect x="34" y="76" width="82" height="3"/><rect x="34" y="86" width="50" height="3"/><rect x="34" y="96" width="66" height="3"/><rect x="34" y="106" width="40" height="3"/></g>' +
        '<rect x="96" y="212" width="150" height="16" rx="4" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<rect x="96" y="228" width="150" height="26" rx="3" fill="#1B2722" stroke="#6E8B7A" stroke-opacity=".22"/>' +
        '<rect x="104" y="200" width="44" height="12" rx="3" fill="#C9D2CB" opacity=".2"/>' +
        beds +
        '<rect x="130" y="196" width="4" height="26" fill="#6E8B7A" opacity=".4"/>' +
        '<circle cx="132" cy="190" r="3" fill="#A8563C" opacity=".8"/>' +
        '<ellipse cx="210" cy="150" rx="160" ry="64" fill="url(#gw)" opacity=".3"/>' +
        '<g class="flicker"><rect x="120" y="10" width="150" height="5" rx="2" fill="#C9D2CB" opacity=".45"/><path d="M126 15 L264 15 L286 128 L104 128 Z" fill="url(#cw)" opacity=".45"/></g>' +
        "</svg>";
    },
    or: function () {
      var d = defs("o");
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#0A100D"/>' +
        '<rect width="400" height="200" fill="url(#wo)"/>' +
        '<rect y="200" width="400" height="100" fill="#101916"/>' +
        '<path d="M0 200 L400 200" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<g stroke="#6E8B7A" stroke-opacity=".14"><path d="M40 200 L14 300"/><path d="M120 200 L104 300"/><path d="M200 200 L200 300"/><path d="M280 200 L296 300"/><path d="M360 200 L386 300"/><path d="M0 232 L400 232"/><path d="M0 266 L400 266"/></g>' +
        '<rect x="292" y="40" width="86" height="72" rx="2" fill="#22322B" stroke="#6E8B7A" stroke-opacity=".55"/>' +
        '<path d="M294 44 L376 108" stroke="#C9D2CB" stroke-opacity=".1" stroke-width="12"/>' +
        '<path d="M300 96 L312 108 L332 58 L320 46 Z" fill="#0A100D"/>' +
        '<path d="M300 96 L312 108 L332 58 L320 46 Z" fill="none" stroke="#C9D2CB" stroke-opacity=".35"/>' +
        '<rect x="104" y="146" width="184" height="18" rx="6" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".5"/>' +
        '<rect x="104" y="164" width="184" height="9" fill="#16211C"/>' +
        '<rect x="118" y="173" width="8" height="40" fill="#1B2722"/><rect x="266" y="173" width="8" height="40" fill="#1B2722"/>' +
        '<rect x="132" y="124" width="66" height="22" rx="4" fill="#C9D2CB" opacity=".18"/>' +
        '<path d="M140 130 L190 130" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<rect x="52" y="190" width="50" height="18" rx="2" fill="#1B2722" stroke="#6E8B7A" stroke-opacity=".35"/>' +
        '<g fill="#C9D2CB" opacity=".35"><rect x="58" y="195" width="36" height="2"/><rect x="58" y="201" width="22" height="2"/></g>' +
        '<ellipse cx="196" cy="160" rx="130" ry="46" fill="url(#go)" opacity=".45"/>' +
        '<g class="flicker"><rect x="164" y="14" width="72" height="11" rx="5" fill="#C9D2CB" opacity=".45"/><path d="M176 25 L224 25 L250 108 L150 108 Z" fill="url(#co)" opacity=".6"/></g>' +
        '<circle cx="352" cy="188" r="3.5" fill="#A8563C" opacity=".85"/>' +
        "</svg>";
    },
    store: function () {
      var d = defs("s");
      var shelf = "";
      [66, 124, 182].forEach(function (y, r) {
        shelf += '<rect x="18" y="' + y + '" width="364" height="6" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".4"/>';
        for (var i = 0; i < 6; i++) {
          var x = 28 + i * 60, h = 26 + ((i + r) % 3) * 8;
          shelf += '<rect x="' + x + '" y="' + (y - h) + '" width="44" height="' + h + '" rx="2" fill="#1B2722" stroke="#6E8B7A" stroke-opacity=".34"/>';
          shelf += '<rect x="' + (x + 6) + '" y="' + (y - h + 8) + '" width="28" height="3" fill="#C9D2CB" opacity=".25"/>';
          if ((i + r) % 4 === 1) shelf += '<rect x="' + (x + 6) + '" y="' + (y - h + 15) + '" width="15" height="3" fill="#A8563C" opacity=".7"/>';
        }
      });
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#0A100D"/>' +
        '<rect width="400" height="214" fill="url(#ws)"/>' +
        '<rect y="214" width="400" height="86" fill="#101916"/>' +
        '<path d="M0 214 L400 214" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<path d="M0 248 L400 244" stroke="#6E8B7A" stroke-opacity=".16"/>' +
        shelf +
        '<path d="M200 0 L200 34" stroke="#6E8B7A" stroke-opacity=".5"/>' +
        '<g class="flicker"><circle cx="200" cy="42" r="10" fill="#C9D2CB" opacity=".7"/><circle cx="200" cy="42" r="34" fill="url(#gs)" opacity=".7"/><path d="M182 50 L218 50 L250 214 L150 214 Z" fill="url(#cs)" opacity=".5"/></g>' +
        '<rect x="112" y="226" width="62" height="36" rx="2" fill="#1B2722" stroke="#6E8B7A" stroke-opacity=".34"/>' +
        '<rect x="120" y="233" width="34" height="3" fill="#C9D2CB" opacity=".28"/>' +
        '<rect x="120" y="241" width="22" height="3" fill="#C9D2CB" opacity=".16"/>' +
        '<path d="M280 214 L292 300 L300 300 L288 214 Z" fill="#0C1210" opacity=".8"/>' +
        "</svg>";
    },
    records: function () {
      var d = defs("k");
      var cab = "";
      [22, 116, 210, 304].forEach(function (x, i) {
        cab += '<rect x="' + x + '" y="48" width="72" height="170" rx="2" fill="#16211C" stroke="#6E8B7A" stroke-opacity=".4"/>';
        for (var j = 0; j < 5; j++) {
          var y = 56 + j * 32;
          cab += '<rect x="' + (x + 5) + '" y="' + y + '" width="62" height="27" rx="2" fill="#1B2722" stroke="#6E8B7A" stroke-opacity=".26"/>' +
            '<rect x="' + (x + 27) + '" y="' + (y + 11) + '" width="18" height="4" rx="2" fill="#6E8B7A" opacity=".75"/>';
        }
        if (i === 3) cab += '<rect x="' + (x + 5) + '" y="152" width="62" height="27" rx="2" fill="#24322B" stroke="#A8563C" stroke-opacity=".7"/>';
      });
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#0A100D"/>' +
        '<rect width="400" height="218" fill="url(#wk)"/>' +
        '<rect y="218" width="400" height="82" fill="#101916"/>' +
        '<path d="M0 218 L400 218" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<path d="M0 252 L400 248" stroke="#6E8B7A" stroke-opacity=".16"/>' +
        cab +
        '<rect x="146" y="232" width="108" height="9" rx="4" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<rect x="180" y="241" width="7" height="46" fill="#1B2722"/><rect x="212" y="241" width="7" height="46" fill="#1B2722"/>' +
        '<rect x="152" y="214" width="88" height="18" rx="2" fill="#1B2722" stroke="#6E8B7A" stroke-opacity=".35"/>' +
        '<path d="M158 218 L232 218" stroke="#C9D2CB" stroke-opacity=".3"/>' +
        '<ellipse cx="200" cy="226" rx="96" ry="28" fill="url(#gk)" opacity=".4"/>' +
        '<g class="flicker"><rect x="318" y="230" width="42" height="5" rx="2" fill="#C9D2CB" opacity=".35"/><path d="M328 235 L350 235 L364 214 L314 214 Z" fill="url(#ck)" opacity=".55"/></g>' +
        '<rect x="330" y="236" width="6" height="50" fill="#1B2722"/>' +
        "</svg>";
    },
    mortuary: function () {
      var d = defs("m");
      var grid = "";
      [0, 1].forEach(function (r) {
        [0, 1, 2].forEach(function (c) {
          var x = 62 + c * 94, y = 42 + r * 64;
          grid += '<rect x="' + x + '" y="' + y + '" width="84" height="56" rx="2" fill="#16211C" stroke="#6E8B7A" stroke-opacity=".45"/>' +
            '<rect x="' + (x + 33) + '" y="' + (y + 25) + '" width="18" height="6" rx="3" fill="#6E8B7A" opacity=".8"/>' +
            '<rect x="' + (x + 7) + '" y="' + (y + 7) + '" width="17" height="10" rx="1" fill="#C9D2CB" opacity=".28"/>';
        });
      });
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#0A100D"/>' +
        '<rect width="400" height="196" fill="url(#wm)"/>' +
        '<rect y="196" width="400" height="104" fill="#0E1613"/>' +
        '<path d="M0 196 L400 196" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<g stroke="#6E8B7A" stroke-opacity=".16"><path d="M0 230 L400 226"/><path d="M0 264 L400 256"/></g>' +
        grid +
        '<rect x="58" y="200" width="284" height="12" rx="5" fill="#22302A" stroke="#6E8B7A" stroke-opacity=".45"/>' +
        '<rect x="74" y="212" width="7" height="48" fill="#1B2722"/><rect x="318" y="212" width="7" height="48" fill="#1B2722"/>' +
        '<path d="M132 200 Q200 176 268 200 L268 206 Q200 184 132 206 Z" fill="#C9D2CB" opacity=".2"/>' +
        '<path d="M136 202 Q200 180 264 202" stroke="#C9D2CB" stroke-opacity=".35"/>' +
        '<ellipse cx="200" cy="206" rx="140" ry="34" fill="url(#gm)" opacity=".4"/>' +
        '<g class="flicker"><rect x="116" y="8" width="168" height="6" rx="3" fill="#C9D2CB" opacity=".4"/><path d="M124 14 L276 14 L292 190 L108 190 Z" fill="url(#cm)" opacity=".4"/></g>' +
        '<circle cx="352" cy="120" r="3" fill="#A8563C" opacity=".8"/>' +
        "</svg>";
    },
    roof: function () {
      var d = defs("f");
      return "<svg " + SVG + ">" + d +
        '<rect width="400" height="300" fill="#070B09"/>' +
        '<rect width="400" height="188" fill="url(#wf)" opacity=".7"/>' +
        '<circle cx="306" cy="54" r="40" fill="url(#gf)" opacity=".3"/>' +
        '<g fill="#0B120F">' +
        '<rect x="0" y="118" width="58" height="70"/><rect x="52" y="96" width="42" height="92"/><rect x="90" y="130" width="50" height="58"/>' +
        '<rect x="238" y="110" width="56" height="78"/><rect x="290" y="90" width="46" height="98"/><rect x="334" y="124" width="66" height="64"/>' +
        "</g>" +
        '<g fill="#C9D2CB" opacity=".35"><rect x="62" y="106" width="6" height="5"/><rect x="78" y="106" width="6" height="5"/><rect x="62" y="122" width="6" height="5"/><rect x="300" y="102" width="6" height="5"/><rect x="316" y="102" width="6" height="5"/><rect x="300" y="118" width="6" height="5"/><rect x="348" y="136" width="6" height="5"/></g>' +
        '<g fill="#A8563C" opacity=".8"><rect x="26" y="140" width="6" height="5"/><rect x="352" y="152" width="6" height="5"/></g>' +
        '<rect x="0" y="186" width="400" height="16" fill="#16211C" stroke="#6E8B7A" stroke-opacity=".45"/>' +
        '<rect x="0" y="202" width="400" height="98" fill="#0C1210"/>' +
        '<g stroke="#6E8B7A" stroke-opacity=".16"><path d="M0 234 L400 228"/><path d="M0 268 L400 260"/><path d="M100 202 L84 300"/><path d="M300 202 L318 300"/></g>' +
        '<rect x="26" y="112" width="54" height="74" rx="3" fill="#111A16" stroke="#6E8B7A" stroke-opacity=".4"/>' +
        '<path d="M26 122 L80 122" stroke="#6E8B7A" stroke-opacity=".35"/>' +
        '<path d="M26 176 L80 176" stroke="#6E8B7A" stroke-opacity=".25"/>' +
        '<rect x="316" y="140" width="36" height="46" rx="2" fill="#111A16" stroke="#6E8B7A" stroke-opacity=".32"/>' +
        '<circle cx="200" cy="192" r="4" fill="#A8563C" opacity=".9"/>' +
        '<circle cx="200" cy="192" r="14" fill="url(#gf)" opacity=".5"/>' +
        "</svg>";
    }
  };

  /* ---------------- boot ---------------- */
  window.onAndroidBack = function () {
    if (!$("#task-sheet").hidden) { hideSheet(); return "handled"; }
    var el = document.querySelector(".screen.show");
    var id = el ? el.id.replace("sc-", "") : "title";
    if (id === "title") return "playing";
    if (id === "hub") { renderTitle(); return "handled"; }
    if (id === "stage" || id === "notebook" || id === "about") {
      if (id === "stage") { renderHub(); return "handled"; }
      if (cur) { openStage(cur); return "handled"; }
      renderTitle(); return "handled";
    }
    if (id === "ending") { if (st.ending) { renderTitle(); return "handled"; } renderHub(); return "handled"; }
    if (id === "interlude") { renderHub(); return "handled"; }
    renderTitle(); return "handled";
  };

  load();
  renderTitle();
})();
