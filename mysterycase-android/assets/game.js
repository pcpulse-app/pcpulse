/* ملف القضية — منطق اللعبة */
(function () {
  'use strict';
  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var SAVE_KEY = 'mysterycase.v1';
  var VERSION = (window.Android && Android.version) ? Android.version() : '1.0.0';
  var state, stack = [], hasSave = false;

  var TABS = [
    { id: 'ev', label: 'الأدلة', icon: '<path d="M4 6h16M4 12h16M4 18h10"/>' },
    { id: 'say', label: 'الأقوال', icon: '<path d="M21 12a8 8 0 1 1-3.1-6.3"/><path d="M8 10h8M8 14h5"/>' },
    { id: 'tl', label: 'الخيط الزمني', icon: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>' },
    { id: 'th', label: 'النظرية', icon: '<path d="M12 3v4M5 8l3 2M19 8l-3 2"/><rect x="7" y="12" width="10" height="8" rx="2"/>' },
    { id: 'acc', label: 'الاتهام', icon: '<path d="M12 3l8 4v5c0 5-3.4 8.2-8 9-4.6-.8-8-4-8-9V7z"/><path d="M9 12l2 2 4-4"/>' }
  ];

  function fresh() {
    return { started: false, opened: {}, pinned: {}, notes: 3, hintsUsed: [], tab: 'ev', accused: null, evPicked: null, solved: false, tries: 0 };
  }
  function save() {
    try {
      var s = JSON.stringify(state);
      if (window.Android && Android.saveData) Android.saveData(s); else localStorage.setItem(SAVE_KEY, s);
    } catch (e) {}
  }
  function load() {
    try {
      var raw = (window.Android && Android.loadData) ? Android.loadData() : localStorage.getItem(SAVE_KEY);
      if (!raw) return null;
      var o = JSON.parse(raw);
      return o && o.started ? o : null;
    } catch (e) { return null; }
  }

  /* ---------- navigation ---------- */
  var CANON = ['sc-title', 'sc-brief', 'sc-hub'];
  function stackFor(id) {
    if (id === 'sc-title') return ['sc-title'];
    if (id === 'sc-brief') return ['sc-title', 'sc-brief'];
    if (id === 'sc-hub') return CANON.slice();
    if (id === 'sc-about') return ['sc-title', 'sc-about'];
    if (id === 'sc-verdict') return CANON.concat(['sc-verdict']);
    return CANON.concat([id]);
  }
  function go(id, remember) {
    var cur = $('.screen.show');
    var next = $('#' + id);
    if (!next) return;
    if (cur && cur !== next) cur.classList.remove('show');
    next.classList.add('show');
    var sc = next.querySelector('.scroll');
    if (sc) sc.scrollTop = 0;
    if (remember !== false) stack = stackFor(id);
    reveal(next);
  }
  function back() {
    if ($('#picker').classList.contains('show')) { closePicker(); return; }
    if (stack.length > 1) {
      stack.pop();
      var id = stack[stack.length - 1];
      var cur = $('.screen.show');
      var next = $('#' + id);
      if (cur && next) { cur.classList.remove('show'); next.classList.add('show'); reveal(next); }
      return;
    }
    go('sc-title', false);
  }
  function reveal(el) {
    numFix(el);
    var sc = el.querySelector('.scroll');
    if (!sc) return;
    var kids = Array.prototype.slice.call(sc.children);
    kids.forEach(function (k, i) {
      k.classList.remove('in');
      k.classList.add('rv');
      k.style.transitionDelay = Math.min(i * 45, 320) + 'ms';
    });
    requestAnimationFrame(function () {
      requestAnimationFrame(function () {
        kids.forEach(function (k) { k.classList.add('in'); });
      });
    });
  }
  function toast(msg) {
    var t = $('#toast');
    t.textContent = msg;
    t.classList.add('show');
    clearTimeout(t._t);
    t._t = setTimeout(function () { t.classList.remove('show'); }, 2600);
  }


  function numFix(root) {
    if (!root) return;
    var re = /[\u0660-\u0669]+(?::[\u0660-\u0669]+)?/g;
    var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null);
    var nodes = [], n;
    while ((n = walker.nextNode())) { if (n.parentNode && n.parentNode.classList && n.parentNode.classList.contains('num')) continue; if (re.test(n.nodeValue)) nodes.push(n); re.lastIndex = 0; }
    nodes.forEach(function (t) {
      var parts = t.nodeValue.split(/([\u0660-\u0669]+(?::[\u0660-\u0669]+)?)/);
      var frag = document.createDocumentFragment();
      parts.forEach(function (p) {
        if (/^[\u0660-\u0669]+(?::[\u0660-\u0669]+)?$/.test(p)) {
          var sp = document.createElement('span'); sp.className = 'num'; sp.textContent = p; frag.appendChild(sp);
        } else if (p) frag.appendChild(document.createTextNode(p));
      });
      t.parentNode.replaceChild(frag, t);
    });
  }

  /* ---------- brief ---------- */
  function renderBrief() {
    var b = CASE.brief, h = '';
    h += '<div class="card"><div class="card-title">' + CASE.meta.code + ' — ' + CASE.meta.title + '</div>' +
      '<div class="card-meta">' + CASE.meta.place + '<br>' + CASE.meta.when + '</div></div>';
    h += '<p class="body">' + b.lead + '</p>';
    h += '<h2 class="sec">بيانات ثابتة</h2>';
    b.facts.forEach(function (f) {
      h += '<div class="card" style="padding:12px 14px"><div class="card-meta" style="color:var(--amber);font-size:11px;font-weight:700">' + f[0] + '</div><div style="font-size:13.5px;line-height:1.8;margin-top:2px">' + f[1] + '</div></div>';
    });
    h += '<h2 class="sec">المشتبه فيهم</h2>';
    CASE.suspects.forEach(function (s) {
      h += '<div class="sus"><div class="avatar ' + s.tone + '">' + s.initial + '</div><div><div class="sus-name">' + s.name +
        '</div><div class="sus-role">' + s.age + ' سنة — ' + s.role + '</div></div></div>';
    });
    h += '<h2 class="sec">إزاي تلعب</h2>';
    b.how.forEach(function (t, i) {
      h += '<div class="step"><div class="step-n">' + (i + 1) + '</div><div class="step-b">' + t + '</div></div>';
    });
    $('#brief-body').innerHTML = h;
    $('#brief-chip').textContent = progressText();
  }
  function progressText() {
    var p = Object.keys(state.pinned).length;
    return p ? ('ربطت ' + p + ' من ٦') : 'جديد';
  }

  /* ---------- hub ---------- */
  function renderHub(tab) {
    state.tab = tab; save();
    $('#hub-title').textContent = (TABS.filter(function (t) { return t.id === tab; })[0] || TABS[0]).label;
    $('#hub-hints').textContent = 'دفتر المحقق · ' + state.notes;
    var tb = TABS.map(function (t) {
      return '<button class="tab ' + (t.id === tab ? 'on' : '') + '" data-tab="' + t.id + '">' +
        '<svg viewBox="0 0 24 24">' + t.icon + '</svg><span>' + t.label + '</span></button>';
    }).join('');
    $('#tabbar').innerHTML = tb;
    if (tab === 'ev') renderEvidenceList();
    else if (tab === 'say') renderStatements();
    else if (tab === 'tl') renderTimeline();
    else if (tab === 'th') renderTheory();
    else renderAccuseTab();
    reveal($('#sc-hub'));
  }

  function renderEvidenceList() {
    var h = '<p class="small" style="margin:2px 2px 14px">' + (Object.keys(state.opened).length) + ' من ' + CASE.evidence.length + ' دليل اتفتح. الصور فيها تفاصيل مستخبية.</p>';
    CASE.evidence.forEach(function (e) {
      var thumb = e.thumb ? 'style="background-image:url(' + e.thumb + ')"' : '';
      h += '<button class="ev ' + (state.opened[e.id] ? 'open' : '') + '" data-ev="' + e.id + '">' +
        '<div class="ev-thumb" ' + thumb + '>' + (e.thumb ? '' : (e.icon || '📄')) + '</div>' +
        '<div class="ev-main"><div class="ev-name">' + e.title + '</div><div class="ev-sub">' + e.tag + '</div></div>' +
        '<div class="ev-dot"></div></button>';
    });
    $('#hub-body').innerHTML = h;
  }

  function renderStatements() {
    var h = '<p class="small" style="margin:2px 2px 14px">دوس على المتهم تقرأ أقواله. الجملة اللي فيها كذب علّمها، وبعدها اختار الدليل اللي بيكذّبها.</p>';
    CASE.suspects.forEach(function (s) {
      var n = s.lines.filter(function (l) { return state.pinned[l.id]; }).length;
      h += '<button class="sus" data-say="' + s.id + '"><div class="avatar ' + s.tone + '">' + s.initial + '</div>' +
        '<div><div class="sus-name">' + s.name + '</div><div class="sus-role">' + s.age + ' سنة — ' + s.role + '</div></div>' +
        (n ? '<div class="pin-badge">' + n + ' مربوطة</div>' : '') + '</button>';
    });
    $('#hub-body').innerHTML = h;
  }

  function renderTimeline() {
    var h = '<p class="small" style="margin:2px 2px 16px">الأوقات اللي اتأكدت من الملف. النقط الحمرا هي اللي تستاهل وقفة.</p><div class="tl">';
    CASE.timeline.forEach(function (r) {
      h += '<div class="tlrow ' + (r.hot ? 'hot' : '') + '"><div class="tt">' + r.t + '</div><div class="tx">' + r.x + '</div></div>';
    });
    h += '</div>';
    $('#hub-body').innerHTML = h;
  }

  function renderTheory() {
    var total = Object.keys(CASE.links).length, got = Object.keys(state.pinned).length;
    var h = '<div class="card"><div class="card-title">نظريتك</div><div class="card-meta">' + got + ' خيط مربوط من ' + total +
      '. كل خيط بتربطه بيديك ملاحظة زيادة في الدفتر.</div></div>';
    CASE.suspects.forEach(function (s) {
      h += '<h2 class="sec">' + s.name + '</h2>';
      s.lines.forEach(function (l) {
        var p = state.pinned[l.id];
        var link = CASE.links[l.id];
        h += '<div class="sayline ' + (p ? 'pinned' : '') + '"><div class="txt">«' + l.text + '»</div>';
        if (p) {
          h += '<div class="pinned-note"><svg class="pin-ico" viewBox="0 0 24 24" fill="none" stroke="#E0A93B" stroke-width="2"><path d="M12 17v5M9 3h6l-1 6 3 3v2H7v-2l3-3z"/></svg><span>' + link.note + '</span></div>';
        } else {
          h += '<div class="actions"><button class="flagbtn" data-jump="' + s.id + '">الجملة دي لسه مفتوحة</button></div>';
        }
        h += '</div>';
      });
    });
    if (got === total) h += '<div class="card" style="border-color:var(--line);background:rgba(224,169,59,.07)"><div class="card-title" style="color:var(--amber)">نظريتك كاملة</div><div class="card-meta">كل الكذب في الملف مربوط بدليله. الوقت المناسب إنك توجه الاتهام.</div></div>';
    $('#hub-body').innerHTML = h;
  }

  function renderAccuseTab() {
    var got = Object.keys(state.pinned).length;
    var h = '<div class="card"><div class="card-title">قبل الاتهام</div><div class="card-meta">' + (got < 6
      ? 'لسه فيه ' + (6 - got) + ' جملة كاذبة ما ربطتهاش بدليلها. تقدر تتهم برضه، بس الاتهام محتاج دليل قوي.'
      : 'نظريتك كاملة. اختار المتهم، وبعدها الدليل اللي بيثبت كلامك.') + '</div></div>';
    h += '<p class="body">النيابة مش هتقبل اتهام على الشك. لازم واحد بس، ودليل مادي واحد على الأقل.</p>';
    h += '<button class="btn primary wide" id="btn-start-accuse" style="margin-top:8px">وجّه الاتهام</button>';
    if (state.solved) h += '<div class="card" style="margin-top:14px"><div class="card-title" style="color:var(--amber)">القضية اتحلت</div><div class="card-meta">تقدر تعيد القضية من الأول من شاشة «عن التطبيق».</div></div>';
    $('#hub-body').innerHTML = h;
  }

  /* ---------- evidence item ---------- */
  function openItem(id) {
    var e = CASE.evidence.filter(function (x) { return x.id === id; })[0];
    if (!e) return;
    state.opened[id] = true; save();
    $('#item-title').textContent = e.title;
    $('#item-tag').textContent = e.tag;
    var h = '';
    if (e.photo) {
      h += '<div class="photo"><img src="' + e.photo.src + '" alt="">';
      (e.photo.spots || []).forEach(function (s, i) {
        h += '<button class="hotspot" data-spot="' + i + '" style="left:' + s.x + '%;top:' + s.y + '%"></button>';
      });
      h += '</div>';
      if (e.caption) h += '<div class="caption">' + e.caption + '</div>';
      if ((e.photo.spots || []).length) {
        h += '<div class="chips">' + e.photo.spots.map(function (s, i) {
          return '<button class="chip2" data-spot="' + i + '">' + s.label + '</button>';
        }).join('') + '</div><div class="spotcard" id="spot-card"></div>';
      }
    }
    if (e.plan) h += planSvg();
    if (e.table) {
      h += '<table class="tbl"><thead><tr>' + e.table.head.map(function (c) { return '<th>' + c + '</th>'; }).join('') + '</tr></thead><tbody>';
      e.table.rows.forEach(function (r, i) {
        var cls = (e.table.key || []).indexOf(i) >= 0 ? 'key' : '';
        h += '<tr class="' + cls + '">' + r.map(function (c) { return '<td>' + c + '</td>'; }).join('') + '</tr>';
      });
      h += '</tbody></table>';
    }
    if (e.chat) {
      h += '<div class="chat">';
      e.chat.forEach(function (m) {
        h += '<div class="msg ' + m.side + '">';
        if (m.who) h += '<div class="who">' + m.who + '</div>';
        if (m.voice) {
          h += '<div class="voice"><div class="wave">' + [6, 12, 8, 16, 10, 14, 7, 11].map(function (v) { return '<i style="height:' + v + 'px"></i>'; }).join('') + '</div><span>' + m.voice + '</span></div>';
        }
        if (m.text) h += '<div>' + m.text + '</div>';
        if (m.photo) h += '<div style="margin-top:7px;font-size:11.5px;color:var(--cream-dim)">📷 ' + m.photo + '</div>';
        h += '</div>';
      });
      h += '</div>';
    }
    if (e.people) {
      e.people.forEach(function (p) {
        h += '<div class="card"><div class="card-title" style="font-size:13.5px;color:var(--amber)">' + p.who + '</div><div class="card-meta" style="color:rgba(243,237,226,.85)">«' + p.text + '»</div></div>';
      });
    }
    if (e.body) e.body.forEach(function (p) { h += '<p class="body">' + p + '</p>'; });
    $('#item-body').innerHTML = h;
    var card = $('#spot-card');
    function showSpot(i) {
      var s = e.photo.spots[i];
      $$('.hotspot', $('#item-body')).forEach(function (x) { x.classList.remove('on'); });
      $$('.chip2', $('#item-body')).forEach(function (x) { x.classList.remove('on'); });
      var hs = $('.hotspot[data-spot="' + i + '"]', $('#item-body'));
      var ch = $('.chip2[data-spot="' + i + '"]', $('#item-body'));
      if (hs) hs.classList.add('on');
      if (ch) ch.classList.add('on');
      card.innerHTML = '<b>' + s.label + ':</b> ' + s.note;
      card.classList.add('show');
    }
    $$('.hotspot, .chip2', $('#item-body')).forEach(function (b) {
      b.addEventListener('click', function () { showSpot(+b.dataset.spot); });
    });
    go('sc-item');
  }

  function planSvg() {
    return '<svg class="plan" viewBox="0 0 340 262" xmlns="http://www.w3.org/2000/svg">' +
      '<rect x="6" y="6" width="328" height="250" rx="7" fill="#0a1018" stroke="rgba(224,169,59,.3)"/>' +
      '<rect x="18" y="18" width="152" height="128" fill="rgba(224,169,59,.06)" stroke="rgba(224,169,59,.45)"/>' +
      '<text x="94" y="36" fill="#E0A93B" font-size="10" text-anchor="middle">استوديو «الضوء الأخير»</text>' +
      '<rect x="26" y="46" width="64" height="52" fill="rgba(179,56,47,.14)" stroke="rgba(179,56,47,.5)"/>' +
      '<text x="58" y="76" fill="#e6a09a" font-size="8.5" text-anchor="middle">الدارك روم</text>' +
      '<rect x="98" y="46" width="60" height="30" fill="rgba(243,237,226,.05)" stroke="rgba(243,237,226,.18)"/>' +
      '<text x="128" y="65" fill="rgba(243,237,226,.62)" font-size="8" text-anchor="middle">المكتب</text>' +
      '<rect x="98" y="82" width="60" height="26" fill="rgba(243,237,226,.05)" stroke="rgba(243,237,226,.18)"/>' +
      '<text x="128" y="99" fill="rgba(243,237,226,.62)" font-size="8" text-anchor="middle">الخزنة</text>' +
      '<text x="94" y="137" fill="rgba(224,169,59,.85)" font-size="7.5" text-anchor="middle">باب الاستوديو</text>' +
      '<rect x="196" y="18" width="124" height="128" fill="rgba(125,139,176,.08)" stroke="rgba(125,139,176,.4)"/>' +
      '<text x="258" y="38" fill="#aab6d4" font-size="10" text-anchor="middle">شقة ٧</text>' +
      '<text x="258" y="53" fill="rgba(243,237,226,.5)" font-size="8" text-anchor="middle">نادية فهمي</text>' +
      '<circle cx="232" cy="84" r="4.5" fill="rgba(179,56,47,.65)"/>' +
      '<text x="232" y="100" fill="#e6a09a" font-size="7.5" text-anchor="middle">البالطو</text>' +
      '<text x="258" y="137" fill="rgba(170,182,212,.85)" font-size="7.5" text-anchor="middle">باب شقة ٧</text>' +
      '<rect x="6" y="146" width="328" height="40" fill="rgba(243,237,226,.045)" stroke="rgba(243,237,226,.12)"/>' +
      '<text x="170" y="170" fill="rgba(243,237,226,.55)" font-size="9" text-anchor="middle">الممر</text>' +
      '<path d="M150 146 q9 9 0 9" fill="none" stroke="rgba(224,169,59,.75)"/>' +
      '<path d="M214 146 q-9 9 0 9" fill="none" stroke="rgba(170,182,212,.75)"/>' +
      '<rect x="20" y="196" width="46" height="50" fill="none" stroke="rgba(243,237,226,.22)"/>' +
      '<text x="43" y="218" fill="rgba(243,237,226,.45)" font-size="7.5" text-anchor="middle">أسانسير</text>' +
      '<text x="43" y="232" fill="rgba(179,56,47,.85)" font-size="7.5" text-anchor="middle">عطل</text>' +
      '<rect x="250" y="196" width="80" height="50" fill="none" stroke="rgba(243,237,226,.22)"/>' +
      '<path d="M250 210 h80 M250 224 h80" stroke="rgba(243,237,226,.25)" stroke-width="1"/>' +
      '<text x="290" y="241" fill="rgba(243,237,226,.5)" font-size="8" text-anchor="middle">السلم</text>' +
      '</svg>';
  }

  /* ---------- statement ---------- */
  function openSay(id) {
    var s = CASE.suspects.filter(function (x) { return x.id === id; })[0];
    if (!s) return;
    $('#say-title').textContent = s.name;
    var n = s.lines.filter(function (l) { return state.pinned[l.id]; }).length;
    $('#say-chip').textContent = n ? n + ' مربوطة' : s.age + ' سنة';
    var h = '<div class="sus" style="background:transparent;border:0;padding:0 2px 6px"><div class="avatar ' + s.tone + '">' + s.initial +
      '</div><div><div class="sus-name">' + s.name + '</div><div class="sus-role">' + s.age + ' سنة — ' + s.role + '</div></div></div>';
    h += '<p class="small" style="margin:0 2px 14px">أقوال المتهم في محضر التحقيق.</p>';
    s.lines.forEach(function (l) {
      var p = state.pinned[l.id];
      h += '<div class="sayline ' + (p ? 'pinned' : '') + '" id="line-' + l.id + '"><div class="txt">«' + l.text + '»</div>';
      if (p) {
        h += '<div class="pinned-note"><svg class="pin-ico" viewBox="0 0 24 24" fill="none" stroke="#E0A93B" stroke-width="2"><path d="M12 17v5M9 3h6l-1 6 3 3v2H7v-2l3-3z"/></svg><span>' + CASE.links[l.id].note + '</span></div>';
      } else {
        h += '<div class="actions"><button class="flagbtn" data-flag="' + l.id + '">الجملة دي فيها كذب</button></div>';
      }
      h += '</div>';
    });
    $('#say-body').innerHTML = h;
    go('sc-say');
  }

  function pickEvidence(statementId) {
    var h = '<div class="picker-head">اختار الدليل اللي بيكذّب الجملة</div><div class="picker-list">';
    CASE.evidence.forEach(function (e) {
      h += '<button class="pickrow" data-pick="' + e.id + '"><div class="ev-thumb" ' +
        (e.thumb ? 'style="background-image:url(' + e.thumb + ')"' : '') + '>' + (e.thumb ? '' : (e.icon || '📄')) +
        '</div><div class="ev-main"><div class="ev-name">' + e.title + '</div><div class="ev-sub">' + e.tag + '</div></div></button>';
    });
    h += '</div>';
    $('#picker-inner').innerHTML = h;
    $('#picker').classList.add('show');
    $$('#picker-inner .pickrow').forEach(function (b) {
      b.addEventListener('click', function () {
        var ev = b.dataset.pick;
        closePicker();
        judge(statementId, ev);
      });
    });
  }
  function closePicker() { $('#picker').classList.remove('show'); }

  function judge(sid, evId) {
    var link = CASE.links[sid];
    var line = $('#line-' + sid);
    if (link && link.ev === evId) {
      state.pinned[sid] = true;
      var before = state.notes;
      state.notes = Math.min(6, state.notes + 1);
      save();
      if (window.Android && Android.vibrate) Android.vibrate(18);
      toast('ربط صح. الدليل بيكذّب الجملة.' + (state.notes > before ? ' +ملاحظة في الدفتر' : ''));
      markPinned(sid);
      updateHints();
    } else {
      if (line) {
        line.classList.add('lie');
        setTimeout(function () { line.classList.remove('lie'); }, 700);
      }
      toast('الدليل ده مش بيثبت إن الجملة كذب. بص على الأدلة تاني.');
    }
  }

  function markPinned(sid) {
    var el = $('#line-' + sid);
    if (!el) return;
    el.classList.add('pinned');
    var acts = el.querySelector('.actions');
    if (acts) acts.parentNode.removeChild(acts);
    if (!el.querySelector('.pinned-note')) {
      var n = document.createElement('div');
      n.className = 'pinned-note';
      n.innerHTML = '<svg class="pin-ico" viewBox="0 0 24 24" fill="none" stroke="#E0A93B" stroke-width="2"><path d="M12 17v5M9 3h6l-1 6 3 3v2H7v-2l3-3z"/></svg><span>' + CASE.links[sid].note + '</span>';
      el.appendChild(n);
      numFix(el);
    }
    var s = CASE.suspects.filter(function (x) { return x.lines.some(function (l) { return l.id === sid; }); })[0];
    if (s) {
      var cnt = s.lines.filter(function (l) { return state.pinned[l.id]; }).length;
      $('#say-chip').textContent = cnt + ' مربوطة';
    }
    if (el.scrollIntoView) el.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  }

  /* ---------- hints ---------- */
  function openHints() {
    if (state.notes <= 0) { toast('خلصت ملاحظاتك. اربط خيوط صح والدفتر هيزيد.'); return; }
    var next = CASE.hints[state.hintsUsed.length];
    if (!next) { toast('مفيش ملاحظات تانية في الدفتر. كل حاجة قدامك في الملف.'); return; }
    state.notes--; state.hintsUsed.push(next.q); save(); updateHints();
    var h = '<div class="picker-head">ملاحظة ' + state.hintsUsed.length + ' من ' + CASE.hints.length + '</div><div class="picker-list">' +
      '<div class="card" style="margin:2px 0 12px"><div class="card-title" style="color:var(--amber);font-size:13.5px">' + next.q + '</div>' +
      '<div class="card-meta" style="color:rgba(243,237,226,.88)">' + next.a + '</div></div>' +
      '<div class="small" style="text-align:center">فاضل في الدفتر: ' + state.notes + '</div></div>';
    $('#picker-inner').innerHTML = h;
    numFix($('#picker-inner'));
    $('#picker').classList.add('show');
  }
  function updateHints() {
    var el = $('#hub-hints');
    if (el) el.textContent = 'دفتر المحقق · ' + state.notes;
  }

  /* ---------- accusation ---------- */
  var acc = { suspect: null, ev: null };
  function startAccuse() {
    acc = { suspect: null, ev: null };
    go('sc-accuse');
    renderAccStep1();
  }
  function renderAccStep1() {
    $('#acc-chip').textContent = 'الخطوة ١ من ٢';
    var h = '<p class="body">مين اللي عملها؟ اختار واحد بس.</p>';
    CASE.suspects.forEach(function (s) {
      h += '<button class="sus" data-acc-sus="' + s.id + '"><div class="avatar ' + s.tone + '">' + s.initial +
        '</div><div><div class="sus-name">' + s.name + '</div><div class="sus-role">' + s.age + ' سنة — ' + s.role + '</div></div></button>';
    });
    $('#acc-body').innerHTML = h;
    $$('[data-acc-sus]').forEach(function (b) {
      b.addEventListener('click', function () { acc.suspect = b.dataset.accSus; renderAccStep2(); });
    });
  }
  function renderAccStep2() {
    $('#acc-chip').textContent = 'الخطوة ٢ من ٢';
    var s = CASE.suspects.filter(function (x) { return x.id === acc.suspect; })[0];
    var h = '<div class="card"><div class="card-meta">المتهم: <b style="color:var(--cream)">' + s.name + '</b></div></div>';
    h += '<p class="body">وإيه الدليل اللي بيثبت إنه هو؟ اختار دليل واحد.</p>';
    CASE.evidence.forEach(function (e) {
      h += '<button class="ev" data-acc-ev="' + e.id + '"><div class="ev-thumb" ' +
        (e.thumb ? 'style="background-image:url(' + e.thumb + ')"' : '') + '>' + (e.thumb ? '' : (e.icon || '📄')) +
        '</div><div class="ev-main"><div class="ev-name">' + e.title + '</div><div class="ev-sub">' + e.tag + '</div></div></button>';
    });
    h += '<button class="btn ghost wide" id="acc-back-step" style="margin-top:8px">رجوع لاختيار المتهم</button>';
    $('#acc-body').innerHTML = h;
    $('#sc-accuse .scroll').scrollTop = 0;
    $$('[data-acc-ev]').forEach(function (b) {
      b.addEventListener('click', function () { acc.ev = b.dataset.accEv; confirmAccuse(); });
    });
    $('#acc-back-step').addEventListener('click', renderAccStep1);
  }
  function confirmAccuse() {
    var s = CASE.suspects.filter(function (x) { return x.id === acc.suspect; })[0];
    var e = CASE.evidence.filter(function (x) { return x.id === acc.ev; })[0];
    var h = '<div class="picker-head">تأكيد الاتهام</div><div class="picker-list">' +
      '<div class="card"><div class="card-meta">المتهم: <b style="color:var(--cream)">' + s.name + '</b><br>الدليل: <b style="color:var(--cream)">' + e.title + '</b></div></div>' +
      '<button class="btn primary wide" id="acc-go" style="margin-top:6px">أكّد الاتهام</button>' +
      '<button class="btn ghost wide" id="acc-cancel" style="margin-top:9px">رجوع</button></div>';
    $('#picker-inner').innerHTML = h;
    $('#picker').classList.add('show');
    $('#acc-cancel').addEventListener('click', closePopupOnly);
    $('#acc-go').addEventListener('click', function () { closePopupOnly(); doAccuse(); });
  }
  function closePopupOnly() { $('#picker').classList.remove('show'); }

  function doAccuse() {
    state.tries++;
    var right = (acc.suspect === CASE.solution.culprit) &&
      (acc.ev === CASE.solution.proof || CASE.evidence.filter(function (x) { return x.id === acc.ev; })[0].decisive);
    if (right && acc.suspect === CASE.solution.culprit) { state.solved = true; }
    save();
    showVerdict(right);
  }

  function showVerdict(right) {
    var sol = CASE.solution;
    var h = '<div class="verdict-head"><div class="vmark ' + (right ? 'ok' : 'no') + '">' + (right ? '✓' : '✕') + '</div>' +
      '<h2 class="vhead">' + (right ? 'القضية اتحلت' : 'اتهام في غير محله') + '</h2>' +
      '<div class="vsub">' + (right
        ? 'النيابة قبلت الاتهام. القاتل هو ' + CASE.suspects.filter(function (x) { return x.id === sol.culprit; })[0].name + '.'
        : (CASE.wrong[acc.suspect] || 'الاتهام ده مش هيمشي قدام النيابة.')) + '</div></div>';
    h += '<div class="scroll" style="padding:0 16px 26px"><h2 class="sec">الحل الكامل — خطوة بخطوة</h2>';
    sol.steps.forEach(function (t, i) {
      h += '<div class="step"><div class="step-n">' + (i + 1) + '</div><div class="step-b">' + t + '</div></div>';
    });
    h += '<h2 class="sec">ليه مش هما</h2>';
    sol.whyNot.forEach(function (w) {
      h += '<div class="card"><div class="card-title" style="font-size:13.5px">' + w.who + '</div><div class="card-meta" style="color:rgba(243,237,226,.85)">' + w.text + '</div></div>';
    });
    h += '<h2 class="sec">الخلاصة</h2><p class="body">' + sol.closing + '</p>';
    h += '<div style="display:flex;flex-direction:column;gap:10px;margin-top:18px">';
    if (!right) h += '<button class="btn ghost wide" id="v-retry">أرجع أحاول تاني</button>';
    h += '<button class="btn primary wide" id="v-hub">رجوع لملف التحقيق</button></div></div>';
    $('#verdict-body').innerHTML = h;
    $('#sc-verdict').querySelectorAll('.scroll')[0].scrollTop = 0;
    go('sc-verdict');
    var r = $('#v-retry');
    if (r) r.addEventListener('click', function () { startAccuse(); });
    $('#v-hub').addEventListener('click', function () { renderHub(state.tab || 'ev'); go('sc-hub'); });
  }

  /* ---------- about ---------- */
  function renderAbout() {
    var h = '<div class="card"><div class="card-title">' + CASE.meta.title + '</div>' +
      '<div class="card-meta">قضية واحدة كاملة، من غير نت ومن غير حساب. كل الأدلة جوه اللعبة — مفيش معلومة من برة اللعبة محتاجة عشان تحل القضية.</div></div>';
    h += '<h2 class="sec">الحفظ</h2><p class="small">اللعبة بتحفظ اللي فتحته والخيوط اللي ربطتها لوحدها. لو قفلت التطبيق ورجعت، هتكمل من نفس المكان.</p>';
    h += '<h2 class="sec">التحديث</h2><div class="update-row">' +
      '<button class="btn ghost" id="btn-check" style="flex:1">تحقق من التحديث</button>' +
      '<button class="btn ghost" id="btn-reset" style="flex:1;color:#ff9a8f;border-color:rgba(179,56,47,.4)">ابدأ القضية من الأول</button></div>' +
      '<div class="update-state" id="update-state"></div>';
    h += '<div class="credit"><div>Designed by Mohamed Ibrahim</div><div>© 2027 All rights reserved</div><div class="verline">v' + VERSION + '</div></div>';
    $('#about-body').innerHTML = h;
    $('#btn-check').addEventListener('click', function () {
      var st = $('#update-state');
      if (window.Android && Android.checkUpdate) { st.textContent = 'بيدور على تحديث…'; Android.checkUpdate(); }
      else st.textContent = 'التحديث بيشتغل على الموبايل بس.';
    });
    $('#btn-reset').addEventListener('click', function () {
      state = fresh(); state.started = true; save();
      hasSave = true;
      renderBrief(); renderHub('ev');
      toast('القضية رجعت من الأول.');
      go('sc-title', false);
    });
    window.updateState = function (txt) { var st = $('#update-state'); if (st) st.textContent = txt; };
    go('sc-about');
  }

  /* ---------- wiring ---------- */
  function wire() {
    function beginNew() {
      state = fresh(); state.started = true; save();
      renderBrief(); renderHub('ev'); go('sc-brief');
      hasSave = true;
    }
    $('#btn-start').addEventListener('click', function () {
      if (!hasSave) { beginNew(); return; }
      var h = '<div class="picker-head">تبدأ القضية من الأول؟</div><div class="picker-list">' +
        '<div class="card"><div class="card-meta">كل اللي فتحته والخيوط اللي ربطتها هيتمسح، ومش هينفع ترجع تاني.</div></div>' +
        '<button class="btn ghost wide" id="wipe-yes" style="color:#ff9a8f;border-color:rgba(179,56,47,.45);margin-top:6px">أيوة، ابدأ من الأول</button>' +
        '<button class="btn primary wide" id="wipe-no" style="margin-top:9px">لا، كمّل اللي أنا فيه</button></div>';
      $('#picker-inner').innerHTML = h;
      $('#picker').classList.add('show');
      $('#wipe-yes').addEventListener('click', function () { closePopupOnly(); beginNew(); toast('القضية رجعت من الأول.'); });
      $('#wipe-no').addEventListener('click', function () {
        closePopupOnly();
        renderBrief(); renderHub(state.tab || 'ev'); go('sc-hub');
      });
    });
    $('#btn-continue').addEventListener('click', function () {
      renderBrief(); renderHub(state.tab || 'ev');
      go('sc-hub');
    });
    $('#btn-about').addEventListener('click', renderAbout);
    $('#btn-open-file').addEventListener('click', function () { renderHub(state.tab || 'ev'); go('sc-hub'); });
    $('#hub-hints').addEventListener('click', openHints);
    $('#item-back').addEventListener('click', back);
    $('#say-back').addEventListener('click', back);
    $('#acc-back').addEventListener('click', back);
    $('#picker').addEventListener('click', function (ev) { if (ev.target === $('#picker')) closePicker(); });

    document.addEventListener('click', function (ev) {
      var t = ev.target.closest ? ev.target.closest('[data-go],[data-tab],[data-ev],[data-say],[data-flag],[data-jump]') : null;
      if (!t) {
        var s = ev.target.closest ? ev.target.closest('[data-acc-sus],[data-acc-ev]') : null;
        if (s) return;
        return;
      }
      if (t.dataset.go) { back(); return; }
      if (t.dataset.tab) { renderHub(t.dataset.tab); return; }
      if (t.dataset.ev) { openItem(t.dataset.ev); return; }
      if (t.dataset.say) { openSay(t.dataset.say); return; }
      if (t.dataset.flag) { pickEvidence(t.dataset.flag); return; }
      if (t.dataset.jump) { openSay(t.dataset.jump); return; }
    });
    document.addEventListener('click', function (ev) {
      var b = ev.target.closest ? ev.target.closest('#btn-start-accuse') : null;
      if (b) startAccuse();
    });
    window.onAndroidBack = function () {
      var cur = $('.screen.show');
      if (!cur) return 'menu';
      if ($('#picker').classList.contains('show')) { closePicker(); return 'handled'; }
      if (cur.id === 'sc-title') return 'menu';
      if (cur.id === 'sc-hub' || cur.id === 'sc-brief') { back(); return 'handled'; }
      if (cur.id === 'sc-verdict') { renderHub(state.tab || 'ev'); go('sc-hub'); return 'handled'; }
      back(); return 'handled';
    };
  }

  function boot() {
    var saved = load();
    state = saved || fresh();
    wire();
    if (saved) {
      hasSave = true;
      $('#btn-continue').hidden = false;
      $('#btn-start').textContent = 'ابدأ من الأول';
      renderBrief();
    } else {
      renderBrief();
    }
    go('sc-title', false);
    stack = ['sc-title'];
    document.documentElement.style.setProperty('--vh', window.innerHeight + 'px');
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();
})();
