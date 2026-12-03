package com.mdibrahim.pharaoh;

/** All Arabic text of the game: level names, the intro cutscene, the papyri and the ending. */
public class Story {

    public static final String TITLE = "لعنة الفراعنة";
    public static final String SUBTITLE = "رحلة كريم في زمن الفراعنة";

    public static final String[] LEVEL_NAMES = {
            "مدخل الهرم",
            "سرداب النار",
            "قاعة الجعارين",
            "مقبرة العمال",
            "بئر الأفاعي",
            "معبد الكاهن",
            "قاعة الجرار",
            "مقبرة الملوك",
            "طريق أنوبيس",
            "بوابة أنوبيس"
    };

    /** intro cutscene: scene id, then the caption lines */
    public static final int[][] INTRO_SCENES = {
            {0}, {1}, {2}, {3}, {4}, {5}
    };

    public static final String[][] INTRO_TEXT = {
            {"الصحراء، قبل الغروب.", "كريم، شاب مصري، وقف أمام الهرم", "اللي حلم بيه من وهو صغير."},
            {"دخل الهرم بمشعله.", "الممر كان أطول من أي خريطة شافها،", "والهوا كان بارد بشكل غريب."},
            {"في الآخر لقى حجرة مش موجودة في أي كتاب.", "تابوت حجري، وجعران ذهبي على الصدر.", "مد كريم إيده وخد الجعران."},
            {"التابوت اتفتح لوحده.", "المومياء فتحت عينيها،", "وبصت له كأنها بتعرفه من زمان."},
            {"", "", ""},
            {"فتح عينيه في مكان تاني.", "الشمس فوق المعبد، والناس بتبص له", "كأنه غريب... أو كأنه مجرم."}
    };

    /** captions shown on the black screen after fainting */
    public static final String FAINT_TEXT = "أغمي على كريم...";

    /** papyri: one per level, found in the level, opens a reading panel */
    public static final String[] PAPYRI = {
            // 1
            "البردية الأولى: كاهن معبد الشمس يكتب: في السنة الثالثة من حكم الملك، ظهر رجل غريب في المعبد. ملابسه مش من قماشنا، ولسانه مش من لغتنا، وفي إيده جعران من ذهب ما شفناه قبل كده.",
            // 2
            "البردية الثانية: الجعران ده مش زينة. ده قلب الإله، اللي بيحفظ النظام. اللي ياخده، الظلام ياخد الأرض مكانه. حرسنا التابوت ليل ونهار، لكن الحرامي سبقنا.",
            // 3
            "البردية الثالثة: من يومها النيل قلّ، والموت مشي في الشوارع. الكهنة قالوا: الحرامي لازم يرجع الجعران بإيده، ويدفع التمن من عمره، وإلا اللعنة تفضل على الأرض لألف سنة.",
            // 4
            "البردية الرابعة: بنى الملك تابوتين، مش تابوت واحد. الأول للحرامي، والتاني للي هيدفع التمن. الكهنة رفضوا يقولوا مين اللي جوه التاني. الحجر اتقفل، والاسم اتشال من كل السجلات.",
            // 5
            "البردية الخامسة: الحرامي قال إنه جاي من زمن تاني، وإنه مش عارف إن الجعران بيخص حد. الكاهن رد عليه: انت جيت هنا بإيدك، والزمن مش حجة. اللي ياخد قلب الإله، قلبه يبقى مكانه.",
            // 6
            "البردية السادسة: أنوبيس، حارس الميزان، مش إله ظالم. هو بس بيعمل شغله. اللي بيواجهه وبيغلبه، بياخد حقه... وبيكتشف إن الحق مش دايماً رجوع.",
            // 7
            "البردية السابعة: كل مومياء في الهرم ده كانت بشر. كل واحد فيهم دخل بمزاجه، وخد حاجة مش بتاعته، وافتكر إنه أقوى من اللعنة. الهرم مش سجن، الهرم مرايا.",
            // 8
            "البردية الثامنة: قبل ما الحرامي يموت، طلب حاجة واحدة: إنه يفضل صاحي. الكهنة ضحكوا وقالوا له: هتفضل صاحي، وهتشوف كل واحد جاي ياخد اللي مش بتاعه، وهتخاف من وشك انت.",
            // 9
            "البردية التاسعة: التابوت اللي في الحجرة المخفية... اللي جواه الحرامي نفسه. عشان كده المومياء ما خافتش منه، وما هجمتش عليه. كانت مستنياه يرجع. كانت مستنية نفسها.",
            // 10
            "البردية العاشرة: اللعنة مش هتتكسر لما أنوبيس يقع. هتتكسر لما الحرامي يختار: يرجع لزمنه ويسيب الأرض تموت، أو يفضل هنا حارس للأبد. كريم... انت الحرامي."
    };

    /** shown after the boss falls */
    public static final String[][] ENDING_TEXT = {
            {"أنوبيس وقع على الرمل.", "الجعران في إيد كريم بقى تقيل،", "كأنه بيزن من جواه."},
            {"كريم فتح البردية الأخيرة.", "وقرأ اسمه مكتوب بحبر قديم", "من قبل ما يتولد."},
            {"\"أنا... أنا المومياء؟\"", "التابوت اللي خوّفه في أول يوم", "كان بيحرس... نفسه."},
            {"\"مش هرجع لزمني غير لما أشوف", "المومياء اللي عملت اللعنة.\"", "وبص حواليه، ومحدش كان هناك غيره."},
            {"", "", ""}
    };

    public static final String TO_BE_CONTINUED = "انتظر الجزء الثاني قريباً";
    public static final String CREDIT = "Designed by Mohamed Ibrahim © 2027";

    // UI strings
    public static final String START = "ابدأ الرحلة";
    public static final String LEVELS = "المراحل";
    public static final String SETTINGS = "الإعدادات";
    public static final String BACK = "رجوع";
    public static final String RESUME = "إكمال";
    public static final String RETRY = "من الأول";
    public static final String MENU = "القائمة";
    public static final String SFX = "صوت اللعبة";
    public static final String MUSIC = "الموسيقى";
    public static final String ON = "شغال";
    public static final String OFF = "مقفول";
    public static final String COINS = "عملات";
    public static final String JEWELS = "جواهر";
    public static final String LEVEL = "مرحلة";
    public static final String LOCKED = "مقفولة";
    public static final String TAP = "المس الشاشة";
    public static final String GAME_OVER = "مات كريم";
    public static final String PAUSED = "وقفة";
    public static final String COMPLETE = "خلصت المرحلة";
    public static final String PAPYRUS_FOUND = "لقيت بردية";
    public static final String NEW_WEAPON = "خدت الخنجر الفرعوني";
    public static final String BOSS_NAME = "أنوبيس";
}
