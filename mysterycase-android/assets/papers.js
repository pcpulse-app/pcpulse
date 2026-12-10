/* ملف القضية — بيانات الأربع ورقات (متولّدة ومتسقة لكل قضية) */
window.Papers = (function () {
  'use strict';
  var AR = '٠١٢٣٤٥٦٧٨٩';
  function ar(s) { return String(s).replace(/[0-9]/g, function (d) { return AR[+d]; }); }

  var T = {
    1: { dob: '1992-03-14', f: 1, gov: '01', city: 'القاهرة', addr: '٧ شارع عبد الخالق ثروت، وسط البلد', job: 'مصممة جرافيك', veh: 'ملاكي', amt: '١٢٥٠٠', why: 'إيجار شقة عن شهر نوفمبر' },
    2: { dob: '1997-07-02', f: 1, gov: '01', city: 'القاهرة', addr: '١٢ شارع الميرغني، مصر الجديدة', job: 'ممرضة', veh: 'ملاكي', amt: '٨٠٠٠', why: 'دفعة مقدمة من المرتب' },
    3: { dob: '1997-01-20', f: 0, gov: '25', city: 'أسيوط', addr: '٥ شارع الجمهورية، أسيوط', job: 'مساعد عربة نوم', veh: 'ملاكي', amt: '٤٥٠٠٠', why: 'تعويض عن إصابة عمل' },
    4: { dob: '1985-05-09', f: 0, gov: '01', city: 'القاهرة', addr: '٣١ شارع الجيش، العباسية', job: 'حارس أمن', veh: 'نقل خفيف', amt: '٦٥٠٠', why: 'أجرة حراسة شهر أكتوبر' },
    5: { dob: '2000-11-23', f: 1, gov: '01', city: 'القاهرة', addr: '٨ شارع ٩، المعادي', job: 'طالبة دراسات عليا', veh: 'ملاكي', amt: '٢٥٠٠٠٠', why: 'تأمين على الحياة' },
    6: { dob: '1996-04-11', f: 0, gov: '21', city: 'الجيزة', addr: '١٤ شارع مراد، الجيزة', job: 'موظف إداري', veh: 'ملاكي', amt: '١٥٠٠٠', why: 'سلفة من الشركة' },
    7: { dob: '1997-09-30', f: 0, gov: '02', city: 'الإسكندرية', addr: '٢٢ شارع صفية زغلول، محرم بك', job: 'محاسب', veh: 'ملاكي', amt: '٩٠٠٠', why: 'إيجار شقة عن شهر سبتمبر' },
    8: { dob: '1992-06-18', f: 0, gov: '01', city: 'القاهرة', addr: '٩ شارع شبرا، روض الفرج', job: 'مهندس مدني', veh: 'ملاكي', amt: '٢٢٠٠٠', why: 'مقاولة تشطيبات' },
    9: { dob: '1998-02-07', f: 0, gov: '21', city: 'الجيزة', addr: '٦ شارع التحرير، الدقي', job: 'باحث دكتوراه', veh: 'ملاكي', amt: '٣٠٠٠٠', why: 'منحة بحثية' },
    10: { dob: '1994-08-25', f: 0, gov: '01', city: 'القاهرة', addr: '١٨ شارع فيصل، الهرم', job: 'موظف مطالبات', veh: 'ملاكي', amt: '١١٥٠٠', why: 'مصاريف انتقالات' }
  };

  function checkDigit(n13) {
    var w = [2, 7, 6, 5, 4, 3, 2, 7, 6, 5, 4, 3, 2], s = 0;
    for (var i = 0; i < 13; i++) s += (+n13[i]) * w[i];
    var r = (11 - (s % 11)) % 11;
    return r > 9 ? 0 : r;
  }
  function nid(t, seed) {
    var p = t.dob.split('-');
    var yy = p[0].slice(2), mm = p[1], dd = p[2];
    var century = (+p[0] < 2000) ? '2' : '3';
    var serial = String(1000 + ((seed * 137) % 8999)).slice(0, 3);
    var last = t.f ? '2' : '1';
    var n13 = century + yy + mm + dd + t.gov + serial + last;
    return n13 + checkDigit(n13);
  }

  function of(CASE) {
    var num = (CASE && CASE.num) || 1;
    var t = T[num] || T[1];
    var d = (CASE.evidence || []).filter(function (e) { return /الطب الشرعي|تشريح/.test((e.tag || '') + (e.title || '')); })[0];
    var facts = (CASE.brief && CASE.brief.facts) || [];
    var vic = '';
    for (var i = 0; i < facts.length; i++) {
      if (/القتيل|الضحية|القتيلة/.test(facts[i][0])) { vic = String(facts[i][1]).split('،')[0].trim(); break; }
    }
    var name = (CASE.client && CASE.client.name) || '';
    var id = nid(t, num);
    var lic = t.gov + String(100000 + ((num * 7919) % 899999)).slice(0, 6);
    var exp = '٢٠٢' + ar(7 + (num % 3)) + '/' + ar(String(1 + (num % 9)).padStart(2, '0')) + '/' + ar(String(10 + (num % 18)));
    var rec = t.gov + String(10000 + ((num * 613) % 89999)).slice(0, 5);
    var party2 = vic || 'شركة النيل للتجارة';
    var clause1 = 'اتفق الطرفان على أن يلتزم الطرف الثاني بتسليم الوحدة الكائنة في ' + t.addr + ' خالية من أي شواغل أو نزاعات في تاريخ التوقيع.';
    var clause2 = 'مدة الاتفاق سنتان تبدأ من تاريخ التوقيع، والقيمة الشهرية ' + t.amt + ' جنيهًا تُسدد في أول كل شهر، ويُعد الإيصال الموقع من الطرف الأول مخالصة.';
    return {
      name: name, nid: ar(id), birth: ar(t.dob.split('-').reverse().join('/')),
      addr: t.addr, job: t.job, city: t.city,
      lic: { no: ar(lic), exp: exp, veh: t.veh },
      party2: party2, clause1: clause1, clause2: clause2,
      rec: { no: ar(rec), from: name, amount: t.amt + ' جنيهًا', why: t.why, receiver: name },
      report: (d && d.body && d.body[0]) || ''
    };
  }
  function hash(str) {
    var h = 7, x = String(str || '');
    for (var i = 0; i < x.length; i++) h = (h * 31 + x.charCodeAt(i)) % 99991;
    return h;
  }
  function personCard(CASE, name) {
    var num = (CASE && CASE.num) || 1;
    var t0 = T[num] || T[1];
    var seed = hash(name);
    var y = 1962 + (seed % 34);
    var mm = String(1 + (seed % 12)).padStart(2, '0');
    var dd = String(1 + (seed % 27)).padStart(2, '0');
    var t = { dob: y + '-' + mm + '-' + dd, f: 0, gov: t0.gov };
    return { nid: ar(nid(t, seed % 97)), birth: ar(dd + '/' + mm + '/' + y), job: t0.job, age: ar(String(2026 - y)), sex: 'ذكر' };
  }
  return { of: of, ar: ar, personCard: personCard };
})();
