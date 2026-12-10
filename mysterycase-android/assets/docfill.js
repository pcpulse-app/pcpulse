/* ملف القضية — تعبئة الأوراق الرسمية ببيانات القضية (v2) */
window.DocFill = (function () {
  'use strict';
  var W = 720, H = 960;

  function ar(n) { return String(n).replace(/[0-9]/g, function (d) { return '٠١٢٣٤٥٦٧٨٩'[+d]; }); }
  function norm(s) { return String(s || '').replace(/\u0640/g, ''); }
  function strip(s) { return String(s || '').replace(/<[^>]+>/g, '').replace(/\s+/g, ' ').trim(); }

  function fact(CASE, keys) {
    var f = (CASE.brief && CASE.brief.facts) || [];
    var ks = [].concat(keys);
    for (var k = 0; k < ks.length; k++) {
      for (var i = 0; i < f.length; i++) {
        if (norm(f[i][0]).indexOf(ks[k]) >= 0) return f[i][1];
      }
    }
    return '';
  }
  function evByTag(CASE, re) {
    for (var i = 0; i < CASE.evidence.length; i++) {
      var e = CASE.evidence[i];
      if (re.test(norm(e.tag || '') + ' ' + norm(e.title || ''))) return e;
    }
    return null;
  }
  function dead(CASE) {
    var v = fact(CASE, ['القتيل', 'القتيلة', 'الضحية']);
    var parts = v.split('،');
    return {
      raw: v,
      name: (parts[0] || '').trim(),
      age: (parts[1] || '').replace(/[^٠-٩0-9]/g, ''),
      female: /القتيلة/.test(norm((CASE.brief.facts || []).map(function (f) { return f[0]; }).join('|')))
    };
  }
  function num(t) { return String(t || '').replace(/[0-9]/g, function (d) { return '٠١٢٣٤٥٦٧٨٩'[+d]; }); }
  function clip(s, max) {
    s = strip(s);
    if (s.length <= max) return s;
    var cut = s.slice(0, max);
    var sp = Math.max(cut.lastIndexOf(' '), cut.lastIndexOf('،'), cut.lastIndexOf('.'));
    return sp > max * 0.55 ? cut.slice(0, sp) : cut;
  }

  /* pick paragraphs for a section, each paragraph used once */
  function picker(paras) {
    var used = {};
    return function (words, fallback) {
      for (var i = 0; i < paras.length; i++) {
        if (used[i]) continue;
        var t = norm(paras[i]);
        for (var j = 0; j < words.length; j++) {
          if (t.indexOf(words[j]) >= 0) { used[i] = 1; return paras[i]; }
        }
      }
      return fallback || '';
    };
  }

  function tableMap(head, targets) {
    // targets: [{key, words:[...]}] -> returns array of column indexes aligned to targets
    var map = targets.map(function (t) {
      for (var i = 0; i < head.length; i++) {
        var h = norm(head[i]);
        for (var j = 0; j < t.words.length; j++) if (h.indexOf(t.words[j]) >= 0) return i;
      }
      return -1;
    });
    return map;
  }

  /* ================= ١) تقرير الطب الشرعي ================= */
  var SECTIONS = [
    { lines: [449, 473], words: ['موضع الجثمان', 'على وشه', 'واقف', 'الجثة كانت', 'وضع', 'جنب', 'أرض', 'السلم', 'الكرسي'] },
    { lines: [529, 553], words: ['إصاب', 'كدمة', 'مقاومة', 'جرح', 'دفاعية'] },
    { lines: [609, 633], words: ['وقت', 'الساعة', 'بين'] },
    { lines: [665, 689], words: ['أظافر', 'في الدم', 'عينة', 'مادة', 'نسبة', 'سائل', 'مخدر', 'كحول', 'ألياف', 'خيوط', 'زيت', 'حبر', 'جبس', 'معدة', 'رئته'] },
    { lines: [745, 769], words: ['الوفاة بسبب', 'نتيجة', 'سبب الوفاة', 'الوفاة من', 'الوفاة بين'] }
  ];

  function forensic(CASE) {
    var d = dead(CASE);
    var aut = evByTag(CASE, /الطب الشرعي|تشريح/);
    var paras = (aut && aut.body) || [];
    var pick = picker(paras);
    var place = fact(CASE, ['المكان']);
    var placeParts = String(place || '').split('،').map(function (x) { return x.trim(); }).filter(Boolean);
    var placeLine = placeParts.slice(0, 2).join(' ');
    var repTime = (fact(CASE, ['وقت البلاغ', 'البلاغ']).match(/[٠-٩0-9]{1,2}:[٠-٩0-9]{2}/) || [''])[0];
    var fields = [
      { x: 502, y: 256, w: 52, h: 20, t: ar(46 + CASE.num), s: 11, bg: 1 },
      { x: 434, y: 256, w: 38, h: 20, t: '٢٠٢٦', s: 11, bg: 1 },
      { x: 374, y: 288, w: 130, h: 20, t: 'النيابة العامة', s: 11, bg: 1 },
      { x: 283, y: 320, w: 194, h: 20, t: d.name, s: 11, bg: 1 },
      { x: 158, y: 320, w: 57, h: 20, t: d.age, s: 11, bg: 1 },
      { x: 90, y: 320, w: 30, h: 20, t: d.name ? (d.female ? 'أنثى' : 'ذكر') : '', s: 11, bg: 1 },
      { x: 281, y: 365, w: 231, h: 20, t: placeLine, s: 11, bg: 1 },
      { x: 92, y: 365, w: 85, h: 20, t: repTime, s: 11, bg: 1 }
    ];
    var blocks = [];
    SECTIONS.forEach(function (s, i) {
      var t = pick(s.words, i === 4 ? fact(CASE, ['سبب الوفاة']) : (i === 2 ? fact(CASE, ['وقت الوفاة']) : ''));
      t = strip(t).replace(/^(وقت الوفاة التقديري|الوقت التقديري للوفاة|وقت الوفاة|زمن الوفاة)\s*[:：]\s*/, '');
      blocks.push({ x0: 98, x1: 621, lines: s.lines, pitch: s.pitch || 23, t: clip(t, s.max || 170), s: s.s || 11 });
    });
    return { fields: fields, blocks: blocks };
  }

  /* ================= ٢) تقرير معاينة مسرح الجريمة ================= */
  function sceneReport(CASE) {
    var place = fact(CASE, ['المكان']);
    var hour = fact(CASE, ['وقت البلاغ', 'البلاغ']);
    var rep = evByTag(CASE, /تقرير المعاينة|معاينة/);
    var paras = (rep && rep.body) || [];
    var desc = paras.map(strip).join(' ');
    var fields = [
      { x: 382, y: 222, w: 70, h: 20, t: ar(CASE.num), s: 10 },
      { x: 478, y: 256, w: 64, h: 20, t: '', s: 9 },
      { x: 70, y: 280, w: 470, h: 20, t: place ? clip(place, 60) : '', s: 10 },
      { x: 138, y: 433, w: 365, h: 20, t: '', s: 10 }
    ];
    var blocks = [
      { x0: 65, x1: 655, lines: [520, 547, 574, 601, 628, 655], t: clip(desc, 430), s: 10.5 }
    ];
    return { fields: fields, blocks: blocks };
  }

  /* ================= ٣) سجل المكالمات ================= */
  var CALL_COLS = [
    { x: 628, w: 28 }, { x: 545, w: 55 }, { x: 470, w: 72 }, { x: 400, w: 66 },
    { x: 330, w: 66 }, { x: 250, w: 76 }, { x: 150, w: 96 }, { x: 65, w: 82 }
  ];
  function calls(CASE) {
    var ev = evByTag(CASE, /مكالمات/);
    var fields = [
      { x: 240, y: 237, w: 155, h: 20, t: '', s: 10 },
      { x: 430, y: 284, w: 140, h: 20, t: ar(CASE.num), s: 10.5 },
      { x: 150, y: 312, w: 280, h: 20, t: '', s: 10 }
    ];
    var cells = [];
    if (ev && ev.table) {
      var head = ev.table.head || [];
      var map = tableMap(head, [
        { words: ['تاريخ', 'التاريخ'] }, { words: ['الوقت', 'وقت', 'الساعة'] },
        { words: ['مع مين', 'الرقم', 'الاسم', 'الطرف'] }, { words: ['النوع', 'نوع'] },
        { words: ['المدة', 'مدة'] }
      ]);
      var colTarget = [1, 2, 3, 4, 5];
      ev.table.rows.forEach(function (r, ri) {
        if (ri >= 12) return;
        var y = 442 + ri * 25;
        map.forEach(function (srcIdx, k) {
          if (srcIdx < 0) return;
          var col = CALL_COLS[colTarget[k]];
          if (!col) return;
          cells.push({ x: col.x, y: y, w: col.w - 4, h: 22, t: clip(r[srcIdx], 12), s: 8.5 });
        });
      });
    }
    var blocks = [{ x0: 78, x1: 512, lines: [792, 817], t: '', s: 11 }];
    return { fields: fields.concat(cells), blocks: blocks };
  }

  /* ================= ٤) سجل الإنذار ================= */
  var ALARM_COLS = [
    { x: 655, w: 28 }, { x: 600, w: 55 }, { x: 540, w: 60 }, { x: 470, w: 70 },
    { x: 400, w: 70 }, { x: 340, w: 60 }, { x: 280, w: 60 }, { x: 185, w: 95 }, { x: 55, w: 130 }
  ];
  function alarm(CASE) {
    var ev = evByTag(CASE, /إنذار|انذار|ألارم|الارم|قفل|باب/);
    var place = fact(CASE, ['المكان']);
    var fields = [
      { x: 60, y: 233, w: 540, h: 20, t: place ? clip(place, 55) : '', s: 10.5 },
      { x: 60, y: 267, w: 540, h: 20, t: '', s: 10.5 }
    ];
    var cells = [];
    if (ev && ev.table) {
      var head = ev.table.head || [];
      var map = tableMap(head, [
        { words: ['تاريخ', 'التاريخ'] }, { words: ['الوقت', 'وقت', 'الساعة'] },
        { words: ['منطقة', 'المنطقة'] }, { words: ['نوع'] },
        { words: ['الحركة', 'الإشارة', 'اشارة'] }, { words: ['الطريقة', 'الإجراء', 'اجراء'] }
      ]);
      var colTarget = [1, 2, 3, 5, 6, 7];
      ev.table.rows.forEach(function (r, ri) {
        if (ri >= 11) return;
        var y = 364 + ri * 28;
        map.forEach(function (srcIdx, k) {
          if (srcIdx < 0) return;
          var col = ALARM_COLS[colTarget[k]];
          if (!col) return;
          cells.push({ x: col.x, y: y, w: col.w - 4, h: 24, t: clip(r[srcIdx], 14), s: 8.5 });
        });
      });
    }
    var blocks = [{ x0: 45, x1: 510, lines: [745, 770], t: '', s: 11 }];
    return { fields: fields.concat(cells), blocks: blocks };
  }

  /* ================= ٥) بيانات الموكل ================= */
  function client(CASE) {
    var c = CASE.client || {};
    var fields = [
      { x: 120, y: 356, w: 420, h: 22, t: c.name || '', s: 13 },
      { x: 120, y: 411, w: 290, h: 22, t: '', s: 13 },
      { x: 343, y: 468, w: 145, h: 22, t: '', s: 12 },
      { x: 120, y: 525, w: 400, h: 22, t: c.role ? clip(c.role, 26) : '', s: 11 },
      { x: 120, y: 580, w: 405, h: 22, t: '', s: 12 }
    ];
    var images = [];
    if (c.photo) images.push({ src: c.photo, x: 468, y: 118, w: 128, h: 178 });
    return { fields: fields, blocks: [], images: images };
  }

  /* ================= ٦) محضر سماع أقوال شاهد ================= */
  function statement(CASE, person) {
    person = person || {};
    var name = person.name || '', role = person.role || '';
    var fields = [
      { x: 430, y: 82, w: 90, h: 20, t: ar(46 + CASE.num), s: 9.5 },
      { x: 470, y: 108, w: 130, h: 20, t: 'النيابة العامة', s: 9.5 },
      { x: 205, y: 194, w: 310, h: 22, t: name, s: 12 },
      { x: 205, y: 232, w: 310, h: 22, t: person.nid || '', s: 12 },
      { x: 65, y: 259, w: 125, h: 20, t: clip(role, 20), s: 9.5 },
      { x: 205, y: 285, w: 310, h: 22, t: '', s: 11 },
      { x: 150, y: 311, w: 360, h: 22, t: clip(person.relation || '', 40), s: 10 }
    ];
    var lines = [];
    for (var i = 0; i < 13; i++) lines.push(447 + i * 27);
    var blocks = [{ x0: 65, x1: 655, lines: lines, t: clip(person.text, 900), s: 11.5 }];
    var images = [];
    if (person.photo) images.push({ src: person.photo, x: 72, y: 212, w: 118, h: 126 });
    return { fields: fields, blocks: blocks, images: images };
  }


  /* ================= ٧) الأربع ورقات الصغيرة ================= */
  function who(CASE) {
    var c = CASE.client || {};
    var d = dead(CASE);
    return { client: c.name || '', role: c.role || '', dead: d.name || '' };
  }
  function idCard(CASE) {
    var w = who(CASE);
    return {
      fields: [
        { x: 34, y: 134, w: 210, h: 22, t: w.client, s: 13 }
      ],
      blocks: []
    };
  }
  function licence(CASE) {
    var w = who(CASE);
    return {
      fields: [
        { x: 170, y: 136, w: 104, h: 22, t: w.client, s: 13 }
      ],
      blocks: []
    };
  }
  function contract(CASE) {
    var w = who(CASE);
    return {
      fields: [
        { x: 50, y: 201, w: 212, h: 22, t: w.client, s: 13 }
      ],
      blocks: []
    };
  }
  function receipt(CASE) {
    var w = who(CASE);
    return {
      fields: [
        { x: 74, y: 252, w: 176, h: 22, t: w.client, s: 13 }
      ],
      blocks: []
    };
  }

  var TEMPLATES = {
    forensic: { src: 'u_doc_forensic.png', build: forensic },
    scene: { src: 'u_doc_forensic_alt.png', build: sceneReport },
    calls: { src: 'u_doc_calls.png', build: calls },
    alarm: { src: 'u_doc_alarm.png', build: alarm },
    client: { src: 'u_doc_client.png', build: client },
    stmt: { src: 'u_doc_scene.png', build: statement },
    id: { src: 'u_id_doc1.png', w: 502, h: 332, build: idCard },
    licence: { src: 'u_id_doc2.png', w: 500, h: 330, build: licence },
    contract: { src: 'u_id_doc3.png', w: 500, h: 704, build: contract },
    receipt: { src: 'u_id_doc4.png', w: 498, h: 668, build: receipt }
  };

  function keyFor(e) {
    if (!e || e.photo || e.chat || e.phone) return null;
    var t = norm(e.tag || '') + ' ' + norm(e.title || '');
    if (/الطب الشرعي|تشريح/.test(t)) return 'forensic';
    if (/مكالمات/.test(t)) return 'calls';
    if (/بيانات|موكل|شخصية/.test(t)) return 'client';
    if (/إنذار|انذار|ألارم|الارم|قفل/.test(t)) return 'alarm';
    if (/معاينة|النيابة|محضر/.test(t)) return 'scene';
    return null;
  }

  function pageSize(key) {
    var T = TEMPLATES[key];
    return { w: T.w || W, h: T.h || H };
  }

  function paint(key, data, debug) {
    var T = TEMPLATES[key];
    var TW = T.w || W, TH = T.h || H;
    var h = '<div class="docpage" style="width:' + TW + 'px;height:' + TH + 'px;background-size:' + TW + 'px ' + TH + 'px;background-image:url(' + T.src + ')">';
    (data.images || []).forEach(function (im) {
      h += '<img class="dimage" src="' + im.src + '" style="left:' + im.x + 'px;top:' + im.y + 'px;width:' + im.w + 'px;height:' + im.h + 'px">';
    });
    (data.fields || []).forEach(function (f) {
      if (!f.t) return;
      var box = debug ? 'outline:1px solid rgba(200,0,0,.5);' : '';
      var inner = f.bg ? '<span class="ink">' + f.t + '</span>' : f.t;
      h += '<div class="dfield" style="right:' + (TW - f.x - f.w) + 'px;top:' + f.y + 'px;width:' + f.w +
        'px;height:' + (f.h || 20) + 'px;font-size:' + (f.s || 11) + 'px;' + box + '">' + inner + '</div>';
    });
    (data.blocks || []).forEach(function (b) {
      if (!b.t) return;
      var pitch = b.pitch || 27, n = b.lines.length, top = b.lines[0] - pitch * 0.74;
      var box = debug ? 'outline:1px solid rgba(0,80,200,.45);' : '';
      h += '<div class="dblock" style="right:' + (TW - b.x1) + 'px;width:' + (b.x1 - b.x0) + 'px;top:' + top +
        'px;height:' + (n * pitch) + 'px;font-size:' + (b.s || 11.5) + 'px;line-height:' + pitch + 'px;' + box + '">' + b.t + '</div>';
    });
    h += '</div>';
    return h;
  }

  function render(key, CASE, arg, debug) {
    if (!TEMPLATES[key]) return '';
    return paint(key, TEMPLATES[key].build(CASE, arg, debug), debug);
  }

  return {
    size: pageSize, render: render, keyFor: keyFor, templates: TEMPLATES };
})();
