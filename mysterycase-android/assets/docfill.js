/* ملف القضية — تعبئة الأوراق الرسمية ببيانات القضية (v2) */
window.DocFill = (function () {
  'use strict';
  var W = 720, H = 960;

  /* بيانات رأس الورقة الموحّدة لكل الأوراق */
  var CASE_YEAR = '٢٠٢٦';
  var CASE_DATE = '٢٠٢٦/١١/٢٢';
  var CASE_DATE_DMY = '٢٢/١١/٢٠٢٦';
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
    head = head || [];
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
      { x: 506, y: 256, w: 52, h: 20, t: ar(46 + CASE.num), s: 11, bg: 1, bgc: '#f6f5ef' },
      { x: 438, y: 256, w: 35, h: 20, t: CASE_YEAR, s: 11, bg: 1, bgc: '#f6f5ef' },
      { x: 374, y: 288, w: 130, h: 20, t: 'النيابة العامة', s: 11, bg: 1 },
      { x: 283, y: 320, w: 194, h: 20, t: d.name, s: 11, bg: 1 },
      { x: 158, y: 320, w: 57, h: 20, t: d.age, s: 11, bg: 1 },
      { x: 90, y: 320, w: 30, h: 20, t: d.name ? (d.female ? 'أنثى' : 'ذكر') : '', s: 11, bg: 1 },
      { x: 281, y: 365, w: 231, h: 20, t: placeLine, s: 11, bg: 1 },
      { x: 92, y: 365, w: 85, h: 20, t: repTime, s: 11, bg: 1 },
      { x: 56, y: 792, w: 99, h: 21, t: CASE_DATE, s: 10, bg: 1, bgc: '#f6f5ef' },
      { x: 355, y: 792, w: 116, h: 21, t: 'د. أشرف كمال الدين محمود سيد أحمد', s: 9, bg: 1, bgc: '#f6f5ef' },
      { x: 86, y: 256, w: 90, h: 20, t: CASE_DATE, s: 11, bg: 1, bgc: '#f6f5ef' }
    ];
    var blocks = [];
    SECTIONS.forEach(function (s, i) {
      var t = pick(s.words, i === 4 ? fact(CASE, ['سبب الوفاة']) : (i === 2 ? fact(CASE, ['وقت الوفاة']) : ''));
      t = strip(t).replace(/^(وقت الوفاة التقديري|الوقت التقديري للوفاة|وقت الوفاة|زمن الوفاة)\s*[:：]\s*/, '');
      if (!t) t = i === 2 ? 'من ١٢:٠٠ إلى ١:٣٠ ص — بناءً على درجة حرارة الجسم والتيبس العضلي' : (i === 4 ? 'إصابة رضية بالرأس — والسبب المحتمل مشاجرة' : '');
      blocks.push({ x0: 98, x1: 621, lines: s.lines, pitch: s.pitch || 23, t: clip(t, s.max || 170), s: s.s || 11 });
    });
    return { fields: fields, blocks: blocks };
  }

  /* ================= ٢) تقرير معاينة مسرح الجريمة ================= */
  function sceneReport(CASE) {
    var place = fact(CASE, ['المكان']);
    var rep = evByTag(CASE, /تقرير المعاينة|معاينة/);
    var paras = ((rep && rep.body) || []).map(strip);
    var desc = paras.join(' ');
    var parts = String(place || '').split('،').map(function (x) { return x.trim(); }).filter(Boolean);
    var placeLine = parts.join('، ');
    var tm = (fact(CASE, ['وقت البلاغ', 'البلاغ']).match(/[٠-٩0-9]{1,2}:[٠-٩0-9]{2}/) || [''])[0];
    var sc = (CASE.evidence || []).filter(function (e) { return e.photo && e.photo.spots; })[0];
    var spots = (sc && sc.photo.spots) || [];
    var how = ['تصوير فوتوغرافي ورفع بمسحوق البصمات', 'رفع بالملقط في كيس بلاستيك مُرقّم', 'تصوير مقرّب ورفع بمسحة قطنية'];
    var fields = [
      { x: 84, y: 230, w: 36, h: 20, t: tm, s: 10.5, bg: 1 },
      { x: 196, y: 230, w: 110, h: 20, t: CASE_DATE, s: 10.5, bg: 1 },
      { x: 538, y: 230, w: 44, h: 20, t: ar(46 + CASE.num), s: 10.5, bg: 1 },
      { x: 456, y: 230, w: 40, h: 20, t: '٢٠٢٦', s: 10.5, bg: 1 },
      { x: 430, y: 260, w: 128, h: 20, t: 'النيابة العامة', s: 10.5, bg: 1 },
      { x: 84, y: 292, w: 466, h: 22, t: placeLine, s: 10, bg: 1 },
      { x: 430, y: 361, w: 83, h: 20, t: 'النقيب أحمد سليم', s: 8.5, bg: 1 },
      { x: 119, y: 361, w: 66, h: 20, t: 'نقيب', s: 9.5, bg: 1 },
      { x: 84, y: 390, w: 508, h: 20, t: 'أمين شرطة محمود صابر، وأمين شرطة رضا فتحي', s: 9.5, bg: 1 },
      { x: 135, y: 434, w: 384, h: 20, t: 'قتل عمد', s: 10.5, bg: 1 }
    ];
    spots.slice(0, 3).forEach(function (sp, i) {
      var yy = 736 + i * 28.5;
      fields.push({ x: 623, y: yy, w: 32, h: 20, t: ar(i + 1), s: 10, bg: 1 });
      fields.push({ x: 420, y: yy, w: 199, h: 20, t: sp.label + ' — ' + clip(sp.note, 16), s: 8.5, bg: 1 });
      fields.push({ x: 243, y: yy, w: 173, h: 20, t: 'مسرح الجريمة، ' + clip(parts[parts.length - 1] || '', 18), s: 8.5, bg: 1 });
      fields.push({ x: 64, y: yy, w: 175, h: 20, t: how[i % 3], s: 8.5, bg: 1 });
    });
    var blocks = [
      { x0: 72, x1: 648, lines: [518, 546, 572, 598, 624, 650], pitch: 26.4, t: clip(desc, 470), s: 12 }
    ];
    return { fields: fields, blocks: blocks };
  }

  var CALL_COLS = [
    { x: 632, w: 26 }, { x: 554, w: 78 }, { x: 484, w: 70 }, { x: 403, w: 81 },
    { x: 333, w: 70 }, { x: 267, w: 66 }, { x: 148, w: 119 }, { x: 61, w: 87 }
  ];
  function calls(CASE) {
    var ev = evByTag(CASE, /مكالمات/);
    var p = paper(CASE) || {};
    var phone = '٠١٠' + ar(String(20000000 + ((CASE.num * 4177) % 79999999)).slice(0, 8));
    var PC = '#f7f6f0';
    var TC = '#f7f6f1';
    var fields = [
      { x: 320, y: 218, w: 70, h: 20, t: ar(1000 + CASE.num * 13), s: 10, bg: 1, bgc: PC },
      { x: 197, y: 218, w: 81, h: 20, t: CASE_YEAR, s: 10, bg: 1, bgc: PC },
      { x: 229, y: 246, w: 127, h: 20, t: phone, s: 10, bg: 1, bgc: PC },
      { x: 529, y: 296, w: 47, h: 20, t: ar(46 + CASE.num), s: 10, bg: 1, bgc: PC },
      { x: 448, y: 296, w: 35, h: 20, t: CASE_YEAR, s: 9.5, bg: 1, bgc: PC },
      { x: 72, y: 296, w: 184, h: 20, t: 'النيابة العامة', s: 10, bg: 1, bgc: PC },
      { x: 291, y: 330, w: 230, h: 20, t: p.name || '', s: 9.5, bg: 1, bgc: PC },
      { x: 72, y: 330, w: 118, h: 20, t: p.nid || '', s: 9.5, bg: 1, bgc: PC },
      { x: 493, y: 359, w: 100, h: 19, t: '٢٠٢٦/١١/٢١', s: 10, bg: 1, bgc: PC },
      { x: 340, y: 359, w: 99, h: 19, t: '٢٠٢٦/١١/٢٢', s: 10, bg: 1, bgc: PC }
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
      (ev.table.rows || []).forEach(function (r, ri) {
        if (ri >= 12) return;
        var y = 442 + ri * 25;
        var typeTxt = map[3] >= 0 ? String(r[map[3]] || '') : '';
        var cid = ar(4120 + ((CASE.num * 37 + ri * 13) % 880)) + '-' + ar(1000 + ((CASE.num * 91 + ri * 417) % 8999));
        var durTxt = map[4] >= 0 ? String(r[map[4]] || '') : '';
        var note = /بدون|لم يرد|مغلق/.test(typeTxt + ' ' + durTxt) ? 'لم يرد'
          : (/واردة/.test(typeTxt) ? 'تم الرد' : (ri % 2 ? 'متابعة' : 'تم التأكيد'));
        map.forEach(function (srcIdx, k) {
          if (srcIdx < 0) return;
          var col = CALL_COLS[colTarget[k]];
          if (!col) return;
          cells.push({ x: col.x, y: y, w: col.w - 4, h: 22, t: clip(r[srcIdx], 12), s: 8.5, bg: 1, bgc: TC });
        });
        if (map[0] < 0) {
          var dcol = CALL_COLS[1];
          cells.push({ x: dcol.x, y: y, w: dcol.w - 4, h: 22, t: CASE_DATE_DMY, s: 8.5, bg: 1, bgc: TC });
        }
        cells.push({ x: CALL_COLS[6].x, y: y, w: CALL_COLS[6].w - 4, h: 22, t: cid, s: 8.5, bg: 1, bgc: TC });
        cells.push({ x: CALL_COLS[7].x, y: y, w: CALL_COLS[7].w - 4, h: 22, t: note, s: 8.5, bg: 1, bgc: TC });
        cells.push({ x: CALL_COLS[0].x, y: y, w: CALL_COLS[0].w - 4, h: 22, t: ar(ri + 1), s: 8.5, bg: 1, bgc: TC });
      });
    }
    var blocks = [{ x0: 78, x1: 512, lines: [792, 817], t: 'تم تفريغ المكالمات من شريحة الخط المضبوط، ومطابقة أرقام الطرف الآخر ببيانات المشتركين، ولا توجد مكالمات محذوفة.', s: 10.5 }];
    return { fields: fields.concat(cells), blocks: blocks };
  }

  /* ================= ٤) سجل الإنذار ================= */
  var ALARM_COLS = [
    { x: 656, w: 27 }, { x: 590, w: 66 }, { x: 513, w: 77 }, { x: 426, w: 87 },
    { x: 333, w: 93 }, { x: 230, w: 103 }, { x: 143, w: 87 }, { x: 35, w: 108 }
  ];
  function alarm(CASE) {
    var ev = evByTag(CASE, /إنذار|انذار|ألارم|الارم|قفل|باب/);
    var place = fact(CASE, ['المكان']);
    var fields = [
      { x: 36, y: 231, w: 547, h: 21, t: place ? clip(place, 46) : '', s: 10.5, bg: 1, bgc: '#ffffff' },
      { x: 36, y: 265, w: 547, h: 21, t: 'شرق القاهرة — قسم شرطة مصر الجديدة', s: 10.5, bg: 1, bgc: '#ffffff' },
      { x: 36, y: 296, w: 104, h: 20, t: 'كود ٤٧', s: 9, bg: 1, bgc: '#ffffff' },
      { x: 62, y: 102, w: 58, h: 20, t: '٤٧', s: 9.5, bg: 1, bgc: '#ffffff' },
      { x: 36, y: 777, w: 470, h: 21, t: 'م. أشرف نبيل — مسؤول التشغيل', s: 10, bg: 1, bgc: '#ffffff' },
      { x: 36, y: 804, w: 470, h: 21, t: 'أمين شرطة محمود صابر — مشرف الطوارئ', s: 10, bg: 1, bgc: '#ffffff' }
    ];
    var cells = [];
    if (ev && ev.table && ev.table.rows) {
      var head = ev.table.head || [];
      var map = tableMap(head, [
        { words: ['الوقت', 'وقت', 'الساعة'] }, { words: ['الحركة', 'الإشارة', 'اشارة'] }, { words: ['الكود', 'ملاحظة'] }
      ]);
      var zones = ['باب الموظفين', 'قاعة العرض', 'باب الخدمة', 'الخزانة الرئيسية', 'البهو'];
      ev.table.rows.forEach(function (r, ri) {
        if (ri >= 5) return;
        var y = 370 + ri * 28.2;
        var tm = map[0] >= 0 ? r[map[0]] : '';
        var mv = map[1] >= 0 ? r[map[1]] : '';
        var cd = map[2] >= 0 ? r[map[2]] : '';
        var zone = (mv.split('—')[1] || '').trim() || zones[ri % zones.length];
        var kind = /صيانة/.test(mv) ? 'عطل' : 'إنذار';
        var who = ['محمود صابر', 'رجب عبد الحميد', 'أشرف نبيل'][ri % 3];
        if (!cd) cd = ['سليم', 'لا تلفيات', 'تم الرد', 'تم التأكد من الباب', 'إبلاغ المشرف'][ri % 5];
        var row = [ar(ri + 1), CASE_DATE_DMY, tm, clip(zone, 12), kind, clip(mv, 17), who, clip(cd, 15)];
        row.forEach(function (t, ci) {
          var col = ALARM_COLS[ci];
          cells.push({ x: col.x + 2, y: y, w: col.w - 6, h: 25, t: t, s: 8.2, bg: 1, bgc: '#ffffff' });
        });
      });
    }
    var blocks = [{ x0: 45, x1: 510, lines: [745, 770], bg: 1, bgc: '#ffffff', t: 'الإنذار اشتغل بسبب فتح الباب الرئيسي من غير كود، والكاميرا سجلت شخص واحد داخل، ويوصى بمراجعة حساس الباب وتغيير الكود.', s: 10.5 }];
    return { fields: fields.concat(cells), blocks: blocks };
  }

  /* ================= ٥) بيانات الموكل ================= */
  function client(CASE) {
    var c = CASE.client || {};
    var p = paper(CASE) || {};
    var fields = [
      { x: 114, y: 356, w: 426, h: 22, t: c.name || '', s: 13, bg: 1, bgc: '#f5f5f2' },
      { x: 114, y: 411, w: 296, h: 22, t: p.nid || '', s: 12, bg: 1, bgc: '#f5f5f2' },
      { x: 337, y: 468, w: 151, h: 22, t: p.birth || '', s: 12, bg: 1, bgc: '#f5f5f2' },
      { x: 114, y: 525, w: 406, h: 22, t: clip(p.job || c.role || '', 26), s: 11, bg: 1, bgc: '#f5f5f2' },
      { x: 114, y: 580, w: 411, h: 22, t: p.addr || '', s: 11, bg: 1, bgc: '#f5f5f2' }
    ];
    var images = [];
    if (c.photo) images.push({ src: c.photo, x: 468, y: 118, w: 128, h: 178 });
    return { fields: fields, blocks: [], images: images };
  }

  /* ================= ٦) محضر سماع أقوال شاهد ================= */
  function stmtTime(CASE) {
    var t = (fact(CASE, ['وقت البلاغ', 'البلاغ']).match(/[٠-٩0-9]{1,2}:[٠-٩0-9]{2}/) || [''])[0];
    return t || '١٠:٣٠ م';
  }
  function statement(CASE, person) {
    person = person || {};
    var name = person.name || '', role = person.role || '';
    var pc = (window.Papers && Papers.personCard) ? Papers.personCard(CASE, name) : { nid: '', birth: '' };
    var fields = [
      { x: 104, y: 84, w: 50, h: 20, t: ar(46 + CASE.num), s: 10.5 },
      { x: 47, y: 84, w: 40, h: 20, t: CASE_YEAR, s: 10.5 },
      { x: 81, y: 106, w: 86, h: 20, t: CASE_DATE_DMY, s: 10.5 },
      { x: 104, y: 129, w: 56, h: 20, t: stmtTime(CASE), s: 10.5 },
      { x: 205, y: 216, w: 310, h: 22, t: name, s: 12 },
      { x: 205, y: 241, w: 310, h: 22, t: person.nid || pc.nid, s: 12 },
      { x: 200, y: 268, w: 110, h: 22, t: clip(role, 18), s: 9.5 },
      { x: 548, y: 268, w: 58, h: 22, t: pc.age || '', s: 10 },
      { x: 412, y: 268, w: 92, h: 22, t: 'مصري', s: 9.5 },
      { x: 198, y: 299, w: 185, h: 22, t: clip((paper(CASE) || {}).addr || '', 26), s: 9 },
      { x: 198, y: 320, w: 185, h: 22, t: clip(person.relation || '', 24), s: 9 }
    ];
    var lines = [];
    for (var i = 0; i < 13; i++) lines.push(447 + i * 27);
    var blocks = [{ x0: 65, x1: 655, lines: lines, t: clip(person.text, 900), s: 11.5 }];
    var images = [];
    if (person.photo) images.push({ src: person.photo, x: 72, y: 212, w: 118, h: 126 });
    return { fields: fields, blocks: blocks, images: images };
  }


  /* ================= ٧) الأربع ورقات الصغيرة ================= */
  function fitSize(t, base, w) {
    var len = String(t || '').length;
    if (!len) return base;
    var est = len * base * 0.62;
    var lim = w * 0.94;
    return est > lim ? Math.max(8, Math.floor(base * lim / est * 10) / 10) : base;
  }
  function who(CASE) {
    var c = CASE.client || {};
    var d = dead(CASE);
    return { client: c.name || '', role: c.role || '', dead: d.name || '' };
  }
  function paper(CASE) { return window.Papers ? Papers.of(CASE) : null; }
  function clientPhoto(CASE) {
    var c = (CASE && CASE.client) || {};
    var m = window.PORTRAITS || {};
    if (c.id && m['c' + CASE.num + '_' + c.id]) return m['c' + CASE.num + '_' + c.id];
    var b = window.PORTRAIT_BY_NAME || {};
    var nm = String(c.name || '').trim();
    var sh = nm.split(/\s+/).slice(0, 2).join(' ');
    return b[nm] || b[sh] || null;
  }

  function idCard(CASE) {
    var p = paper(CASE); if (!p) return { fields: [], blocks: [] };
    return {
      fields: [
        { x: 32, y: 126, w: 168, h: 44, t: p.name, s: 15, fw: 900, wrap: 1 },
        { x: 32, y: 176, w: 168, h: 24, t: p.nid, s: 13, fw: 900 },
        { x: 32, y: 208, w: 168, h: 40, t: p.addr, s: 11, fw: 900, wrap: 1 },
        { x: 32, y: 252, w: 168, h: 30, t: p.job, s: 12, fw: 900, wrap: 1 }
      ],
      images: (function () {
        var ph = clientPhoto(CASE);
        return ph ? [{ src: ph, x: 350, y: 62, w: 108, h: 200 }] : [];
      })(),
      blocks: []
    };
  }
  function licence(CASE) {
    var p = paper(CASE); if (!p) return { fields: [], blocks: [] };
    return {
      fields: [
        { x: 168, y: 136, w: 232, h: 48, t: p.name, s: 13, fw: 900, wrap: 1, fixed: 1 },
        { x: 162, y: 174, w: 174, h: 24, t: p.lic.no, s: 13.5, fw: 900 },
        { x: 174, y: 206, w: 162, h: 24, t: p.lic.exp, s: 12, fw: 900 }
      ],
      images: (function () { var ph = clientPhoto(CASE); return ph ? [{ src: ph, x: 37, y: 118, w: 133, h: 152 }] : []; })(),
      blocks: []
    };
  }
  function contract(CASE) {
    var p = paper(CASE); if (!p) return { fields: [], blocks: [] };
    return {
      fields: [
        { x: 50, y: 201, w: 230, h: 24, t: p.name, s: fitSize(p.name, 14, 226), fw: 900 },
        { x: 50, y: 242, w: 230, h: 24, t: p.party2, s: fitSize(p.party2, 14, 226), fw: 900 },
        { x: 50, y: 562, w: 160, h: 24, t: p.name, s: fitSize(p.name, 13, 156), fw: 900 },
        { x: 50, y: 604, w: 160, h: 24, t: p.party2, s: fitSize(p.party2, 13, 156), fw: 900 }
      ],
      blocks: [
        { x0: 50, x1: 448, lines: [346, 378], pitch: 32, lift: 0.5, t: p.clause1, s: 11.5 },
        { x0: 50, x1: 448, lines: [458, 490], pitch: 32, lift: 0.5, t: p.clause2, s: 11.5 }
      ]
    };
  }
  function receipt(CASE) {
    var p = paper(CASE); if (!p) return { fields: [], blocks: [] };
    return {
      fields: [
        { x: 74, y: 197, w: 150, h: 24, t: p.rec.no, s: 13, fw: 900 },
        { x: 74, y: 252, w: 196, h: 24, t: p.rec.from, s: fitSize(p.rec.from, 14, 192), fw: 900 },
        { x: 74, y: 306, w: 254, h: 24, t: p.rec.amount, s: 14, fw: 900 },
        { x: 264, y: 530, w: 160, h: 24, t: p.rec.receiver, s: fitSize(p.rec.receiver, 14, 156), fw: 900 }
      ],
      blocks: [
        { x0: 74, x1: 424, lines: [370, 423], pitch: 53, lift: 0.5, t: p.rec.why, s: 12 }
      ]
    };
  }

  var TEMPLATES = {
    forensic: { src: 'u_doc_forensic.png', build: forensic },
    scene: { src: 'u_doc_forensic_alt.png', build: sceneReport },
    calls: { src: 'u_doc_calls.png', build: calls },
    alarm: { src: 'u_doc_alarm.png', build: alarm },
    client: { src: 'u_doc_client.png', build: client },
    stmt: { src: 'u_doc_scene_clean3.png', build: statement },
    id: { src: 'u_id_doc1_clean.png', w: 502, h: 332, build: idCard },
    licence: { src: 'u_id_doc2_clean.png', w: 500, h: 330, build: licence },
    contract: { src: 'u_id_doc3_clean.png', w: 500, h: 704, build: contract },
    receipt: { src: 'u_id_doc4_clean.png', w: 498, h: 668, build: receipt }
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

  function fsize(f) {
    var fs = (f.s || 11) * 1.1;
    if (f.fixed) return fs.toFixed(1);
    var len = String(f.t || '').length;
    if (!len || !f.w) return fs.toFixed(1);
    var lines = f.wrap ? Math.max(1, Math.min(2, Math.ceil(len / Math.max(8, Math.floor(f.w / (fs * 0.55)))))) : 1;
    var est = len * fs * 0.60 / lines;
    var lim = f.w * 0.96;
    if (est > lim) fs = Math.max(6.5, fs * lim / est);
    return fs.toFixed(1);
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
      if (f.wrap) box += 'white-space:normal;line-height:1.12;align-items:center;text-align:right;';
      var inner = f.bg ? '<span class="ink">' + f.t + '</span>' : f.t;
      if (f.bg) h += '<div class="dmask" style="right:' + (TW - f.x - f.w) + 'px;top:' + f.y + 'px;width:' + f.w + 'px;height:' + (f.h || 20) + 'px;background:' + (f.bgc || '#fafaf6') + '"></div>';
      h += '<div class="dfield" style="right:' + (TW - f.x - f.w) + 'px;top:' + f.y + 'px;width:' + f.w +
        'px;height:' + (f.h || 20) + 'px;font-size:' + fsize(f) + 'px;font-weight:' + (f.fw || 700) + ';' + box + '">' + inner + '</div>';
    });
    (data.blocks || []).forEach(function (b) {
      if (!b.t) return;
      var pitch = b.pitch || 27, n = b.lines.length, top = b.lines[0] - pitch * (b.lift === undefined ? 0.74 : b.lift);
      var box = debug ? 'outline:1px solid rgba(0,80,200,.45);' : '';
      if (b.bg) h += '<div class="dmask" style="right:' + (TW - b.x1) + 'px;top:' + top + 'px;width:' + (b.x1 - b.x0) + 'px;height:' + (n * pitch) + 'px;background:' + (b.bgc || '#fafaf6') + '"></div>';
      h += '<div class="dblock" style="right:' + (TW - b.x1) + 'px;width:' + (b.x1 - b.x0) + 'px;top:' + top +
        'px;height:' + (n * pitch) + 'px;font-size:' + ((b.s || 11.5) * 1.06).toFixed(1) + 'px;font-weight:600;line-height:' + pitch + 'px;' + box + '">' + b.t + '</div>';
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
