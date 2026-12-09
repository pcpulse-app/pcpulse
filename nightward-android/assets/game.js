// الوردية — المحرك: شخصية بتمشي في الجناح، وأشياء بتتلمس.
(function () {
  "use strict";
  var ST = window.STORY, W = window.WORLD;
  var APP_VERSION = (window.Android && window.Android.version) ? window.Android.version() : "1.1.0";

  function $(s) { return document.querySelector(s); }
  function ar(s) { return String(s).replace(/[0-9]+/g, function (m) { return '<span class="num">' + m + "</span>"; }); }
  function esc(s) { return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;"); }
  function txt(s) { return ar(esc(s)); }
  function buzz(ms) { try { if (window.Android && window.Android.vibrate) window.Android.vibrate(ms || 10); } catch (e) {} }
  function clamp(v, a, b) { return v < a ? a : (v > b ? b : v); }
  function pick(a) { return a[Math.floor(Math.random() * a.length)]; }

  var SAVEKEY = "nightward.v1";
  var ITEMNAME = { key3103: "مفتاح 3103", shal: "شال صوف" };

  var st = null;
  function fresh() {
    return { v: 2, night: 1, flags: {}, clues: [], logs: [], items: [], px: 7, py: 70,
             room: "reception", papers: [], levers: [], ended: null, started: false };
  }
  function save() {
    try { var raw = JSON.stringify(st);
      if (window.Android && window.Android.saveData) { window.Android.saveData(raw); return; } } catch (e) {}
    try { localStorage.setItem(SAVEKEY, JSON.stringify(st)); } catch (e) {}
  }
  function loadSave() {
    var raw = "";
    try { if (window.Android && window.Android.loadData) raw = window.Android.loadData() || ""; } catch (e) {}
    if (!raw) { try { raw = localStorage.getItem(SAVEKEY) || ""; } catch (e) {} }
    if (!raw) return null;
    try { var o = JSON.parse(raw); if (!o || !o.v) return null; return o; } catch (e) { return null; }
  }

  /* ================= screens ================= */
  var curScreen = "title";
  function go(id) {
    Array.prototype.forEach.call(document.querySelectorAll(".screen"), function (el) {
      el.classList.toggle("show", el.id === "sc-" + id);
    });
    curScreen = id;
    if (id === "game") { resize(); }
  }

  /* ================= geometry ================= */
  var R = 0.42;                    // نصف قطر اللاعب
  var SOLID = { desk: 1, bed: 1, cabinet: 1, crate: 1, shelf: 1, lever: 1, rail: 1 };

  function roomsActive() { return W.rooms; }
  function doorOpen(d) { return !d.locked || !!st.flags["open_" + d.id]; }
  function activeObjs() {
    return W.objects.filter(function (o) {
      return o.n.indexOf(st.night) >= 0 && (!o.showWhen || !!st.flags[o.showWhen]);
    });
  }
  function inRect(x, y, r, m) { return x > r.x + m && x < r.x + r.w - m && y > r.y + m && y < r.y + r.h - m; }

  function walkable(x, y) {
    var i;
    for (i = 0; i < W.rooms.length; i++) if (inRect(x, y, W.rooms[i], R)) return true;
    for (i = 0; i < W.doors.length; i++) {
      var d = W.doors[i];
      if (doorOpen(d) && inRect(x, y, d, R * 0.55)) return true;
    }
    return false;
  }
  function blocked(x, y) {
    var objs = activeObjs().concat(W.props || []);
    for (var i = 0; i < objs.length; i++) {
      var o = objs[i];
      if (!SOLID[o.draw]) continue;
      if (x > o.x - o.w / 2 - R && x < o.x + o.w / 2 + R && y > o.y - o.h / 2 - R && y < o.y + o.h / 2 + R) return true;
    }
    return false;
  }
  function free(x, y) { return walkable(x, y) && !blocked(x, y); }
  function rectDist(px, py, o) {
    var dx = Math.max(Math.abs(px - o.x) - o.w / 2, 0);
    var dy = Math.max(Math.abs(py - o.y) - o.h / 2, 0);
    return Math.sqrt(dx * dx + dy * dy);
  }

  /* ================= player / camera ================= */
  var P = { x: 7, y: 70, dir: 0, walk: 0, t: 0 };
  var cam = { x: 0, y: 0, s: 16 };
  var canvas, ctx, Wd = 0, Ht = 0;

  function resize() {
    if (!canvas) return;
    var wrap = $("#world-wrap");
    var r = wrap.getBoundingClientRect();
    var dpr = Math.min(window.devicePixelRatio || 1, 2.5);
    Wd = Math.max(1, Math.round(r.width)); Ht = Math.max(1, Math.round(r.height));
    canvas.width = Math.round(Wd * dpr); canvas.height = Math.round(Ht * dpr);
    canvas.style.width = Wd + "px"; canvas.style.height = Ht + "px";
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    cam.s = Math.max(Wd / 15, Ht / 27);
  }
  window.addEventListener("resize", function () { if (curScreen === "game") resize(); });

  /* ================= input ================= */
  var joy = { on: false, ox: 0, oy: 0, dx: 0, dy: 0, id: null };
  var keys = {};

  function setJoy(cx, cy, x, y) {
    var dx = x - cx, dy = y - cy, d = Math.sqrt(dx * dx + dy * dy);
    var max = 54;
    if (d > max) { dx = dx / d * max; dy = dy / d * max; d = max; }
    joy.dx = dx / max; joy.dy = dy / max;
    var el = $("#joy");
    el.hidden = false;
    el.style.left = (cx - 60) + "px"; el.style.top = (cy - 60) + "px";
    var k = $("#joy-knob");
    k.style.transform = "translate(" + dx + "px," + dy + "px)";
  }
  function endJoy() {
    joy.on = false; joy.dx = 0; joy.dy = 0; joy.id = null;
    $("#joy").hidden = true;
    $("#joy-knob").style.transform = "translate(0,0)";
  }

  function bindInput() {
    var layer = $("#touch");
    layer.addEventListener("pointerdown", function (e) {
      if (dlgOpen) return;
      if (e.clientX > window.innerWidth * 0.70) return;   // النص اليمين للزرار
      joy.on = true; joy.id = e.pointerId; joy.ox = e.clientX; joy.oy = e.clientY;
      setJoy(joy.ox, joy.oy, e.clientX, e.clientY);
      e.preventDefault();
    }, { passive: false });
    layer.addEventListener("pointermove", function (e) {
      if (!joy.on || e.pointerId !== joy.id) return;
      setJoy(joy.ox, joy.oy, e.clientX, e.clientY);
      e.preventDefault();
    }, { passive: false });
    function up(e) { if (joy.on && (joy.id === null || e.pointerId === joy.id)) endJoy(); }
    layer.addEventListener("pointerup", up);
    layer.addEventListener("pointercancel", up);
    layer.addEventListener("pointerleave", up);

    $("#btn-act").addEventListener("pointerdown", function (e) { e.preventDefault(); interact(); });

    window.addEventListener("keydown", function (e) {
      keys[e.key.toLowerCase()] = 1;
      if (e.key === " " || e.key === "Enter") { interact(); e.preventDefault(); }
      if (e.key === "Escape") closeDlg();
    });
    window.addEventListener("keyup", function (e) { keys[e.key.toLowerCase()] = 0; });
  }

  /* ================= dialogue ================= */
  var dlgOpen = false, dlgAfter = null;
  function paraHTML(p) {
    if (p && typeof p === "object" && p.sound) return '<p class="snd">' + txt(p.sound) + "</p>";
    return "<p>" + txt(p) + "</p>";
  }
  function showDialogue(list, opt) {
    opt = opt || {};
    var host = $("#dlg-body");
    host.innerHTML = (opt.kicker ? '<div class="dlg-kicker">' + txt(opt.kicker) + "</div>" : "") +
      (list || []).map(paraHTML).join("") +
      (opt.tail ? '<div class="dlg-tail">' + txt(opt.tail) + "</div>" : "");
    $("#dlg").hidden = false;
    $("#dlg").classList.add("on");
    dlgOpen = true; dlgAfter = opt.onClose || null;
    host.scrollTop = 0;
    if ((list || []).some(function (p) { return p && typeof p === "object" && p.sound; })) buzz(18);
  }
  function closeDlg() {
    if (!dlgOpen) return;
    dlgOpen = false;
    $("#dlg").hidden = true;
    $("#dlg").classList.remove("on");
    var f = dlgAfter; dlgAfter = null;
    if (f) f();
  }
  $("#dlg").addEventListener("pointerdown", function (e) { e.preventDefault(); closeDlg(); });

  /* ================= notebook ================= */
  function hasClue(id) { return st.clues.some(function (c) { return c.id === id; }); }
  function addClue(c) {
    if (!c || hasClue(c.id)) return false;
    st.clues.push({ id: c.id, t: c.t, b: c.b });
    save();
    return true;
  }
  function toast(msg) {
    if (!$("#dlg").hidden) return;   // الكلام مفتوح: التوست مش هيبان فوقه
    var el = $("#toast");
    el.innerHTML = txt(msg);
    el.classList.add("on");
    clearTimeout(toast._t);
    toast._t = setTimeout(function () { el.classList.remove("on"); }, 1900);
  }
  var nbTab = "clues";
  function renderNotebook(tab) {
    nbTab = tab || nbTab;
    Array.prototype.forEach.call(document.querySelectorAll(".nb-tab"), function (b) {
      b.classList.toggle("on", b.getAttribute("data-tab") === nbTab);
    });
    var host = $("#nb-body"), h = "";
    if (nbTab === "clues") {
      $("#nb-count").innerHTML = ar(String(st.clues.length));
      if (!st.clues.length) h = '<div class="nb-empty">الدفتر فاضي. كل حاجة تشوفها أو تلمسها هتتكتب هنا لوحدها.</div>';
      st.clues.forEach(function (c, i) {
        h += '<div class="clue"><div class="clue-t"><span class="clue-n">' + ar(String(i + 1)) + "</span>" + txt(c.t) + "</div>" +
             '<div class="clue-b">' + txt(c.b) + "</div></div>";
      });
      if (st.items.length) {
        h += '<div class="nb-sec">معاك</div>';
        st.items.forEach(function (id) { h += '<div class="item">' + txt(ITEMNAME[id] || id) + "</div>"; });
      }
    } else {
      $("#nb-count").innerHTML = ar(String(st.logs.length));
      if (!st.logs.length) h = '<div class="nb-empty">لسه مفيش ورديات مكتوبة.</div>';
      st.logs.slice().reverse().forEach(function (l) {
        h += '<div class="clue"><div class="clue-t">' + txt(l.h) + '</div><div class="clue-b">' + txt(l.b) + "</div>" +
             (l.other ? '<div class="clue-o">' + txt(l.other) + "</div>" : "") + "</div>";
      });
    }
    host.innerHTML = h;
    host.scrollTop = 0;
  }
  Array.prototype.forEach.call(document.querySelectorAll(".nb-tab"), function (b) {
    b.addEventListener("click", function () { renderNotebook(b.getAttribute("data-tab")); });
  });
  $("#btn-note").addEventListener("click", function () { renderNotebook("clues"); go("notebook"); });
  $("#nb-back").addEventListener("click", function () { go("game"); });

  /* ================= HUD ================= */
  function renderHud() {
    var stage = ST.stages[st.night - 1], N = W.nights[st.night - 1];
    $("#hud-title").textContent = stage.title;
    $("#hud-place").textContent = stage.place;
    $("#hud-clock").innerHTML = txt(stage.clock);
    var goal = N.goal;
    if (st.night === 7 && st.flags.papers_done) goal = "اختار اللي هتعمله قبل ما الفجر يطلع";
    if (st.night === 2 && st.flags.med_open) goal = "قف عند سرير 12 وشوف المونيتور";
    if (st.night === 1 && st.flags.key_taken) goal = "روح لغرفة 3103 في آخر الممر وافتحها بالمفتاح";
    if (st.night === 4 && st.flags.box_open) goal = "شوف آخر المخزن — في حاجة على الأرض هناك";
    $("#hud-goal").innerHTML = txt(goal);
  }

  /* ================= actions ================= */
  function actOpen(o) {
    var a = o.act;
    var ok = !a.needs || a.needs.every(hasClue);
    if (!ok) { showDialogue(a.miss || ["مقفول."]); buzz(24); return; }
    st.flags[a.sets] = 1;
    if (a.gives && st.items.indexOf(a.gives) < 0) st.items.push(a.gives);
    save();
    var done = a.doneFrom ? ST.stages[a.doneFrom[0]].task[a.doneFrom[1]] : (a.done || "اتفتح.");
    showDialogue([done], { tail: a.gives ? "المفتاح بقى معاك. بيمشي معاك في كل الليالي الجاية." : "" });
    buzz(30);
    renderHud();
  }
  function actLever(o) {
    st.levers.push(o.act.id);
    var want = W.leverOrder;
    var good = st.levers.every(function (v, i) { return v === want[i]; });
    if (!good) {
      st.levers = []; save();
      showDialogue([pick(ST.stages[2].task.wrong)]); buzz(40); return;
    }
    buzz(14);
    if (st.levers.length === want.length) {
      st.flags.power_on = 1; st.levers = []; save();
      showDialogue([ST.stages[2].task.done]); renderHud();
    } else {
      showDialogue(["المفتاح اتحرك. المولد لسه ساكت.", "محتاج أشغّل التلاتة بالترتيب الصح."], { kicker: "مفتاح " + o.act.id });
    }
  }
  function actPaper(o) {
    st.papers.push(o.act.id);
    var want = W.paperOrder;
    var good = st.papers.every(function (v, i) { return v === want[i]; });
    if (!good) {
      st.papers = []; save();
      showDialogue([pick(ST.stages[6].task.wrong)]); buzz(40); return;
    }
    buzz(14);
    if (st.papers.length === want.length) {
      st.flags.papers_done = 1; save();
      showDialogue([ST.stages[6].task.done, "الورق اتظبط في إيدي: أمي، الحاج سيد، نادية، آدم."], { tail: "في تلات حاجات حواليك على السطح. كل واحدة فيهم نهاية." });
      renderHud();
    } else {
      showDialogue(["الورقة اتظبطت في إيدي. فاضل " + (want.length - st.papers.length) + "."], { kicker: o.label });
    }
  }
  function actEnd(o) {
    var a = o.act;
    if (a.needFlag && !st.flags[a.needFlag]) { showDialogue(a.needFlagMiss || ["لسه مش وقته."]); return; }
    showDialogue(a.text || [], { onClose: completeNight });
  }
  function actDoor(d) {
    if (doorOpen(d)) { showDialogue(["الباب مفتوح."]); return; }
    if (st.items.indexOf(d.locked) >= 0) {
      st.flags["open_" + d.id] = 1; save();
      showDialogue(["المفتاح دخل من غير ما يتحرك، والقفل صدأ فتح بالراحة.",
                    "الغرفة جوه. سرير واحد، وملاية مطوية على الحيطة."]);
      buzz(30);
    } else {
      showDialogue(["الباب مقفول. القفل قديم وصدأ، ومفيش مفتاح في إيدي."]); buzz(24);
    }
  }
  function actPhone(o) {
    if (!st.flags.papers_done) {
      showDialogue(["التليفون بيرن من غير سلك، ورقمه 3103.",
                    "مش هرد غير لما الورق يبقى في إيدي بالترتيب."]); return;
    }
    st.flags.finale = 1; save();
    showDialogue([ST.finale.kicker, ST.finale.title, ST.finale.body],
      { kicker: "آخر الليلة", tail: "حواليك على السطح: سجل الوردية، سلم الخارج، ودفتر جديد. اختار." });
  }
  function actEnding(o) {
    var ch = ST.finale.choices.filter(function (c) { return c.id === o.act.id; })[0];
    if (!ch) return;
    st.ended = ch.id; save();
    $("#end-title").innerHTML = txt(ch.title);
    $("#end-body").innerHTML = '<div class="end-sub">' + txt(ch.s) + "</div>" +
      ch.body.split("\n\n").map(function (p) { return "<p>" + txt(p) + "</p>"; }).join("") +
      '<div class="end-close">' + txt(ST.finale.close) + "</div>";
    go("ending");
  }

  function interact() {
    if (dlgOpen || curScreen !== "game") { if (dlgOpen) closeDlg(); return; }
    var c = candidate();
    if (!c) { toast("مفيش حاجة في متناول إيدك"); return; }
    if (c.door) { actDoor(c.door); return; }
    var o = c.obj, a = o.act;
    if (!a || a.type === "look") {
      if (!o.story && o.p) { showDialogue(o.p, { kicker: o.label }); buzz(10); return; }
      var spot = o.story ? ST.stages[o.story[0]].spots[o.story[1]] : null;
      if (!spot) { showDialogue(["مفيش حاجة هنا."]); return; }
      var added = addClue(spot.clue);
      showDialogue(spot.paras, { kicker: spot.label, tail: added ? "اتكتب في الدفتر." : "" });
      buzz(12);
      if (added) toast("الدفتر: " + spot.clue.t);
      return;
    }
    if (a.type === "open") return actOpen(o);
    if (a.type === "lever") return actLever(o);
    if (a.type === "paper") return actPaper(o);
    if (a.type === "end") return actEnd(o);
    if (a.type === "phone") return actPhone(o);
    if (a.type === "ending") return actEnding(o);
  }

  /* ================= nearest interactable ================= */
  var cand = null;
  function candidate() {
    var best = null, bd = 1.35;
    var objs = activeObjs();
    for (var i = 0; i < objs.length; i++) {
      var o = objs[i];
      var d = rectDist(P.x, P.y, o);
      if (d < bd) { bd = d; best = { obj: o, d: d }; }
    }
    for (var j = 0; j < W.doors.length; j++) {
      var dr = W.doors[j];
      if (doorOpen(dr)) continue;
      var dd = rectDist(P.x, P.y, { x: dr.x + dr.w / 2, y: dr.y + dr.h / 2, w: dr.w, h: dr.h });
      if (dd < bd) { bd = dd; best = { door: dr, d: dd }; }
    }
    return best;
  }
  function verbFor(o) {
    if (o.door) return "افتح";
    var t = o.obj.act && o.obj.act.type;
    if (t === "open") return "افتح";
    if (t === "end") return "قرب";
    if (t === "lever") return "شغّل";
    if (t === "paper") return "خد";
    if (t === "phone") return "رد";
    if (t === "ending") return "اختار";
    return "بص";
  }

  /* ================= night flow ================= */
  function startNight(n, keepPos) {
    st.night = n;
    var N = W.nights[n - 1], stage = ST.stages[n - 1];
    if (!keepPos) { P.x = N.start.x; P.y = N.start.y; P.dir = -Math.PI / 2; }
    st.papers = []; st.levers = [];
    st.px = P.x; st.py = P.y;
    cam.x = P.x; cam.y = P.y;
    go("game"); renderHud(); save();
    setTimeout(function () { resize(); }, 30);
    showDialogue(stage.intro, { kicker: stage.title + " · " + stage.place });
  }
  function completeNight() {
    var stage = ST.stages[st.night - 1];
    st.logs.push({ n: st.night, h: stage.log.h, b: stage.log.b, other: stage.log.other });
    save();
    showDialogue(stage.after, { kicker: stage.title, onClose: showInterlude });
  }
  function showInterlude() {
    var stage = ST.stages[st.night - 1];
    $("#inter-kicker").innerHTML = txt(stage.title + " · " + stage.place);
    $("#inter-body").innerHTML = stage.interlude.map(paraHTML).join("");
    $("#btn-inter-next").textContent = st.night < 7 ? "الليلة اللي جاية" : "اطلع السطح";
    go("interlude");
  }
  $("#btn-inter-next").addEventListener("click", function () {
    if (st.night < 7) { st.night = st.night + 1; save(); startNight(st.night); }
    else { st.night = 7; save(); startNight(7); }
  });

  /* ================= update loop ================= */
  var last = 0;
  function tick(ts) {
    var dt = Math.min(0.05, (ts - last) / 1000 || 0); last = ts;
    if (curScreen === "game" && !dlgOpen) step(dt);
    if (curScreen === "game") draw(dt);
    requestAnimationFrame(tick);
  }

  function step(dt) {
    var ix = joy.dx, iy = joy.dy;
    if (keys["arrowleft"] || keys["a"]) ix = -1;
    if (keys["arrowright"] || keys["d"]) ix = 1;
    if (keys["arrowup"] || keys["w"]) iy = -1;
    if (keys["arrowdown"] || keys["s"]) iy = 1;
    var mag = Math.sqrt(ix * ix + iy * iy);
    if (mag > 1) { ix /= mag; iy /= mag; mag = 1; }
    var speed = 3.5;
    if (mag > 0.06) {
      P.dir = Math.atan2(iy, ix);
      var nx = P.x + ix * speed * dt, ny = P.y + iy * speed * dt;
      if (free(nx, P.y)) P.x = nx;
      if (free(P.x, ny)) P.y = ny;
      P.walk += dt * 9;
      st.px = P.x; st.py = P.y;
    } else { P.walk *= 0.9; }
    // camera follow with clamp
    cam.x += (P.x - cam.x) * Math.min(1, dt * 7);
    cam.y += (P.y - cam.y) * Math.min(1, dt * 7);
    var halfW = Wd / cam.s / 2, halfH = Ht / cam.s / 2;
    cam.x = clamp(cam.x, -2 + halfW, 48 - halfW);
    cam.y = clamp(cam.y, -13 + halfH, 76 - halfH);
    // prompt
    cand = candidate();
    var pr = $("#prompt");
    var busy = !$("#dlg").hidden;
    if (cand && !busy) {
      var o = cand.door ? { label: cand.door.label || "باب مقفول" } : cand.obj;
      pr.innerHTML = '<b>' + txt(o.label) + "</b><span>" + txt(verbFor(cand)) + "</span>";
      pr.hidden = false;
      $("#btn-act").classList.add("hot");
    } else { pr.hidden = true; $("#btn-act").classList.remove("hot"); }
  }

  /* ================= drawing ================= */
  function w2s(x, y) { return { x: (x - cam.x) * cam.s + Wd / 2, y: (y - cam.y) * cam.s + Ht / 2 }; }

  var TONE = {
    corr: "#1B2520", room: "#1D2823", store: "#1F271D", or: "#1A2420",
    cold: "#192427", roof: "#151E22"
  };

  function roundRect(c, x, y, w, h, r) {
    r = Math.min(r, w / 2, h / 2);
    c.beginPath();
    c.moveTo(x + r, y);
    c.arcTo(x + w, y, x + w, y + h, r);
    c.arcTo(x + w, y + h, x, y + h, r);
    c.arcTo(x, y + h, x, y, r);
    c.arcTo(x, y, x + w, y, r);
    c.closePath();
  }

  function drawRoomFloor(c, r) {
    var a = w2s(r.x, r.y), s = cam.s, w = r.w * s, h = r.h * s;
    c.fillStyle = TONE[r.tone] || TONE.room;
    c.fillRect(a.x, a.y, w, h);
    var t = 1.5 * s;
    c.fillStyle = "rgba(201,210,203,.016)";
    for (var ty = 0; ty * t < h; ty++) {
      for (var tx = 0; tx * t < w; tx++) if ((tx + ty) % 2 === 0) c.fillRect(a.x + tx * t, a.y + ty * t, t, t);
    }
    c.strokeStyle = "rgba(110,139,122,.06)"; c.lineWidth = 1;
    c.beginPath();
    for (var x = a.x + t; x < a.x + w; x += t) { c.moveTo(x, a.y); c.lineTo(x, a.y + h); }
    for (var y = a.y + t; y < a.y + h; y += t) { c.moveTo(a.x, y); c.lineTo(a.x + w, y); }
    c.stroke();
    // ظل الحيطة جوه الأوضة
    var gsh = c.createLinearGradient(0, a.y, 0, a.y + 0.75 * s);
    gsh.addColorStop(0, "rgba(4,7,6,.55)"); gsh.addColorStop(1, "rgba(4,7,6,0)");
    c.fillStyle = gsh; c.fillRect(a.x, a.y, w, 0.75 * s);
    var gsh2 = c.createLinearGradient(a.x, 0, a.x + 0.75 * s, 0);
    gsh2.addColorStop(0, "rgba(4,7,6,.4)"); gsh2.addColorStop(1, "rgba(4,7,6,0)");
    c.fillStyle = gsh2; c.fillRect(a.x, a.y, 0.75 * s, h);
    // اسم الأوضة
    c.save();
    c.font = "600 " + Math.round(0.78 * s) + "px Cairo, sans-serif";
    c.fillStyle = "rgba(110,139,122,.26)";
    c.textAlign = "center";
    c.fillText(r.name, a.x + w / 2, a.y + h - 0.5 * s);
    c.restore();
  }

  // لمبات السقف: بركة نور على الأرض
  function drawLamps(c) {
    var s = cam.s;
    var lit = st.flags.power_on ? 1 : (W.nights[st.night - 1].light || .5);
    var list = [];
    W.rooms.forEach(function (r) {
      if (r.tone === "roof") return;
      var n = Math.max(1, Math.round(r.w / 9));
      for (var i = 0; i < n; i++) list.push({ x: r.x + r.w * (i + 0.5) / n, y: r.y + r.h * 0.5 });
    });
    for (var i = 0; i < 5; i++) list.push({ x: 17.5, y: 12 + i * 14 });
    list.forEach(function (L) {
      var p = w2s(L.x, L.y), rad = (3.6 + lit * 2.2) * s;
      var g2 = c.createRadialGradient(p.x, p.y, 0, p.x, p.y, rad);
      var al = 0.10 + lit * 0.10;
      g2.addColorStop(0, "rgba(201,210,203," + al + ")");
      g2.addColorStop(0.45, "rgba(201,210,203," + (al * 0.45) + ")");
      g2.addColorStop(1, "rgba(201,210,203,0)");
      c.fillStyle = g2;
      c.beginPath(); c.arc(p.x, p.y, rad, 0, 7); c.fill();
      c.fillStyle = "rgba(201,210,203," + (0.18 + lit * 0.35) + ")";
      c.beginPath(); c.arc(p.x, p.y, 0.09 * s, 0, 7); c.fill();
    });
  }

  function drawWalls(c) {
    var s = cam.s;
    W.rooms.forEach(function (r) {
      var a = w2s(r.x, r.y);
      c.lineWidth = Math.max(4, 0.55 * s);
      c.strokeStyle = "#040807";
      c.strokeRect(a.x, a.y, r.w * s, r.h * s);
      c.lineWidth = Math.max(1, 0.06 * s);
      c.strokeStyle = "rgba(126,158,140,.30)";
      c.strokeRect(a.x, a.y, r.w * s, r.h * s);
    });
    // door gaps: paint floor color over wall segments
    W.doors.forEach(function (d) {
      var a = w2s(d.x, d.y);
      c.fillStyle = TONE[(W.rooms.filter(function (r) { return r.id === (d.b || d.a); })[0] || {}).tone] || TONE.room;
      c.fillRect(a.x - 0.15 * s, a.y - 0.15 * s, d.w * s + 0.3 * s, d.h * s + 0.3 * s);
      if (!doorOpen(d)) {
        c.fillStyle = "#1B2620";
        c.fillRect(a.x, a.y + d.h * s * 0.5 - 0.12 * s, d.w * s, 0.24 * s);
      }
    });
  }

  function drawObj(c, o, near) {
    var s = cam.s, a = w2s(o.x - o.w / 2, o.y - o.h / 2), w = o.w * s, h = o.h * s;
    var base = "#222E28", line = "rgba(126,158,140,.42)";
    c.save();
    // ظل تحت الجسم: يدّي إحساس إنه واقف على الأرض
    c.fillStyle = "rgba(3,6,5,.55)";
    c.beginPath();
    c.ellipse(a.x + w / 2, a.y + h + .10 * s, w * .54, .13 * s, 0, 0, 7);
    c.fill();
    c.lineWidth = Math.max(1, 0.06 * s);
    c.strokeStyle = line;
    switch (o.draw) {
      case "desk":
        c.fillStyle = "#1B2621"; roundRect(c, a.x, a.y, w, h, 0.14 * s); c.fill(); c.stroke();
        c.fillStyle = "rgba(201,210,203,.06)"; roundRect(c, a.x + w * .12, a.y + h * .18, w * .76, h * .28, .08 * s); c.fill();
        break;
      case "bed":
        c.fillStyle = "#1C2723"; roundRect(c, a.x, a.y, w, h, 0.12 * s); c.fill(); c.stroke();
        c.fillStyle = "rgba(201,210,203,.13)"; roundRect(c, a.x + w * .12, a.y + h * .08, w * .76, h * .2, .06 * s); c.fill();
        c.strokeStyle = "rgba(110,139,122,.16)";
        c.beginPath(); c.moveTo(a.x + w * .1, a.y + h * .45); c.lineTo(a.x + w * .9, a.y + h * .45); c.stroke();
        break;
      case "board":
        c.fillStyle = "#16211C"; roundRect(c, a.x, a.y, w, h, .08 * s); c.fill(); c.stroke();
        c.strokeStyle = "rgba(201,210,203,.16)";
        for (var i = 1; i <= 2; i++) { c.beginPath(); c.moveTo(a.x + w * .12, a.y + h * (i / 3)); c.lineTo(a.x + w * .88, a.y + h * (i / 3)); c.stroke(); }
        break;
      case "cabinet":
        c.fillStyle = "#1D2A24"; roundRect(c, a.x, a.y, w, h, .1 * s); c.fill(); c.stroke();
        c.beginPath(); c.moveTo(a.x + w / 2, a.y + h * .1); c.lineTo(a.x + w / 2, a.y + h * .9); c.stroke();
        c.fillStyle = "rgba(201,210,203,.35)";
        c.beginPath(); c.arc(a.x + w * .42, a.y + h * .55, 0.07 * s, 0, 7); c.fill();
        break;
      case "drawer":
        c.fillStyle = "#182420"; roundRect(c, a.x, a.y, w, h, .1 * s); c.fill(); c.stroke();
        c.strokeStyle = "rgba(201,210,203,.22)";
        c.beginPath(); c.moveTo(a.x + w * .3, a.y + h * .5); c.lineTo(a.x + w * .7, a.y + h * .5); c.stroke();
        break;
      case "tv":
        c.fillStyle = "#0A0E0C"; roundRect(c, a.x, a.y, w, h, .06 * s); c.fill(); c.stroke();
        c.fillStyle = "rgba(110,139,122,.18)";
        for (var k = 0; k < 4; k++) c.fillRect(a.x + w * (.15 + k * .18), a.y + h * .3, w * .1, h * .4);
        break;
      case "monitor":
        c.fillStyle = "#0B100E"; roundRect(c, a.x, a.y, w, h, .05 * s); c.fill(); c.stroke();
        c.strokeStyle = "rgba(168,86,60,.8)"; c.lineWidth = Math.max(1, .07 * s);
        c.beginPath();
        for (var z = 0; z <= 10; z++) {
          var zx = a.x + w * (z / 10), zy = a.y + h / 2 + Math.sin(z * 1.7 + Date.now() / 240) * h * .18;
          z ? c.lineTo(zx, zy) : c.moveTo(zx, zy);
        }
        c.stroke();
        break;
      case "tray":
        c.fillStyle = "#232F29"; roundRect(c, a.x, a.y, w, h, .12 * s); c.fill(); c.stroke();
        c.fillStyle = "rgba(201,210,203,.3)";
        for (var t2 = 0; t2 < 3; t2++) { c.beginPath(); c.arc(a.x + w * (.25 + t2 * .25), a.y + h * .5, .05 * s, 0, 7); c.fill(); }
        break;
      case "lever":
        c.fillStyle = "#202B26"; roundRect(c, a.x, a.y, w, h, .08 * s); c.fill(); c.stroke();
        var pressed = st.levers.indexOf(o.act.id) >= 0;
        c.strokeStyle = pressed ? "rgba(168,86,60,.9)" : "rgba(201,210,203,.45)";
        c.lineWidth = Math.max(2, .1 * s);
        c.beginPath(); c.moveTo(a.x + w / 2, a.y + h * .75);
        c.lineTo(a.x + w / 2, pressed ? a.y + h * .3 : a.y + h * .18); c.stroke();
        break;
      case "crate":
        c.fillStyle = "#1A231D"; roundRect(c, a.x, a.y, w, h, .08 * s); c.fill(); c.stroke();
        c.strokeStyle = "rgba(110,139,122,.18)";
        c.beginPath(); c.moveTo(a.x, a.y); c.lineTo(a.x + w, a.y + h);
        c.moveTo(a.x + w, a.y); c.lineTo(a.x, a.y + h); c.stroke();
        break;
      case "shelf":
        c.fillStyle = "#171F1A"; roundRect(c, a.x, a.y, w, h, .06 * s); c.fill(); c.stroke();
        c.strokeStyle = "rgba(110,139,122,.2)";
        for (var sh = 1; sh <= 3; sh++) { c.beginPath(); c.moveTo(a.x, a.y + h * sh / 4); c.lineTo(a.x + w, a.y + h * sh / 4); c.stroke(); }
        break;
      case "paper":
        c.fillStyle = "rgba(201,210,203,.62)"; roundRect(c, a.x, a.y, w, h, .05 * s); c.fill();
        c.strokeStyle = "rgba(110,139,122,.5)";
        for (var pp = 1; pp <= 3; pp++) { c.beginPath(); c.moveTo(a.x + w * .18, a.y + h * (pp / 4)); c.lineTo(a.x + w * .82, a.y + h * (pp / 4)); c.stroke(); }
        break;
      case "mark":
        c.fillStyle = "rgba(168,86,60,.75)";
        c.font = "700 " + Math.round(0.8 * s) + "px Cairo, sans-serif";
        c.textAlign = "center";
        c.fillText("2:40", a.x + w / 2, a.y + h * .7);
        break;
      case "rail":
        c.strokeStyle = "rgba(110,139,122,.45)"; c.lineWidth = Math.max(2, .09 * s);
        c.beginPath(); c.moveTo(a.x, a.y + h / 2); c.lineTo(a.x + w, a.y + h / 2); c.stroke();
        c.strokeStyle = "rgba(110,139,122,.25)";
        for (var rp = 0; rp <= 4; rp++) { c.beginPath(); c.moveTo(a.x + w * rp / 4, a.y); c.lineTo(a.x + w * rp / 4, a.y + h); c.stroke(); }
        break;
      case "phone":
        c.fillStyle = "#1D2823"; roundRect(c, a.x, a.y, w, h, .1 * s); c.fill(); c.stroke();
        c.fillStyle = "rgba(168,86,60,.75)";
        c.beginPath(); c.arc(a.x + w * .8, a.y + h * .22, .06 * s, 0, 7); c.fill();
        break;
      case "door":
        c.fillStyle = "#1A241F"; roundRect(c, a.x, a.y, w, h, .06 * s); c.fill(); c.stroke();
        break;
      default:
        c.fillStyle = base; roundRect(c, a.x, a.y, w, h, .1 * s); c.fill(); c.stroke();
    }
    // حرف مضيء فوق الجسم
    c.strokeStyle = "rgba(201,210,203,.20)";
    c.lineWidth = Math.max(1, .06 * s);
    c.beginPath(); c.moveTo(a.x + .12 * s, a.y + .06 * s); c.lineTo(a.x + w - .12 * s, a.y + .06 * s); c.stroke();
    // affordance
    if (near) {
      var pulse = 0.5 + 0.5 * Math.sin(Date.now() / 320);
      c.strokeStyle = "rgba(168,86,60," + (0.45 + 0.5 * pulse) + ")";
      c.lineWidth = Math.max(1.5, .07 * s);
      roundRect(c, a.x - .18 * s, a.y - .18 * s, w + .36 * s, h + .36 * s, .18 * s); c.stroke();
    }
    c.restore();
  }

  function drawPlayer(c) {
    var s = cam.s, a = w2s(P.x, P.y);
    var bob = Math.sin(P.walk) * 0.03 * s;
    var step = Math.sin(P.walk) * 0.10 * s;
    var fx = Math.cos(P.dir), fy = Math.sin(P.dir);
    c.save();
    c.translate(a.x, a.y + bob);
    // ظل
    c.fillStyle = "rgba(0,0,0,.5)";
    c.beginPath(); c.ellipse(0, .40 * s, .46 * s, .18 * s, 0, 0, 7); c.fill();
    // رجلين
    c.fillStyle = "#1B2422";
    c.beginPath(); c.ellipse(-.15 * s, .26 * s + step, .10 * s, .07 * s, 0, 0, 7); c.fill();
    c.beginPath(); c.ellipse(.15 * s, .26 * s - step, .10 * s, .07 * s, 0, 0, 7); c.fill();
    // كتفين (بالطو)
    var gb = c.createLinearGradient(0, -.34 * s, 0, .30 * s);
    gb.addColorStop(0, "#CBD6CE"); gb.addColorStop(1, "#93A19A");
    c.fillStyle = gb;
    c.beginPath(); c.ellipse(0, 0, .42 * s, .32 * s, 0, 0, 7); c.fill();
    c.strokeStyle = "rgba(8,12,10,.6)"; c.lineWidth = Math.max(1, .035 * s); c.stroke();
    // فتحة البلطو
    c.strokeStyle = "rgba(8,12,10,.25)";
    c.beginPath(); c.moveTo(0, -.08 * s); c.lineTo(0, .26 * s); c.stroke();
    // راس + شعر
    var hx = fx * .07 * s, hy = -.10 * s + fy * .05 * s;
    c.fillStyle = "#8B978F";
    c.beginPath(); c.arc(hx, hy, .225 * s, 0, 7); c.fill();
    c.strokeStyle = "rgba(8,12,10,.5)"; c.lineWidth = Math.max(1, .03 * s); c.stroke();
    c.fillStyle = "#232B29";
    c.beginPath(); c.arc(hx - fx * .06 * s, hy - fy * .06 * s - .02 * s, .175 * s, 0, 7); c.fill();
    c.fillStyle = "#A6B1AA";
    c.beginPath(); c.arc(hx + fx * .06 * s, hy + fy * .06 * s, .10 * s, 0, 7); c.fill();
    c.restore();
  }

  function drawLight(c) {
    var N = W.nights[st.night - 1];
    var lit = st.flags.power_on ? 1 : 0;
    var base = (N.light || .5) + lit * .25;
    var a = w2s(P.x, P.y);
    var flick = 0.94 + 0.06 * Math.sin(Date.now() / 90) * Math.sin(Date.now() / 37);
    var rad = (7.5 + base * 7) * cam.s;
    // هالة خفيفة حوالين اللاعب
    var g0 = c.createRadialGradient(a.x, a.y, 0, a.x, a.y, rad * 0.72);
    g0.addColorStop(0, "rgba(201,210,203,.055)");
    g0.addColorStop(1, "rgba(201,210,203,0)");
    c.fillStyle = g0; c.fillRect(0, 0, Wd, Ht);
    // الظلمة
    var dark = clamp(0.74 - base * 0.42, 0.16, 0.72) * flick;
    var g = c.createRadialGradient(a.x, a.y, rad * 0.16, a.x, a.y, rad);
    g.addColorStop(0, "rgba(0,0,0,0)");
    g.addColorStop(0.42, "rgba(4,7,6," + (dark * 0.30) + ")");
    g.addColorStop(0.78, "rgba(4,7,6," + (dark * 0.72) + ")");
    g.addColorStop(1, "rgba(4,7,6," + dark + ")");
    c.fillStyle = g;
    c.fillRect(0, 0, Wd, Ht);
  }

  function draw() {
    if (!ctx) return;
    var c = ctx;
    c.clearRect(0, 0, Wd, Ht);
    c.fillStyle = "#070B09"; c.fillRect(0, 0, Wd, Ht);
    W.rooms.forEach(function (r) { drawRoomFloor(c, r); });
    drawLamps(c);
    drawWalls(c);
    (W.props || []).forEach(function (o) { drawObj(c, o, false); });
    var objs = activeObjs();
    objs.forEach(function (o) {
      var near = cand && cand.obj && cand.obj.id === o.id;
      drawObj(c, o, near);
    });
    drawPlayer(c);
    drawLight(c);
  }

  /* ================= title / intro / about ================= */
  function renderTitle() {
    var s = loadSave();
    var btn = $("#btn-continue");
    if (s && s.started) {
      btn.hidden = false;
      $("#continue-n").innerHTML = txt(ST.stages[Math.min(s.night, 7) - 1].title);
    } else btn.hidden = true;
    $("#about-ver").textContent = APP_VERSION;
    Array.prototype.forEach.call(document.querySelectorAll(".credit-line.ver"), function (e) { e.textContent = "v" + APP_VERSION; });
  }
  $("#btn-start").addEventListener("click", function () {
    st = fresh();
    save();
    $("#intro-body").innerHTML = ST.prologue.map(function (p) { return "<p>" + txt(p) + "</p>"; }).join("");
    go("intro");
  });
  $("#btn-continue").addEventListener("click", function () {
    var s = loadSave();
    if (!s) return;
    st = s; P.x = s.px || 7; P.y = s.py || 70; cam.x = P.x; cam.y = P.y;
    startNight(Math.min(s.night, 7), true);
  });
  $("#btn-enter").addEventListener("click", function () { st.started = true; save(); startNight(1); });
  $("#btn-about").addEventListener("click", function () { renderTitle(); go("about"); });
  $("#btn-check").addEventListener("click", function () {
    $("#update-state").innerHTML = "بيدوّر…";
    try { if (window.Android && window.Android.checkUpdate) window.Android.checkUpdate(); else $("#update-state").innerHTML = "مفيش نت في النسخة دي."; } catch (e) {}
  });
  window.updateState = function (msg) { var e = $("#update-state"); if (e) e.innerHTML = txt(msg); };
  $("#about-back").addEventListener("click", function () { go("title"); });
  $("#btn-quit").addEventListener("click", function () { save(); renderTitle(); go("title"); });
  $("#btn-restart").addEventListener("click", function () { st = fresh(); save(); renderTitle(); go("title"); });
  $("#btn-ending-note").addEventListener("click", function () { renderNotebook("clues"); go("notebook"); });
  $("#btn-ending-restart").addEventListener("click", function () { st = fresh(); save(); renderTitle(); go("title"); });

  /* ================= boot ================= */
  function boot() {
    canvas = $("#world"); ctx = canvas.getContext("2d");
    st = loadSave() || fresh();
    if (st.ended) { /* لسه بنخلي «كمّل» يفتح آخر ليلة */ }
    bindInput();
    renderTitle();
    go("title");
    requestAnimationFrame(function (t) { last = t; requestAnimationFrame(tick); });
    window.__nightward = {
      st: function () { return st; }, pos: function () { return { x: P.x, y: P.y, dir: P.dir }; },
      night: function () { return st.night; }, flags: function () { return st.flags; },
      tp: function (x, y) { P.x = x; P.y = y; cam.x = x; cam.y = y; st.px = x; st.py = y; },
      setNight: function (n) { st.night = n; renderHud(); },
      clues: function () { return st.clues; }, cand: function () { return cand; },
      version: function () { return APP_VERSION; }
    };
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();
})();
