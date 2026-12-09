// الوردية — خريطة الجناح والأشياء. الإحداثيات بوحدات (الوحدة ~ متر).
// النصوص كلها في story.js، والأشياء بتشاور عليها بـ story:[رقم الليلة-1, رقم النقطة].
window.WORLD = {
  rooms: [
    { id: "corridor",  name: "الممر",              x: 14, y: 6,   w: 7,  h: 68, tone: "corr" },
    { id: "reception", name: "الاستقبال",           x: 0,  y: 58,  w: 14, h: 16, tone: "room" },
    { id: "ward",      name: "عنبر 3",              x: 21, y: 58,  w: 25, h: 16, tone: "room" },
    { id: "store",     name: "المخزن",              x: 0,  y: 42,  w: 14, h: 16, tone: "store" },
    { id: "room3103",  name: "غرفة 3103",           x: 21, y: 42,  w: 13, h: 16, tone: "room" },
    { id: "records",   name: "غرفة السجلات",        x: 0,  y: 26,  w: 14, h: 16, tone: "room" },
    { id: "nurse",     name: "أوضة التمريض",        x: 21, y: 26,  w: 13, h: 16, tone: "room" },
    { id: "or",        name: "غرفة العمليات القديمة", x: 0, y: 10,  w: 14, h: 16, tone: "or" },
    { id: "mortuary",  name: "المشرحة",             x: 21, y: 10,  w: 13, h: 16, tone: "cold" },
    { id: "roof",      name: "السطح",               x: 0,  y: -12, w: 46, h: 18, tone: "roof" }
  ],
  doors: [
    { id: "d_reception", a: "reception", b: "corridor", x: 12.6, y: 63.5, w: 2.8, h: 4 },
    { id: "d_ward",      a: "ward",      b: "corridor", x: 19.6, y: 63.5, w: 2.8, h: 4 },
    { id: "d_store",     a: "store",     b: "corridor", x: 12.6, y: 47.5, w: 2.8, h: 4 },
    { id: "d_3103",      a: "room3103",  b: "corridor", x: 19.6, y: 47.5, w: 2.8, h: 4, locked: "key3103", label: "باب غرفة 3103" },
    { id: "d_records",   a: "records",   b: "corridor", x: 12.6, y: 31.5, w: 2.8, h: 4 },
    { id: "d_nurse",     a: "nurse",     b: "corridor", x: 19.6, y: 31.5, w: 2.8, h: 4 },
    { id: "d_or",        a: "or",        b: "corridor", x: 12.6, y: 15.5, w: 2.8, h: 4 },
    { id: "d_mortuary",  a: "mortuary",  b: "corridor", x: 19.6, y: 15.5, w: 2.8, h: 4 },
    { id: "d_roof",      a: "roof",      b: "corridor", x: 15.5, y: 4.6,  w: 4,   h: 2.8 }
  ],


  // أثاث ثابت (مش بيتلمس) — بيدي الشكل للمكان
  props: [
    { room: "reception", x: 5.4,  y: 73.1, w: 6.4, h: 1.1, draw: "desk" },
    { room: "reception", x: 3.2,  y: 68.6, w: 1.2, h: 1.2, draw: "crate" },
    { room: "reception", x: 12.9, y: 73.3, w: 1.2, h: 1.0, draw: "cabinet" },
    { room: "ward", x: 24.2, y: 60.8, w: 2.6, h: 3.4, draw: "bed" },
    { room: "ward", x: 27.6, y: 60.8, w: 2.6, h: 3.4, draw: "bed" },
    { room: "ward", x: 31.0, y: 60.8, w: 2.6, h: 3.4, draw: "bed" },
    { room: "ward", x: 37.6, y: 60.8, w: 2.6, h: 3.4, draw: "bed" },
    { room: "ward", x: 24.2, y: 68.4, w: 2.6, h: 3.4, draw: "bed" },
    { room: "ward", x: 37.6, y: 68.4, w: 2.6, h: 3.4, draw: "bed" },
    { room: "ward", x: 41.4, y: 70.6, w: 1.4, h: 1.4, draw: "crate" },
    { room: "store", x: 5.6,  y: 48.4, w: 5.6, h: 1.4, draw: "shelf" },
    { room: "store", x: 6.4,  y: 57.2, w: 7,   h: 1.4, draw: "shelf" },
    { room: "store", x: 11.8, y: 43.6, w: 2,   h: 1.6, draw: "crate" },
    { room: "room3103", x: 26.6, y: 50.4, w: 2.6, h: 3.6, draw: "bed" },
    { room: "room3103", x: 31.8, y: 44.4, w: 1.2, h: 1.2, draw: "crate" },
    { room: "records", x: 2.6,  y: 33.4, w: 1.6, h: 6.4, draw: "shelf" },
    { room: "records", x: 11.6, y: 33.6, w: 1.8, h: 5.2, draw: "shelf" },
    { room: "nurse", x: 24.6, y: 30.6, w: 5.4, h: 1.4, draw: "desk" },
    { room: "nurse", x: 30.4, y: 29.6, w: 1.2, h: 1.2, draw: "crate" },
    { room: "or", x: 3.4,  y: 20.4, w: 2.2, h: 1.4, draw: "tray" },
    { room: "or", x: 9.6,  y: 13.4, w: 1.4, h: 1.4, draw: "crate" },
    { room: "mortuary", x: 22.6, y: 13.4, w: 1.6, h: 6.4, draw: "cabinet" },
    { room: "mortuary", x: 29.6, y: 12.4, w: 2.4, h: 1.2, draw: "tray" },
    { room: "roof", x: 6.4,  y: -9.6, w: 2.6, h: 2.6, draw: "crate" },
    { room: "roof", x: 16.6, y: -9.6, w: 1.4, h: 1.4, draw: "crate" },
    { room: "corridor", x: 15.4, y: 57.4, w: 1.4, h: 2.4, draw: "shelf" },
    { room: "corridor", x: 18.6, y: 40.4, w: 1.4, h: 2.4, draw: "shelf" },
    { room: "corridor", x: 15.6, y: 23.4, w: 1.4, h: 2.4, draw: "shelf" }
  ],

  // كل ليلة: مكان البداية، المطلوب، وإيه اللي بيكمّلها
  nights: [
    { n: 1, start: { room: "reception", x: 7, y: 70 }, light: .55,
      goal: "افتح خزانة المفاتيح، وخد مفتاح 3103" },
    { n: 2, start: { room: "ward", x: 23, y: 71 }, light: .5,
      goal: "افتح دولاب الأدوية، وبعدها قف عند سرير 12" },
    { n: 3, start: { room: "or", x: 7, y: 23 }, light: .3,
      goal: "رجّع الكهربا لغرفة العمليات القديمة" },
    { n: 4, start: { room: "store", x: 7, y: 55 }, light: .45,
      goal: "لاقي الصندوق اللي باسمك وافتحه" },
    { n: 5, start: { room: "records", x: 7, y: 39 }, light: .45,
      goal: "افتح درج الأرشيف، واقرا الملف اللي جواه" },
    { n: 6, start: { room: "mortuary", x: 26, y: 24 }, light: .4,
      goal: "افتح الدرج اللي عليه اسمك" },
    { n: 7, start: { room: "roof", x: 20, y: 3 }, light: .55,
      goal: "رتّب الورق اللي على السطح" }
  ],

  objects: [
    // ---------- الليلة 1: الاستقبال ----------
    { id: "n1_ledger", n: [1], room: "reception", x: 4.4, y: 64.2, w: 2.6, h: 1.3, draw: "desk", label: "دفتر التسليم", story: [0, 0] },
    { id: "n1_board",  n: [1], room: "reception", x: 3.6, y: 59.2, w: 3.4, h: 0.7, draw: "board", label: "لوحة الغرف", story: [0, 1] },
    { id: "n1_map",    n: [1], room: "reception", x: 12.9, y: 60.6, w: 0.7, h: 2.6, draw: "board", label: "مخطط الدور", story: [0, 2] },
    { id: "n1_note",   n: [1], room: "reception", x: 9.2, y: 66.4, w: 1.8, h: 1.1, draw: "drawer", label: "درج المكتب", story: [0, 3] },
    { id: "n1_tv",     n: [1], room: "reception", x: 7.2, y: 73.2, w: 2.6, h: 0.6, draw: "tv", label: "تلفزيون الاستقبال", story: [0, 4] },
    { id: "n1_cab",    n: [1], room: "reception", x: 11.9, y: 70.2, w: 1.9, h: 1.3, draw: "cabinet", label: "خزانة المفاتيح", story: [0, 5],
      act: { type: "open", needs: ["c2", "c3"], doneFrom: [0, "done"], sets: "key_taken", gives: "key3103",
             miss: ["الخزانة مقفولة بأربع أرقام، ومفيش كود مكتوب في أي حتة.",
                    "لازم أعرف الغرفة اللي مش على اللوحة الأول، واللي مكتوب عليها مقفولة في المخطط."] } },
    { id: "n1_bed", n: [1, 2, 3, 4, 5, 6, 7], room: "room3103", x: 30.2, y: 50.4, w: 2.6, h: 3.6, draw: "bed", label: "سرير الغرفة",
      p: ["سرير واحد، والمرتبة لسه فيها شكل حد كان قاعد.", "ملاية مطوية على الحيطة، ومحدش فتحها من سنين."] },
    { id: "n1_scratch", n: [1], room: "room3103", x: 33.2, y: 44.2, w: 0.6, h: 2.2, draw: "mark", label: "خربشة على الحيطة", story: [0, 0], showWhen: "key_taken",
      act: { type: "end", text: ["على الحيطة، بالقلم، رقم واحد: 2:40.", "نفس الرقم اللي في دفتر التسليم. نفس الخط."] } },

    // ---------- الليلة 2: العنبر ----------
    { id: "n2_white",  n: [2], room: "ward", x: 26.5, y: 58.8, w: 3.6, h: 0.7, draw: "board", label: "اللوحة البيضا", story: [1, 0] },
    { id: "n2_bed12",  n: [2], room: "ward", x: 43, y: 64.5, w: 2.6, h: 3.6, draw: "bed", label: "سرير 12", story: [1, 1] },
    { id: "n2_files",  n: [2], room: "ward", x: 31, y: 70.6, w: 2.4, h: 1.2, draw: "desk", label: "ملفات على المكتب", story: [1, 2] },
    { id: "n2_drug",   n: [2], room: "ward", x: 24.5, y: 70.4, w: 2.2, h: 1.2, draw: "desk", label: "سجل الأدوية", story: [1, 3] },
    { id: "n2_empty",  n: [2], room: "ward", x: 25, y: 64.5, w: 2.6, h: 3.6, draw: "bed", label: "السرير الفاضي", story: [1, 4] },
    { id: "n2_med",    n: [2], room: "ward", x: 34.5, y: 60.2, w: 1.9, h: 1.3, draw: "cabinet", label: "دولاب الأدوية", story: [1, 5],
      act: { type: "open", needs: ["c7", "c8"], doneFrom: [1, "done"], sets: "med_open",
             miss: ["دولاب الأدوية مقفول بقفل تلات أرقام.",
                    "مكتوب على بابه: «الرقم = رقم الملف اللي لسه مجاش». لازم أشوف الملفات الأول."] } },
    { id: "n2_monitor", n: [2], room: "ward", x: 40.4, y: 62.2, w: 1.2, h: 0.8, draw: "monitor", label: "مونيتور سرير 12",
      act: { type: "end", needFlag: "med_open", needFlagMiss: ["المونيتور بيزّن بسرعة، ومفيش حاجة أقدر أعملها هنا.",
                    "أنا لسه محتاج أشوف اللي في دولاب الأدوية الأول."],
             text: ["الزنة بقت أسرع. أسرع. وبعدين صوت واحد طويل، ومفيش حاجة بعده.",
                    "الساعة 2:40. الحاج سيد مات."] } },

    // ---------- الليلة 3: غرفة العمليات ----------
    { id: "n3_table",  n: [3], room: "or", x: 7, y: 18.4, w: 2.8, h: 1.7, draw: "desk", label: "طرابيزة العمليات", story: [2, 0] },
    { id: "n3_mirror", n: [3], room: "or", x: 1.1, y: 13.2, w: 0.6, h: 2.4, draw: "board", label: "المراية", story: [2, 1] },
    { id: "n3_sticker",n: [3], room: "or", x: 5, y: 10.7, w: 2.2, h: 0.6, draw: "board", label: "لافتة الصيانة", story: [2, 2] },
    { id: "n3_tray",   n: [3], room: "or", x: 10.2, y: 22.2, w: 1.8, h: 1.1, draw: "tray", label: "صينية الأدوات", story: [2, 3] },
    { id: "n3_l1",     n: [3], room: "or", x: 12.6, y: 11.2, w: 1.2, h: 1.0, draw: "lever", label: "مفتاح 1 — الرئيسي", act: { type: "lever", id: "1" } },
    { id: "n3_l2",     n: [3], room: "or", x: 12.6, y: 14.2, w: 1.2, h: 1.0, draw: "lever", label: "مفتاح 2 — القاطع", act: { type: "lever", id: "2" } },
    { id: "n3_l3",     n: [3], room: "or", x: 12.6, y: 17.2, w: 1.2, h: 1.0, draw: "lever", label: "مفتاح 3 — التشغيل", act: { type: "lever", id: "3" } },
    { id: "n3_mark",   n: [3], room: "or", x: 2.6, y: 24.4, w: 2.2, h: 0.6, draw: "mark", label: "خربشة على الحيطة", showWhen: "power_on",
      act: { type: "end", needFlag: "power_on", needFlagMiss: ["الغرفة ضلمة، ومش شايف حاجة على الحيطة.", "المولد لازم يشتغل الأول."],
             text: ["على الحيطة جنب الباب، بالقلم: 2:40.", "نفس الرقم. نفس الخط. وأنا لسه مش فاكر إني دخلت الغرفة دي في حياتي."] } },

    // ---------- الليلة 4: المخزن ----------
    { id: "n4_sign",   n: [4], room: "store", x: 2.4, y: 43.2, w: 3.4, h: 0.7, draw: "board", label: "لافتة الرفوف", story: [3, 0] },
    { id: "n4_box14",  n: [4], room: "store", x: 6.4, y: 50.2, w: 2.2, h: 1.4, draw: "crate", label: "كرتونة مفتوحة", story: [3, 1] },
    { id: "n4_far",    n: [4], room: "store", x: 12.2, y: 47.6, w: 1.6, h: 2.2, draw: "shelf", label: "رف بعيد", story: [3, 2] },
    { id: "n4_end",    n: [4], room: "store", x: 12.0, y: 53.4, w: 1.8, h: 1.2, draw: "tray", label: "حاجة على الأرض في آخر المخزن", showWhen: "box_open",
      act: { type: "end", needFlag: "box_open",
        needFlagMiss: ["لسه مفتحتش صندوقي.", "اللي في آخر المخزن مستني بعد الصندوق."],
        text: ["في آخر المخزن، حاجة على الأرض. ملاية مطوية، ومرطبة.",
                "الطيّة نفسها اللي شفتها على السرير في 3103."] } },
    { id: "n4_mybox",  n: [4], room: "store", x: 9.6, y: 45.2, w: 2.2, h: 1.5, draw: "crate", label: "صندوق مكتوب عليه 28 27 12 20", story: [3, 3],
      act: { type: "open", needs: ["c13"], doneFrom: [3, "done"], sets: "box_open", gives: "shal",
             miss: ["الصندوق مقفول، ومكتوب على غطاه أربع أرقام: 28 27 12 20.",
                    "لازم أعرف الأرقام دي بتحوّل لإيه. في حاجة على الرفوف بتشرح الجدول."] } },

    // ---------- الليلة 5: السجلات ----------
    { id: "n5_card",   n: [5], room: "records", x: 2.4, y: 27.4, w: 2.4, h: 0.8, draw: "board", label: "كارت الفهرس", story: [4, 0] },
    { id: "n5_deaths", n: [5], room: "records", x: 5.2, y: 34.2, w: 2.6, h: 1.4, draw: "desk", label: "دفتر الوفيات 2014", story: [4, 1] },
    { id: "n5_note",   n: [5], room: "records", x: 3, y: 40.2, w: 1.4, h: 1.0, draw: "paper", label: "ورقة على الأرض", story: [4, 2] },
    { id: "n5_birth",  n: [5], room: "records", x: 11.2, y: 30.4, w: 2.2, h: 1.2, draw: "desk", label: "ملف حياة مفتوح", story: [4, 3] },
    { id: "n5_drawer", n: [5], room: "records", x: 11.8, y: 38.4, w: 1.9, h: 1.3, draw: "drawer", label: "قفل الأرشيف", story: [4, 4],
      act: { type: "open", needs: ["c15", "c16"], doneFrom: [4, "done"], sets: "file_open",
             miss: ["قفل الأرشيف أربع أرقام، ومكتوب على الكارت اللي جنبه إزاي الكود بيتكوّن.",
                    "محتاج أعرف أنهي وفاة بالظبط قبل ما أفتح."] } },
    { id: "n5_file",   n: [5], room: "records", x: 8.4, y: 27.6, w: 2.2, h: 1.2, draw: "paper", label: "ملف 3103/2014", showWhen: "file_open",
      act: { type: "end", needFlag: "file_open", needFlagMiss: ["الملف لسه في الدرج المقفول.", "لازم أفتح الأرشيف الأول."],
             text: ["سعاد عبد الرحمن. أمي.", "السبب: جرعة أنسولين مضاعفة. الممرض المسؤول: يوسف عبد الرحمن — طالب تمريض، تغطية."] } },

    // ---------- الليلة 6: المشرحة ----------
    { id: "n6_log",    n: [6], room: "mortuary", x: 23.4, y: 11.6, w: 2.6, h: 1.2, draw: "desk", label: "دفتر المشرحة", story: [5, 0] },
    { id: "n6_tags",   n: [6], room: "mortuary", x: 32.4, y: 14.4, w: 0.7, h: 2.8, draw: "board", label: "اللافتات", story: [5, 1] },
    { id: "n6_autopsy",n: [6], room: "mortuary", x: 27, y: 20.4, w: 2.6, h: 1.5, draw: "desk", label: "طرابيزة التشريح", story: [5, 2] },
    { id: "n6_fridge", n: [6], room: "mortuary", x: 32.6, y: 22.4, w: 1.8, h: 1.5, draw: "cabinet", label: "التلاجة", story: [5, 3] },
    { id: "n6_drawer", n: [6], room: "mortuary", x: 23.6, y: 24.4, w: 2.0, h: 1.4, draw: "drawer", label: "درج رقم 6", story: [5, 4],
      act: { type: "open", needs: ["c18", "c19"], doneFrom: [5, "done"], sets: "drawer6_open",
             miss: ["الدرج مقفول، واللافتة اللي عليه باسمي وتاريخها بكرة.",
                    "محتاج أتأكد الأول: الدفتر بيقول كام حالة، واللافتات كام."] } },
    { id: "n6_note",   n: [6], room: "mortuary", x: 28.6, y: 11.4, w: 1.4, h: 1.0, draw: "paper", label: "ورقة في الدرج", showWhen: "drawer6_open",
      act: { type: "end", needFlag: "drawer6_open", needFlagMiss: ["الدرج لسه مقفول."],
             text: ["الدرج اتفتح. فاضي، نضيف.", "وفيه ورقة مطوية بخطي: «مش دلوقتي. لسه مش دلوقتي.»"] } },

    // ---------- الليلة 7: السطح ----------
    { id: "n7_rail",   n: [7], room: "roof", x: 4, y: -1.4, w: 4, h: 0.6, draw: "rail", label: "سور السطح", story: [6, 0] },
    { id: "n7_book",   n: [7], room: "roof", x: 34, y: 2.2, w: 2.4, h: 1.2, draw: "desk", label: "دفتر الوردية", story: [6, 1] },
    { id: "n7_sky",    n: [7], room: "roof", x: 30, y: -8, w: 3, h: 0.6, draw: "mark", label: "السما", story: [6, 2] },
    { id: "n7_pm",     n: [7], room: "roof", x: 18, y: -4.6, w: 1.3, h: 1.3, draw: "paper", label: "ورقة: أمك — 2014", act: { type: "paper", id: "m" } },
    { id: "n7_ps",     n: [7], room: "roof", x: 21, y: -3.2, w: 1.3, h: 1.3, draw: "paper", label: "ورقة: الحاج سيد", act: { type: "paper", id: "s" } },
    { id: "n7_pn",     n: [7], room: "roof", x: 24, y: -4.6, w: 1.3, h: 1.3, draw: "paper", label: "ورقة: نادية محمد", act: { type: "paper", id: "n" } },
    { id: "n7_pa",     n: [7], room: "roof", x: 27, y: -3.2, w: 1.3, h: 1.3, draw: "paper", label: "ورقة: آدم سعيد", act: { type: "paper", id: "a" } },
    { id: "n7_phone",  n: [7], room: "roof", x: 12.6, y: -3.4, w: 1.4, h: 1.2, draw: "phone", label: "التليفون اللاسلكي", story: [6, 3],
      act: { type: "phone" } },

    // ---------- النهايات: تلات حاجات على السطح بعد الترتيب ----------
    { id: "end_confess", n: [7], room: "roof", x: 8, y: 1.4, w: 2.4, h: 1.2, draw: "desk", label: "سجل الوردية", showWhen: "papers_done",
      act: { type: "ending", id: "confess" } },
    { id: "end_run",     n: [7], room: "roof", x: 42, y: 3.4, w: 2.6, h: 1.2, draw: "door", label: "سلم الخارج", showWhen: "papers_done",
      act: { type: "ending", id: "run" } },
    { id: "end_write",   n: [7], room: "roof", x: 37, y: -5.4, w: 2.4, h: 1.2, draw: "desk", label: "دفتر جديد", showWhen: "papers_done",
      act: { type: "ending", id: "write" } }
  ],

  // ترتيب الورق الصح في الليلة السابعة
  paperOrder: ["m", "s", "n", "a"],

  // ترتيب مفاتيح الكهربا
  leverOrder: ["2", "1", "3"]
};
