/* ملف القضية — إطار القصة ورف الملفات */
(function () {
  'use strict';
  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var SAVE_KEY = 'mysterycase.v2';
  var VERSION = (window.Android && Android.version) ? Android.version() : '1.1.0';
  var store = { v: 2, started: false, solved: [], cases: {} };
  var ar = function (n) { return Engine.ar(n); };

  var INTRO = [
    'مكتب صغير في وسط البلد، الدور التاني، لسه ريحة الدهان فيه. لافتة نحاس على الباب: «محمد إبراهيم — محامي».',
    'أول أسبوع ما جاش حد. تاني أسبوع، ست واقفة على الباب بتقول إنها اتهمت في قضية قتل وهي بريئة.',
    'شغلك إنك تقرا الملف كويس: الأوراق، الأقوال، الصور، والأرقام. المحضر بيقول حاجة، والورق بيقول حاجة تانية.',
    'كل قضية بتوصل بموكل وبتتقفل بدليل. الملفات بتتراكم على الرف، واسمك بيتكبر معاها: متدرب، محامي، محامي أول، شريك.',
    'وفي كل ملف من الملفات دي، فيه سطر صغير بيتكرر: شهادة وفاة مصدّق عليها، وتوقيع واحد. أول ما تشوفه، اكتبه في الدفتر.'
  ];

  function saveStore() {
    try {
      var s = JSON.stringify(store);
      if (window.Android && Android.saveData) Android.saveData(s); else localStorage.setItem(SAVE_KEY, s);
    } catch (e) {}
  }
  function loadStore() {
    try {
      var raw = (window.Android && Android.loadData) ? Android.loadData() : localStorage.getItem(SAVE_KEY);
      if (!raw) return null;
      var o = JSON.parse(raw);
      if (!o || o.v !== 2) return null;
      if (!o.cases) o.cases = {};
      if (!o.solved) o.solved = [];
      return o;
    } catch (e) { return null; }
  }

  function byNum(n) { for (var i = 0; i < CASES.length; i++) { if (CASES[i].num === n) return CASES[i]; } return null; }
  function unlocked() {
    if (!store.solved.length) return 1;
    return Math.min(CASES.length, Math.max.apply(null, store.solved) + 1);
  }
  function rankName() {
    var n = store.solved.length;
    if (n >= 8) return 'شريك في المكتب';
    if (n >= 5) return 'محامي أول';
    if (n >= 2) return 'محامي';
    return 'متدرب في المكتب';
  }
  function fileCode(c) { return 'ملف ٢٠٢٦ · ' + ar(46 + c.num); }

  function go(id) {
    var cur = $('.screen.show');
    var next = $('#' + id);
    if (!next) return;
    if (cur && cur !== next) cur.classList.remove('show');
    next.classList.add('show');
    var sc = next.querySelector('.scroll');
    if (sc) sc.scrollTop = 0;
    Engine.numFix(next);
  }

  /* ---------- رف الملفات ---------- */
  function renderShelf() {
    var u = unlocked();
    $('#shelf-rank').textContent = rankName().replace(' في المكتب', '');
    var h = '<div class="rankbar">' +
      '<div class="rank-left"><div class="rank-name">' + rankName() + '</div>' +
      '<div class="rank-meta">محمد إبراهيم · ' + ar(store.solved.length) + ' من ' + ar(CASES.length) + ' ملفات مقفولة</div></div>' +
      '<div class="rank-badge">' + ar(store.solved.length) + ' من ' + ar(CASES.length) + '</div></div>';
    h += '<p class="small shelf-hint">دوس على أي ملف مفتوح تقرا أوراقه. الملفات اللي بعدها بتتفتح لما تقفل اللي قبلها.</p>';
    CASES.forEach(function (c) {
      var solved = store.solved.indexOf(c.num) >= 0;
      var cur = c.num === u && !solved;
      var locked = !solved && !cur;
      var st = solved ? 'solved' : (cur ? 'current' : 'locked');
      h += '<button class="filecard ' + st + '" data-file="' + c.num + '">' +
        '<div class="fc-thumb"></div>' +
        '<div class="fc-tab">' + fileCode(c) + '</div>' +
        '<div class="fc-main">' +
          '<div class="fc-name">' + (locked ? 'ملف مقفول' : c.title) + '</div>' +
          '<div class="fc-sub">' + (locked ? 'اقفل الملف اللي قبله الأول' : (c.client.name + ' · ' + c.when)) + '</div>' +
        '</div>' +
        '<div class="fc-state">' + (solved ? '<span class="stamp-img"></span>' : (cur ? '<span class="fc-now">مفتوح</span>' : '<span class="fc-lock"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg></span>')) + '</div>' +
        '</button>';
    });
    h += '<div class="shelf-art"></div><div class="shelf-foot">مكتب محمد إبراهيم للمحاماة</div>';
    $('#shelf-body').innerHTML = h;
    Engine.numFix($('#shelf-body'));
    $$('#shelf-body .filecard').forEach(function (b) {
      b.addEventListener('click', function () {
        var n = +b.dataset.file;
        if (b.classList.contains('locked')) { toast('الملف ده لسه مقفول. اقفل اللي قبله الأول.'); return; }
        openCase(n);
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

  /* ---------- فتح ملف ---------- */
  function openCase(num) {
    var c = byNum(num);
    if (!c) { renderShelf(); go('sc-shelf'); return; }
    var slot = store.cases[num] || null;
    Engine.open(c, slot, {
      save: function (st) { store.cases[num] = st; store.started = true; saveStore(); },
      shelf: function () { renderShelf(); go('sc-shelf'); },
      solved: function (cc) {
        if (store.solved.indexOf(cc.num) < 0) { store.solved.push(cc.num); }
        store.started = true; saveStore();
      },
      next: function (cc) {
        var nx = byNum(cc.num + 1);
        if (nx) { openCase(nx.num); } else { renderShelf(); go('sc-shelf'); }
      },
      nextLabel: function () { return byNum(num + 1) ? 'افتح الملف الجاي' : 'رجوع لرف الملفات'; }
    });
  }

  /* ---------- المقدمة ---------- */
  function renderIntro() {
    var h = '<div class="intro-mark">مكتب محمد إبراهيم</div>';
    INTRO.forEach(function (p, i) {
      h += '<p class="intro-p" style="animation-delay:' + (i * 90) + 'ms">' + p + '</p>';
    });
    h += '<div class="paper"><div class="paper-head">إزاي تلعب</div><p class="body">في كل ملف: افتح الأوراق، علّم الجمل الكاذبة، اربط كل كذبة بورقتها، وبعدها وجّه الاتهام بدليل واحد. الدفتر بيديك ملاحظات لو وقفت.</p></div>';
    $('#intro-body').innerHTML = h;
    Engine.numFix($('#intro-body'));
  }

  /* ---------- عن التطبيق ---------- */
  function renderAbout() {
    var h = '<div class="paper"><div class="paper-head">ملف القضية</div><p class="body">عشر قضايا متسلسلة، من غير نت ومن غير حساب. كل الأدلة جوه اللعبة — مفيش معلومة من برة محتاجة عشان تقفل أي ملف.</p></div>';
    h += '<h2 class="sec">المكتب</h2><div class="paper"><div class="paper-head">' + rankName() + '</div><p class="body">' + ar(store.solved.length) + ' من ' + ar(CASES.length) + ' ملفات مقفولة.</p></div>';
    h += '<h2 class="sec">الحفظ</h2><p class="small">اللعبة بتحفظ كل ملف لوحده: الأوراق اللي فتحتها، الخيوط اللي ربطتها، وملاحظاتك. لو قفلت التطبيق ورجعت، هتكمل من نفس المكان.</p>';
    h += '<h2 class="sec">التحديث</h2><div class="update-row">' +
      '<button class="btn ghost" id="btn-check" style="flex:1">تحقق من التحديث</button>' +
      '<button class="btn ghost" id="btn-reset" style="flex:1;color:#ff9a8f;border-color:rgba(179,56,47,.4)">امسح كل الملفات</button></div>' +
      '<div class="update-state" id="update-state"></div>';
    h += '<div class="credit"><div>Designed by Mohamed Ibrahim</div><div>© 2027 All rights reserved</div><div class="verline">v' + VERSION + '</div></div>';
    $('#about-body').innerHTML = h;
    $('#btn-check').addEventListener('click', function () {
      var st = $('#update-state');
      if (window.Android && Android.checkUpdate) { st.textContent = 'بيدور على تحديث…'; Android.checkUpdate(); }
      else st.textContent = 'التحديث بيشتغل على الموبايل بس.';
    });
    $('#btn-reset').addEventListener('click', confirmWipe);
    window.updateState = function (txt) { var st = $('#update-state'); if (st) st.textContent = txt; };
    go('sc-about');
  }

  function confirmWipe() {
    var h = '<div class="picker-head">تمسح كل الملفات؟</div><div class="picker-list">' +
      '<div class="paper"><div class="paper-head">انتبه</div><p class="body">كل الملفات اللي قفلتها والخيوط اللي ربطتها هتتمسح، ومش هينفع ترجع تاني.</p></div>' +
      '<button class="btn ghost wide" id="wipe-yes" style="color:#ff9a8f;border-color:rgba(179,56,47,.45);margin-top:6px">أيوة، امسح كل حاجة</button>' +
      '<button class="btn primary wide" id="wipe-no" style="margin-top:9px">لا، كمّل</button></div>';
    $('#picker-inner').innerHTML = h;
    $('#picker').classList.add('show');
    $('#wipe-yes').addEventListener('click', function () {
      Engine.closePicker();
      store = { v: 2, started: false, solved: [], cases: {} };
      saveStore();
      $('#btn-continue').hidden = true;
      $('#btn-open-office').textContent = 'افتح المكتب';
      renderShelf();
      go('sc-title');
      toast('كل الملفات اتمسحت.');
    });
    $('#wipe-no').addEventListener('click', function () { Engine.closePicker(); });
  }

  /* ---------- الربط ---------- */
  function boot() {
    var saved = loadStore();
    if (saved) { store = saved; }
    $$('.ver').forEach(function (e) { e.textContent = VERSION; });

    Engine.wire();

    $('#btn-open-office').addEventListener('click', function () {
      if (!store.started) {
        store.started = true; saveStore();
        renderIntro(); go('sc-intro'); return;
      }
      confirmWipe();
    });
    $('#btn-continue').addEventListener('click', function () { renderShelf(); go('sc-shelf'); });
    $('#btn-about').addEventListener('click', renderAbout);
    $('#about-back').addEventListener('click', function () { go('sc-title'); });
    $('#intro-back').addEventListener('click', function () { go('sc-title'); });
    $('#btn-shelf').addEventListener('click', function () { renderShelf(); go('sc-shelf'); });
    $('#shelf-back').addEventListener('click', function () { go('sc-title'); });
    var hubBack = $('#sc-hub .iconbtn.back');
    if (hubBack) hubBack.addEventListener('click', function () { Engine.back(); });

    if (store.started) {
      $('#btn-continue').hidden = false;
      $('#btn-open-office').textContent = 'ابدأ من الأول';
    }
    renderShelf();
    go('sc-title');

    window.onAndroidBack = function () {
      if ($('#picker').classList.contains('show')) { Engine.closePicker(); return 'handled'; }
      var cur = Engine.currentScreen();
      if (!cur || cur === 'sc-title' || cur === 'sc-shelf') return 'menu';
      if (cur === 'sc-intro' || cur === 'sc-about') { go('sc-title'); return 'handled'; }
      if (cur === 'sc-verdict') { renderShelf(); go('sc-shelf'); return 'handled'; }
      Engine.back();
      return 'handled';
    };
    document.documentElement.style.setProperty('--vh', window.innerHeight + 'px');
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();
})();
