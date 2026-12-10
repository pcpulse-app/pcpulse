/* ملف القضية — محرك فتح الملف الواحد */
window.Engine = (function () {
  'use strict';
  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var VERSION = (window.Android && Android.version) ? Android.version() : '1.1.0';
  var CASE = null, state = null, hooks = {}, stack = [];

  var AR = '٠١٢٣٤٥٦٧٨٩';
  function ar(n) { return String(n).replace(/[0-9]/g, function (d) { return AR[+d]; }); }

  var TABS = [
    { id: 'ev', label: 'الأدلة', icon: '<path d="M4 6h16M4 12h16M4 18h10"/>' },
    { id: 'say', label: 'الأقوال', icon: '<path d="M21 12a8 8 0 1 1-3.1-6.3"/><path d="M8 10h8M8 14h5"/>' },
    { id: 'tl', label: 'الخيط الزمني', icon: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>' },
    { id: 'th', label: 'النظرية', icon: '<path d="M12 3v4M5 8l3 2M19 8l-3 2"/><rect x="7" y="12" width="10" height="8" rx="2"/>' },
    { id: 'acc', label: 'الاتهام', icon: '<path d="M12 3l8 4v5c0 5-3.4 8.2-8 9-4.6-.8-8-4-8-9V7z"/><path d="M9 12l2 2 4-4"/>' }
  ];

  function fresh() {
    return {
      opened: {}, pinned: {}, marks: {}, notes: (CASE && CASE.notes) || 3, notesMax: (CASE && CASE.notesMax) || 6,
      hintsUsed: [], tab: 'ev', solved: false, tries: 0, reported: false
    };
  }
  function save() { if (hooks.save && state) hooks.save(state); }

  /* ---------- navigation ---------- */
  function base() { return ['sc-shelf', 'sc-brief', 'sc-hub']; }
  function stackFor(id) {
    if (id === 'sc-shelf') return ['sc-shelf'];
    if (id === 'sc-brief') return ['sc-shelf', 'sc-brief'];
    if (id === 'sc-hub') return base();
    if (id === 'sc-verdict') return base().concat(['sc-verdict']);
    return base().concat([id]);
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
    if (hooks.shelf) hooks.shelf();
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
    while ((n = walker.nextNode())) {
      if (n.parentNode && n.parentNode.classList && n.parentNode.classList.contains('num')) continue;
      if (re.test(n.nodeValue)) nodes.push(n);
      re.lastIndex = 0;
    }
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

  /* ---------- file cover + brief ---------- */
  function fileCode() { return 'ملف ٢٠٢٦ · ' + ar(46 + CASE.num); }
  function renderBrief() {
    var b = CASE.brief, h = '';
    h += '<div class="art-banner" style="background-image:url(u_folder_scene_' + CASE.num + '.png)"></div>';
    var cards = ['id', 'licence', 'contract', 'receipt'];
    h += '<div class="papers-strip">' + cards.map(function (k) {
      var sz = window.DocFill ? DocFill.size(k) : { w: 502, h: 332 };
      return '<button class="strip-card" data-doc="' + k + '" style="--k:' + (58 / sz.h).toFixed(4) +
        ';--tw:' + sz.w + 'px;--th:' + sz.h + 'px"><span class="strip-in">' +
        DocFill.render(k, CASE, CASE) + '</span></button>';
    }).join('') + '</div>';
    h += '<div class="file-cover">' +
      '<div class="fc-tab">' + fileCode() + '</div>' +
      '<div class="fc-body">' +
        '<div class="fc-kicker">موكل الملف</div>' +
        (pphoto(CASE.client ? CASE.client.id : '', CASE.client ? CASE.client.name : '') ? '<img class="fc-face" src="' + pphoto(CASE.client.id, CASE.client.name) + '" alt="">' : '') +
        '<div class="fc-client">' + (CASE.client ? CASE.client.name : '') + '</div>' +
        '<div class="fc-role">' + (CASE.client ? CASE.client.role : '') + '</div>' +
        '<div class="fc-rule"></div>' +
        '<div class="fc-meta"><span>' + CASE.title + '</span><span>' + CASE.when + '</span></div>' +
        '<div class="fc-meta dim">' + CASE.place + '</div>' +
        (state.solved ? '<div class="stamp-img"></div>' : '') +
      '</div></div>';
    h += '<div class="paper"><div class="paper-head">كلام الموكل</div><p class="body">' + CASE.story.intake + '</p></div>';
    h += '<div class="paper"><div class="paper-head">الملف</div><p class="body">' + b.lead + '</p></div>';
    h += '<h2 class="sec">بيانات ثابتة</h2>';
    b.facts.forEach(function (f) {
      h += '<div class="card tight"><div class="card-meta amber-xs">' + f[0] + '</div><div class="fact-v">' + f[1] + '</div></div>';
    });
    h += '<h2 class="sec">المشتبه فيهم</h2>';
    CASE.suspects.forEach(function (s) {
      h += '<div class="sus">' + avatar(s) + '<div><div class="sus-name">' + s.name +
        '</div><div class="sus-role">' + ar(s.age) + ' سنة — ' + s.role + '</div></div></div>';
    });
    h += '<h2 class="sec">إزاي تلعب</h2>';
    b.how.forEach(function (t, i) {
      h += '<div class="step"><div class="step-n">' + ar(i + 1) + '</div><div class="step-b">' + t + '</div></div>';
    });
    $('#brief-body').innerHTML = h;
    $('#brief-chip').textContent = progressText();
    $('#brief-title').textContent = fileCode();
  }
  function progressText() {
    var total = Object.keys(CASE.links).length;
    var p = Object.keys(state.pinned).length;
    return p ? ('ربطت ' + ar(p) + ' من ' + ar(total)) : 'ملف جديد';
  }

  /* ---------- hub ---------- */
  function renderHub(tab) {
    state.tab = tab; save();
    $('#hub-title').textContent = (TABS.filter(function (t) { return t.id === tab; })[0] || TABS[0]).label;
    $('#hub-hints').textContent = 'دفتر المحقق · ' + ar(state.notes);
    $('#tabbar').innerHTML = TABS.map(function (t) {
      return '<button class="tab ' + (t.id === tab ? 'on' : '') + '" data-tab="' + t.id + '">' +
        (t.img ? '<img src="' + t.img + '" alt="">' : '<svg viewBox="0 0 24 24">' + t.icon + '</svg>') +
        '<span>' + t.label + '</span></button>';
    }).join('');
    if (tab === 'ev') renderEvidenceList();
    else if (tab === 'say') renderStatements();
    else if (tab === 'tl') renderTimeline();
    else if (tab === 'th') renderTheory();
    else renderAccuseTab();
    reveal($('#sc-hub'));
  }

  function pphoto(id, name) {
    var m = window.PORTRAITS || {};
    var r = m['c' + CASE.num + '_' + id];
    if (r) return r;
    var b = window.PORTRAIT_BY_NAME || {};
    return name ? (b[String(name).trim()] || null) : null;
  }
  function avatar(s) {
    var src = pphoto(s.id);
    if (src) return '<div class="avatar ph"><img src="' + src + '" alt=""></div>';
    return '<div class="avatar ' + s.tone + '">' + s.initial + '</div>';
  }

  function docArt(e) {
    var t = (e.title || '') + ' ' + (e.tag || '');
    if (e.thumb || e.photo || e.chat || e.phone) return null;
    if (/الطب الشرعي|تشريح|طبي/.test(t)) return 'u_doc_forensic.png';
    if (/مكالمات|اتصالات|تليفون/.test(t)) return 'u_doc_calls.png';
    if (/بيانات|موكل|شخصية/.test(t)) return 'u_doc_client.png';
    if (/سجل|إنذار|انذار|حريق|قفل|باب/.test(t)) return 'u_doc_alarm.png';
    if (/معاينة|النيابة|محضر|تقرير/.test(t)) return 'u_doc_scene.png';
    if (/أدلة مادية/.test(t)) return 'u_envelope.png';
    if (e.kind === 'doc' || e.table) return 'u_paper_a4.png';
    return null;
  }

  function renderEvidenceList() {
    var h = '<div class="tools-strip">' +
      '<img src="u_icon1.png" alt=""><span>افتح الورقة</span>' +
      '<img src="u_icon3.png" alt=""><span>علّم الكذبة</span>' +
      '<img src="u_icon2.png" alt=""><span>اربط الدليل</span></div>';
    h += '<p class="small" style="margin:2px 2px 14px">' + ar(Object.keys(state.opened).length) + ' من ' + ar(CASE.evidence.length) + ' ورقة اتفتحت. الصور فيها تفاصيل مستخبية.</p>';
    CASE.evidence.forEach(function (e) {
      var art = e.thumb || docArt(e);
      var isDoc = !!(art && art !== e.thumb);
      var thumb = art ? 'style="background-image:url(' + art + ')"' : '';
      h += '<button class="ev ' + (state.opened[e.id] ? 'open' : '') + '" data-ev="' + e.id + '">' +
        '<div class="ev-thumb' + (art ? ' has-art' : '') + (isDoc ? ' doc' : '') + '" ' + thumb + '>' + (art ? '' : (e.icon || '📄')) + '</div>' +
        '<div class="ev-main"><div class="ev-name">' + e.title + '</div><div class="ev-sub">' + e.tag + '</div></div>' +
        '<div class="ev-dot"></div></button>';
    });
    $('#hub-body').innerHTML = h;
  }

  function renderStatements() {
    var h = '<p class="small" style="margin:2px 2px 14px">دوس على المتهم تقرأ أقواله في المحضر. الجملة اللي فيها كذب علّمها، وبعدها اختار الورقة اللي بتكذبها.</p>';
    CASE.suspects.forEach(function (s) {
      var n = s.lines.filter(function (l) { return state.pinned[l.id]; }).length;
      h += '<button class="sus" data-say="' + s.id + '">' + avatar(s) +
        '<div><div class="sus-name">' + s.name + '</div><div class="sus-role">' + ar(s.age) + ' سنة — ' + s.role + '</div></div>' +
        (n ? '<div class="pin-badge">' + ar(n) + ' مربوطة</div>' : '') + '</button>';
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
    var h = '<div class="paper"><div class="paper-head">نظريتك</div><p class="body">' + ar(got) + ' خيط مربوط من ' + ar(total) +
      '. كل خيط بتربطه بيديك ملاحظة زيادة في الدفتر.</p></div>';
    CASE.suspects.forEach(function (s) {
      h += '<h2 class="sec">' + s.name + '</h2>';
      s.lines.forEach(function (l) {
        var p = state.pinned[l.id];
        var link = CASE.links[l.id];
        h += '<div class="sayline ' + (p ? 'pinned' : '') + '"><div class="txt">«' + l.text + '»</div>';
        if (p) {
          h += '<div class="pinned-note"><img class="pin-ico" src="u_icon2.png" alt=""><span>' + link.note + '</span></div>';
        } else if (link) {
          h += '<div class="actions"><button class="flagbtn" data-jump="' + s.id + '">الجملة دي لسه مفتوحة</button></div>';
        }
        h += '</div>';
      });
    });
    if (got === total) h += '<div class="paper ok"><div class="paper-head">نظريتك كاملة</div><p class="body">كل الكذب في الملف مربوط بورقه. الوقت المناسب إنك توجه الاتهام.</p></div>';
    $('#hub-body').innerHTML = h;
  }

  function renderAccuseTab() {
    var total = Object.keys(CASE.links).length, got = Object.keys(state.pinned).length;
    var h = '<div class="paper"><div class="paper-head">قبل الاتهام</div><p class="body">' + (got < total
      ? 'لسه فيه ' + ar(total - got) + ' جملة كاذبة ما ربطتهاش بورقتها. تقدر توجه الاتهام برضه، بس المحكمة عايزة دليل.'
      : 'نظريتك كاملة. اختار المتهم، وبعدها الورقة اللي بتثبت كلامك.') + '</p></div>';
    h += '<p class="body">المحكمة مش هتقبل اتهام على الشك. لازم واحد بس، ودليل مادي واحد على الأقل.</p>';
    h += '<button class="btn primary wide" id="btn-start-accuse" style="margin-top:8px">وجّه الاتهام</button>';
    if (state.solved) h += '<div class="paper ok" style="margin-top:14px"><div class="paper-head">الملف اتقفل</div><p class="body">تقدر تقرا الحل تاني، أو ترجع لرف الملفات.</p></div>';
    $('#hub-body').innerHTML = h;
  }

  /* ---------- evidence item ---------- */
  function openItem(id) {
    var e = CASE.evidence.filter(function (x) { return x.id === id; })[0];
    if (!e) return;
    var isFirst = !state.opened[id];
    state.opened[id] = true; save();
    $('#item-title').textContent = e.title;
    $('#item-tag').textContent = e.tag;
    var h = '';
    if (e.phone) {
      h += '<div class="phonewrap"><img class="phoneshot" src="' + e.phone.src + '" alt=""></div>';
      if (e.phone.zoom) h += '<div class="letterzoom"><img src="' + e.phone.zoom + '" alt="">' +
        '<span class="docart-cap">الرسالة زي ما وصلت — مكبّرة</span></div>';
      if (e.caption) h += '<div class="caption">' + e.caption + '</div>';
    }
    var docs = [];
    if (window.DocFill && !e.photo && !e.chat && !e.phone && (e.kind === 'doc' || e.table)) {
      var dk = DocFill.keyFor(e);
      if (dk) docs.push({ mk: id, key: dk, arg: null });
    }
    if (!docs.length && e.people && e.people.length && window.DocFill) {
      e.people.forEach(function (p, i) {
        var bits = String(p.who || '').split('—');
        docs.push({
          mk: id + '_' + i, key: 'stmt',
          arg: {
            name: (bits[0] || '').trim(), role: (bits[1] || '').trim(),
            relation: /بواب|عامل|سائق|ممرض|محاسب|مهندس|طالب|مدرّس|مدرس|شيال/.test(bits[1] || '') ? 'جار من سكان العمارة' : (bits[1] || '').trim(),
            text: p.text,
            photo: (window.PORTRAIT_W || {})['w' + CASE.num + '_' + i] || null
          }
        });
      });
    }
    var filled = docs.length > 0;
    docs.forEach(function (d) {
      h += '<div class="docwrap' + (isFirst ? ' first-open' : '') + '"><div class="docstage">' + DocFill.render(d.key, CASE, d.arg) +
        '<canvas class="marklayer" width="1440" height="1920" data-mk="' + d.mk + '"></canvas></div></div>' +
        '<div class="markbar" data-for="' + d.mk + '">' +
        '<button class="mb on" data-tool="pen"><i class="mk mk-pen"></i>قلم تحديد</button>' +
        '<button class="mb" data-tool="circ"><i class="mk mk-circ"></i>دايرة</button>' +
        '<button class="mb" data-tool="off"><i class="mk mk-off"></i>قفل القلم</button>' +
        '<button class="mb" data-tool="zoom">تكبير</button>' +
        '<button class="mb" data-tool="undo">تراجع</button>' +
        '<button class="mb" data-tool="clear">مسح الكل</button></div>';
    });
    if (!filled && !e.photo && !e.chat && !e.phone && (e.kind === 'doc' || e.table)) {
      var da = docArt(e);
      if (da) h += '<div class="docart"><img src="' + da + '" alt="">' +
        '<span class="docart-cap">الورقة في الملف</span></div>';
    }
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
    if (e.table && !filled) {
      h += '<div class="tblwrap"><table class="tbl"><thead><tr>' + e.table.head.map(function (c) { return '<th>' + c + '</th>'; }).join('') + '</tr></thead><tbody>';
      e.table.rows.forEach(function (r, i) {
        var cls = (e.table.key || []).indexOf(i) >= 0 ? 'key' : '';
        h += '<tr class="' + cls + '">' + r.map(function (c) { return '<td>' + c + '</td>'; }).join('') + '</tr>';
      });
      h += '</tbody></table></div>';
    }
    if (e.chat) {
      h += '<div class="chat">';
      e.chat.forEach(function (m) {
        h += '<div class="msg ' + m.side + '">';
        if (m.who) h += '<div class="who">' + m.who + '</div>';
        if (m.voice) h += '<div class="voice"><div class="wave">' + [6, 12, 8, 16, 10, 14, 7, 11].map(function (v) { return '<i style="height:' + v + 'px"></i>'; }).join('') + '</div><span>' + m.voice + '</span></div>';
        if (m.text) h += '<div>' + m.text + '</div>';
        if (m.photo) h += '<div class="msg-photo">📷 ' + m.photo + '</div>';
        h += '</div>';
      });
      h += '</div>';
    }
    if (e.people) {
      e.people.forEach(function (p) {
        h += '<div class="card"><div class="card-title amber-sm">' + p.who + '</div><div class="card-meta body-dim">«' + p.text + '»</div></div>';
      });
    }
    if (e.body && !filled) e.body.forEach(function (p) { h += '<p class="body">' + p + '</p>'; });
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
    if (filled) mountMarks();
    go('sc-item');
  }

  /* ---------- طبقة التعليم على الورق ---------- */
  var markHandles = [];
  function mountMarks() {
    markHandles = [];
    if (!window.Mark) return;
    if (!state.marks) state.marks = {};
    $$('.docwrap').forEach(function (wrap) {
      var stage = wrap.querySelector('.docstage');
      var cv = wrap.querySelector('.marklayer');
      if (!stage || !cv) return;
      var mk = cv.dataset.mk || 'doc';
      var bar = document.querySelector('.markbar[data-for="' + mk + '"]');
      var zoomed = false;
      function fit() {
        var w = wrap.clientWidth || 360;
        var base = Math.max(0.28, Math.min(1, w / 720));
        var z = zoomed ? base * 2.1 : base;
        stage.style.zoom = z;
        wrap.style.height = Math.ceil(960 * z + 2) + 'px';
        wrap.classList.toggle('zoomed', zoomed);
      }
      fit();
      var mh = Mark.make(cv, state, mk, save);
      markHandles.push(mh);
      mh.setTool('pen');
      if (!bar) return;
      $$('.mb', bar).forEach(function (b) {
        b.addEventListener('click', function () {
          var t = b.dataset.tool;
          if (t === 'undo') return mh.undo();
          if (t === 'clear') return mh.clear();
          if (t === 'zoom') {
            zoomed = !zoomed; fit();
            b.classList.toggle('on', zoomed);
            if (zoomed) wrap.scrollLeft = wrap.scrollWidth;
            return;
          }
          $$('.mb', bar).forEach(function (x) {
            if (['pen', 'circ', 'off'].indexOf(x.dataset.tool) >= 0) x.classList.remove('on');
          });
          b.classList.add('on');
          mh.setTool(t === 'off' ? null : t);
        });
      });
    });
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
    $('#say-chip').textContent = n ? ar(n) + ' مربوطة' : ar(s.age) + ' سنة';
    var h = '<div class="sus flat">' + avatar(s) +
      '<div><div class="sus-name">' + s.name + '</div><div class="sus-role">' + ar(s.age) + ' سنة — ' + s.role + '</div></div></div>';
    h += '<p class="small" style="margin:0 2px 10px">أقوال المتهم في محضر التحقيق.</p>';
    var sp = pphoto(s.id);
    if (sp) {
      h += '<div class="docwrap"><div class="docstage">' +
        DocFill.render('stmt', CASE, { name: s.name, age: s.age, role: s.role, relation: s.role, text: s.lines.map(function (l) { return l.text; }).join(' '), photo: sp }) +
        '<canvas class="marklayer" width="1440" height="1920" data-mk="say_' + s.id + '"></canvas></div></div>' +
        '<div class="markbar" data-for="say_' + s.id + '">' +
        '<button class="mb on" data-tool="pen"><i class="mk mk-pen"></i>قلم تحديد</button>' +
        '<button class="mb" data-tool="circ"><i class="mk mk-circ"></i>دايرة</button>' +
        '<button class="mb" data-tool="off"><i class="mk mk-off"></i>قفل القلم</button>' +
        '<button class="mb" data-tool="zoom">تكبير</button>' +
        '<button class="mb" data-tool="undo">تراجع</button>' +
        '<button class="mb" data-tool="clear">مسح الكل</button></div>';
    }
    s.lines.forEach(function (l) {
      var p = state.pinned[l.id];
      h += '<div class="sayline ' + (p ? 'pinned' : '') + '" id="line-' + l.id + '"><div class="txt">«' + l.text + '»</div>';
      if (p) {
        h += '<div class="pinned-note"><svg class="pin-ico" viewBox="0 0 24 24" fill="none" stroke="#E0A93B" stroke-width="2"><path d="M12 17v5M9 3h6l-1 6 3 3v2H7v-2l3-3z"/></svg><span>' + CASE.links[l.id].note + '</span></div>';
      } else if (CASE.links[l.id]) {
        h += '<div class="actions"><button class="flagbtn" data-flag="' + l.id + '">الجملة دي فيها كذب</button></div>';
      }
      h += '</div>';
    });
    $('#say-body').innerHTML = h;
    go('sc-say');
  }

  function pickEvidence(statementId) {
    var h = '<div class="picker-head">اختار الورقة اللي بتكذّب الجملة</div><div class="picker-list">';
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
      state.notes = Math.min(state.notesMax, state.notes + 1);
      save();
      if (window.Android && Android.vibrate) Android.vibrate(18);
      toast('ربط صح. الورقة بتكذّب الجملة.' + (state.notes > before ? ' +ملاحظة في الدفتر' : ''));
      markPinned(sid);
      updateHints();
    } else {
      if (line) {
        line.classList.add('lie');
        setTimeout(function () { line.classList.remove('lie'); }, 700);
      }
      toast('الورقة دي مش بتثبت إن الجملة كذب. بص على الملف تاني.');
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
      $('#say-chip').textContent = ar(cnt) + ' مربوطة';
    }
    if (el.scrollIntoView) el.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  }

  /* ---------- hints ---------- */
  function openHints() {
    if (state.notes <= 0) { toast('خلصت ملاحظاتك. اربط خيوط صح والدفتر هيزيد.'); return; }
    var next = CASE.hints[state.hintsUsed.length];
    if (!next) { toast('مفيش ملاحظات تانية في الدفتر. كل حاجة قدامك في الملف.'); return; }
    state.notes--; state.hintsUsed.push(next.q); save(); updateHints();
    var h = '<div class="picker-head">ملاحظة ' + ar(state.hintsUsed.length) + ' من ' + ar(CASE.hints.length) + '</div><div class="picker-list">' +
      '<div class="paper"><div class="paper-head">' + next.q + '</div><p class="body">' + next.a + '</p></div>' +
      '<div class="small" style="text-align:center">فاضل في الدفتر: ' + ar(state.notes) + '</div></div>';
    $('#picker-inner').innerHTML = h;
    numFix($('#picker-inner'));
    $('#picker').classList.add('show');
  }
  function updateHints() {
    var el = $('#hub-hints');
    if (el) el.textContent = 'دفتر المحقق · ' + ar(state.notes);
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
        '</div><div><div class="sus-name">' + s.name + '</div><div class="sus-role">' + ar(s.age) + ' سنة — ' + s.role + '</div></div></button>';
    });
    $('#acc-body').innerHTML = h;
    $$('[data-acc-sus]').forEach(function (b) {
      b.addEventListener('click', function () { acc.suspect = b.dataset.accSus; renderAccStep2(); });
    });
  }
  function renderAccStep2() {
    $('#acc-chip').textContent = 'الخطوة ٢ من ٢';
    var s = CASE.suspects.filter(function (x) { return x.id === acc.suspect; })[0];
    var h = '<div class="paper"><div class="paper-head">المتهم: ' + s.name + '</div><p class="body">وإيه الورقة اللي بتثبت إنه هو؟ اختار ورقة واحدة.</p></div>';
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
      '<div class="paper"><div class="paper-head">المتهم: ' + s.name + '</div><p class="body">الورقة: ' + e.title + '</p></div>' +
      '<button class="btn primary wide" id="acc-go" style="margin-top:6px">أكّد الاتهام</button>' +
      '<button class="btn ghost wide" id="acc-cancel" style="margin-top:9px">رجوع</button></div>';
    $('#picker-inner').innerHTML = h;
    $('#picker').classList.add('show');
    $('#acc-cancel').addEventListener('click', closePicker);
    $('#acc-go').addEventListener('click', function () { closePicker(); doAccuse(); });
  }

  function doAccuse() {
    state.tries++;
    var evObj = CASE.evidence.filter(function (x) { return x.id === acc.ev; })[0];
    var right = (acc.suspect === CASE.solution.culprit) && (acc.ev === CASE.solution.proof || (evObj && evObj.decisive));
    var first = right && !state.solved;
    if (right) state.solved = true;
    save();
    if (first && hooks.solved) hooks.solved(CASE);
    showVerdict(right);
  }

  function showVerdict(right) {
    var sol = CASE.solution;
    var culpritName = CASE.suspects.filter(function (x) { return x.id === sol.culprit; })[0].name;
    var h = '<div class="verdict-head"><div class="vmark ' + (right ? 'ok' : 'no') + '">' + (right ? '✓' : '✕') + '</div>' +
      '<h2 class="vhead">' + (right ? 'الملف اتقفل' : 'اتهام في غير محله') + '</h2>' +
      '<div class="vsub">' + (right
        ? 'المحكمة قبلت الدليل. اللي عملها هو ' + culpritName + '.'
        : (CASE.wrong[acc.suspect] || 'الاتهام ده مش هيمشي قدام المحكمة.')) + '</div></div>';
    h += '<div class="scroll" style="padding:0 16px 26px">';
    if (right) h += '<div class="paper stamp-paper"><div class="stamp-img big"></div><div class="paper-head">' + fileCode() + '</div><p class="body">' + CASE.story.closing + '</p></div>';
    h += '<h2 class="sec">الحل الكامل — خطوة بخطوة</h2>';
    sol.steps.forEach(function (t, i) {
      h += '<div class="step"><div class="step-n">' + ar(i + 1) + '</div><div class="step-b">' + t + '</div></div>';
    });
    h += '<h2 class="sec">ليه مش هما</h2>';
    sol.whyNot.forEach(function (w) {
      h += '<div class="card"><div class="card-title sm">' + w.who + '</div><div class="card-meta body-dim">' + w.text + '</div></div>';
    });
    h += '<h2 class="sec">الخلاصة</h2><p class="body">' + sol.closing + '</p>';
    h += '<div style="display:flex;flex-direction:column;gap:10px;margin-top:18px">';
    if (!right) h += '<button class="btn ghost wide" id="v-retry">أرجع أحاول تاني</button>';
    if (right) h += '<button class="btn primary wide" id="v-next">' + (hooks.nextLabel ? hooks.nextLabel() : 'رجوع لرف الملفات') + '</button>';
    h += '<button class="btn ghost wide" id="v-hub">رجوع للملف</button></div></div>';
    $('#verdict-body').innerHTML = h;
    $('#sc-verdict').querySelectorAll('.scroll')[0].scrollTop = 0;
    go('sc-verdict');
    var r = $('#v-retry');
    if (r) r.addEventListener('click', function () { startAccuse(); });
    $('#v-hub').addEventListener('click', function () { renderHub(state.tab || 'ev'); go('sc-hub'); });
    var nx = $('#v-next');
    if (nx) nx.addEventListener('click', function () { if (hooks.next) hooks.next(CASE); });
  }

  /* ---------- open / close ---------- */
  function open(caseObj, slot, h) {
    CASE = caseObj;
    hooks = h || {};
    state = slot || fresh();
    if (!state.notesMax) state.notesMax = CASE.notesMax || 6;
    renderBrief();
    go('sc-brief');
    stack = ['sc-shelf', 'sc-brief'];
  }
  function wire() {
    $('#brief-open').addEventListener('click', function () { renderHub(state.tab || 'ev'); go('sc-hub'); });
    $('#hub-hints').addEventListener('click', openHints);
    $('#item-back').addEventListener('click', back);
    $('#say-back').addEventListener('click', back);
    $('#acc-back').addEventListener('click', back);
    $('#brief-back').addEventListener('click', function () { if (hooks.shelf) hooks.shelf(); });
    $('#picker').addEventListener('click', function (ev) { if (ev.target === $('#picker')) closePicker(); });

    document.addEventListener('click', function (ev) {
      var t = ev.target.closest ? ev.target.closest('[data-ev],[data-say],[data-flag],[data-jump],[data-tab]') : null;
      if (!t) return;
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
    document.addEventListener('click', function (ev) {
      var t = ev.target;
      var card = t.closest ? t.closest('.strip-card') : null;
      if (card && window.DocFill) {
        var ck = card.getAttribute('data-doc');
        var sz = DocFill.size(ck);
        var fit = Math.min(1, (window.innerWidth - 28) / sz.w);
        $('#dm-body').innerHTML = '<div class="dm-card" style="width:' + sz.w + 'px;height:' + sz.h +
          'px;--fit:' + fit.toFixed(3) + '">' +
          DocFill.render(ck, CASE, CASE) + '</div>';
        $('#docmodal').classList.remove('hidden');
        $('#docmodal').classList.remove('zoom1');
        return;
      }
      if (t.id === 'dm-close') { $('#docmodal').classList.add('hidden'); }
      if (t.id === 'dm-zoom') { $('#docmodal').classList.toggle('zoom1'); }
      if (t.id === 'docmodal') { t.classList.add('hidden'); }
    });
  }
  return {
    open: open, wire: wire, numFix: numFix, ar: ar, back: back,
    currentScreen: function () { var s = $('.screen.show'); return s ? s.id : null; },
    closePicker: closePicker
  };
})();
