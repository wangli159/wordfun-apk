package com.wordfun.app;

/** 全部内容内置在 App 中，运行时不需要网络。 */
public final class WordData {

    public static final class Word {
        public final String word, phonetic, meaning, emoji, cat, sentence, sentenceCn, tip;
        public final String[][] skit;
        Word(String word, String phonetic, String meaning, String emoji, String cat,
             String sentence, String sentenceCn, String tip, String[][] skit) {
            this.word = word; this.phonetic = phonetic; this.meaning = meaning;
            this.emoji = emoji; this.cat = cat; this.sentence = sentence;
            this.sentenceCn = sentenceCn; this.tip = tip; this.skit = skit;
        }
    }

    public static final class Category {
        public final String id, name, emoji, desc;
        public final int color;
        Category(String id, String name, String emoji, String desc, int color) {
            this.id = id; this.name = name; this.emoji = emoji; this.desc = desc; this.color = color;
        }
    }

    public static final class GrammarQ {
        public final String q; public final String[] options; public final int answer; public final String tip;
        GrammarQ(String q, String[] options, int answer, String tip) {
            this.q = q; this.options = options; this.answer = answer; this.tip = tip;
        }
    }

    public static final class GameDef {
        public final String id, name, emoji, desc; public final int color;
        GameDef(String id, String name, String emoji, String desc, int color) {
            this.id = id; this.name = name; this.emoji = emoji; this.desc = desc; this.color = color;
        }
    }

    public static final Category[] CATEGORIES = {
        new Category("food", "美食街", "🍔", "吃货必学的单词", 0xFFFF8A65),
        new Category("animal", "动物园", "🦁", "和小动物做朋友", 0xFF4ECDC4),
        new Category("school", "教室角", "🎒", "每天都会用到", 0xFFA78BFA),
        new Category("action", "运动场", "🏃", "动起来才记得牢", 0xFFFFD166),
        new Category("feel", "心情屋", "😊", "说出你的小情绪", 0xFFF472B6),
        new Category("nature", "大自然", "🌈", "抬头看看世界", 0xFF60A5FA)
    };

    public static final GameDef[] GAMES = {
        new GameDef("flip", "记忆翻翻乐", "🃏", "翻开卡片找搭档", 0xFFFF8A65),
        new GameDef("listen", "听音抢答", "🎧", "听发音，选单词", 0xFF4ECDC4),
        new GameDef("spell", "字母拼拼乐", "🔤", "打乱字母排排好", 0xFFA78BFA),
        new GameDef("grammar", "语法小侦探", "🕵️", "找答案，读整句", 0xFFFFD166),
        new GameDef("whack", "单词打地鼠", "🔨", "英汉互译，敲中就跑不掉", 0xFFF472B6),
        new GameDef("shoot", "单词射击场", "🎯", "打中写着正确答案的气球", 0xFF38BDF8),
        new GameDef("e2c", "英译汉挑战", "🌏", "看英文，选中文意思", 0xFF60A5FA),
        new GameDef("c2e", "汉译英挑战", "🈶", "看中文，选英文单词", 0xFF34D399),
        new GameDef("flash", "闪电记忆", "⚡", "看一眼就藏起来", 0xFFFFA94D),
        new GameDef("bomb", "单词炸弹", "💣", "限时拆弹更刺激", 0xFFEF5B5B),
        new GameDef("dictation", "听写小达人", "✍️", "听发音，写出单词", 0xFF8B5CF6),
        new GameDef("split", "拆词小工匠", "✂️", "拆开零件再拼回去", 0xFF22C1A8),
        new GameDef("match", "单词连连看", "🧩", "点两张配成一对就消除", 0xFF7C6BF5),
        new GameDef("bubble", "字母泡泡", "🫧", "泡泡飘起来，按顺序点字母", 0xFF2BB3D6)
    };

    private static String[][] skit(String a, String b, String c, String d, String e, String f) {
        return new String[][]{{a, b}, {c, d}, {e, f}};
    }

    public static final Word[] WORDS = {
        new Word("apple", "/ˈæpl/", "苹果", "🍎", "food", "I eat an apple every day.", "我每天吃一个苹果。",
            "啊—剖！张大嘴咬一口，就是 apple。", skit("🍎🎤", "苹果老师：同学们，跟我念——啊…剖！", "🐻💥", "小熊张嘴“啊——”，苹果“剖”地砸中头！", "🍎😆", "合起来 apple 苹果，笑到肚子疼～")),
        new Word("banana", "/bəˈnɑːnə/", "香蕉", "🍌", "food", "The banana is yellow.", "这根香蕉是黄色的。",
            "剥开香蕉：啵—那—那！banana。", skit("🍌🔊", "香蕉唱歌：啵～那～那～", "🐵😂", "小猴跟着扭：啵那那，屁股扭成麻花！", "🍌✅", "banana 香蕉，黄澄澄记心里～")),
        new Word("bread", "/bred/", "面包", "🍞", "food", "I like bread for breakfast.", "我早餐喜欢吃面包。",
            "“布瑞德”烤得香喷喷，掰开就冒热气。", skit("🍞🕺", "面包君跳舞：布—瑞—德！", "🧈😜", "黄油扑上来：我也要“布”一边！", "🍞🥪", "bread 面包，早饭好搭档～")),
        new Word("milk", "/mɪlk/", "牛奶", "🥛", "food", "Drink a glass of milk.", "喝一杯牛奶。",
            "“谬克”——哞～的一声，牛奶来啦。", skit("🐄🎵", "奶牛开演唱会：哞——克！", "🥛🤣", "牛奶杯跟着打节拍：谬克谬克～", "🥛👍", "milk 牛奶，咕咚咕咚喝光光～")),

        new Word("cat", "/kæt/", "猫", "🐱", "animal", "The cat is sleeping.", "猫咪正在睡觉。",
            "“开特”——猫咪一开一合地踩奶。", skit("🐱🎩", "猫先生戴礼帽：开—特！", "🐭😹", "小老鼠学猫叫：开特（跑）！", "🐱😻", "cat 小猫，喵呜～")),
        new Word("dog", "/dɒɡ/", "狗", "🐶", "animal", "My dog can run fast.", "我的狗跑得很快。",
            "“道格”——狗狗一“道”光就冲出去。", skit("🐶🎤", "小狗唱歌：道—格！汪！", "🦴💨", "骨头一扔，“道”地一下全不见！", "🐶🎉", "dog 小狗，摇尾巴欢迎你～")),
        new Word("elephant", "/ˈelɪfənt/", "大象", "🐘", "animal", "The elephant is very big.", "这头大象非常大。",
            "“艾里芬特”——鼻子一甩，大象登场。", skit("🐘🎺", "大象吹号：艾里—芬特！", "🐜😵", "小蚂蚁被鼻子吹飞：太大啦！", "🐘💃", "elephant 大象，蹦跶蹦跶～")),
        new Word("monkey", "/ˈmʌŋki/", "猴子", "🐵", "animal", "The monkey is climbing.", "猴子正在爬树。",
            "“芒可”——猴子啃芒果，忙得不可开交。", skit("🐒🥭", "猴子抱着芒果：芒—可！", "🍌🌀", "香蕉皮一滑，猴子转出 Spin！", "🐵😜", "monkey 猴子，机灵鬼～")),

        new Word("book", "/bʊk/", "书", "📖", "school", "Open your book, please.", "请打开你的书。",
            "“布克”——把书“布”在桌上“克”住知识。", skit("📖🗣️", "书本开口：布—克！快翻开我！", "✏️😴", "铅笔听困了，书“啪”地盖住它！", "📚🙌", "book 书，越读越厚～")),
        new Word("pencil", "/ˈpensl/", "铅笔", "✏️", "school", "I have a new pencil.", "我有一支新铅笔。",
            "“喷手”——一写就喷出字来。", skit("✏️🎨", "铅笔喷彩：喷—手！", "📄😲", "白纸被画满：别喷啦！", "✏️✍️", "pencil 铅笔，沙沙沙～")),
        new Word("ruler", "/ˈruːlə/", "尺子", "📏", "school", "Use a ruler to draw a line.", "用尺子画一条线。",
            "“入勒”——把直线“入”进本子里。", skit("📏🎖️", "尺子将军：入—勒！列队！", "📐😆", "歪线吓跑：我也要直！", "📏✨", "ruler 尺子，直直的～")),
        new Word("schoolbag", "/ˈskuːlbæɡ/", "书包", "🎒", "school", "My schoolbag is heavy.", "我的书包很重。",
            "“斯库包”——“死沉”的书包天天背。", skit("🎒😮‍💨", "书包喘气：斯—库—包，好重！", "📚🍱", "课本和饭盒里面打架！", "🎒🎒", "schoolbag 书包，背起就跑～")),

        new Word("run", "/rʌn/", "跑", "🏃", "action", "I run in the park.", "我在公园跑步。",
            "“软”——跑太快腿发软。", skit("🏃💨", "飞毛腿：软！一下没影了！", "🐢😵", "乌龟：等等我！", "🏃🥇", "run 跑，冲呀～")),
        new Word("jump", "/dʒʌmp/", "跳", "🦘", "action", "The rabbit can jump high.", "兔子能跳得很高。",
            "“占普”——一“占”地就“扑”上去。", skit("🐰🎯", "兔子起跳：占—普！", "🦘😲", "袋鼠：这我也会！", "🐰🌟", "jump 跳，蹦得高～")),
        new Word("swim", "/swɪm/", "游泳", "🏊", "action", "We swim in summer.", "我们夏天游泳。",
            "“斯威姆”——“水味”扑面而来。", skit("🏊🌊", "小鸭下水：斯—威—姆！", "🐟🤽", "鱼儿教练：姿势不错！", "🏊💦", "swim 游泳，扑通扑通～")),
        new Word("sing", "/sɪŋ/", "唱歌", "🎤", "action", "She can sing well.", "她唱歌很好听。",
            "“星”——唱得像小星星一样闪。", skit("🎤🌟", "小夜莺开唱：星——！", "🎶🙉", "树木听得摇起来！", "🎤🎵", "sing 唱歌，啦啦啦～")),

        new Word("happy", "/ˈhæpi/", "开心的", "😄", "feel", "I am happy today.", "我今天很开心。",
            "“哈皮”——笑出“哈”声，皮都笑皱了。", skit("😄🎈", "开心果：哈—皮！哈—皮！", "🤡🎪", "小丑摔跤，大家更“哈皮”！", "😄💛", "happy 开心，笑一笑～")),
        new Word("sad", "/sæd/", "伤心的", "😢", "feel", "Don't be sad.", "别难过。",
            "“塞的”——心里塞了一团棉花。", skit("😢🧸", "小熊丢了糖：塞—的……", "☔🐌", "蜗牛递纸巾：别哭啦～", "😊🌈", "sad 伤心，一会儿就晴～")),
        new Word("angry", "/ˈæŋɡri/", "生气的", "😠", "feel", "He is angry.", "他生气了。",
            "“安哥瑞”——“嗯哥”气得直跺脚。", skit("😠💢", "气球鼓鼓：安—哥—瑞！", "🦔😤", "刺猬：别惹我！", "😌🍃", "angry 生气，深呼吸就好～")),
        new Word("tired", "/ˈtaɪəd/", "疲倦的", "😴", "feel", "I am tired after running.", "跑步后我很累。",
            "“太额的”——累到“太”想躺“额”头上。", skit("😴🛏️", "小考拉：太—额—的，困！", "🐌💤", "蜗牛都睡得打呼噜！", "😪🌙", "tired 累了，晚安～")),

        new Word("sun", "/sʌn/", "太阳", "☀️", "nature", "The sun is bright.", "太阳很明亮。",
            "“桑”——晒得暖洋洋。", skit("☀️🕶️", "太阳戴墨镜：桑！好闪！", "🌻😎", "向日葵追着它跑～", "☀️🌞", "sun 太阳，暖烘烘～")),
        new Word("rain", "/reɪn/", "雨", "🌧️", "nature", "It is raining now.", "现在正在下雨。",
            "“瑞恩”——雨点“入”恩地落下来。", skit("🌧️☔", "小雨点跳舞：瑞—恩！", "🐸🛁", "青蛙舒服得泡澡～", "🌈😄", "rain 雨，雨后有彩虹～")),
        new Word("tree", "/triː/", "树", "🌳", "nature", "There is a tree near my house.", "我家附近有一棵树。",
            "“吹”——风吹得树叶沙沙响。", skit("🌳💨", "大树唱歌：吹——！", "🐦🎵", "小鸟在枝头伴奏～", "🌳🍃", "tree 大树，绿油油～")),
        new Word("flower", "/ˈflaʊə/", "花", "🌸", "nature", "The flower is beautiful.", "这朵花很漂亮。",
            "“弗劳儿”——花瓣“弗”地展开。", skit("🌸💃", "花朵转圈：弗—劳—儿！", "🐝🍯", "蜜蜂赶来采蜜～", "🌸💐", "flower 花，香香的～"))
    };

    public static final GrammarQ[] GRAMMAR = {
        new GrammarQ("He ___ to school every day.", new String[]{"go", "goes", "going"}, 1, "一般现在时，第三人称单数动词加 -es。"),
        new GrammarQ("Look! The cat ___ on the sofa.", new String[]{"sleep", "sleeps", "is sleeping"}, 2, "Look! 提示现在进行时：am/is/are + doing。"),
        new GrammarQ("There ___ some milk in the cup.", new String[]{"is", "are", "have"}, 0, "milk 是不可数名词，用 there is。"),
        new GrammarQ("My ruler is ___ than yours.", new String[]{"long", "longer", "longest"}, 1, "两者比较用比较级 longer。"),
        new GrammarQ("___ you swim?  — Yes, I can.", new String[]{"Do", "Can", "Are"}, 1, "回答用了 can，问句也用 Can 开头。"),
        new GrammarQ("The book is ___ the desk.", new String[]{"in", "on", "at"}, 1, "“在桌子上”用 on the desk。"),
        new GrammarQ("She ___ TV now.", new String[]{"watch", "watches", "is watching"}, 2, "now 是现在进行时的标志词。"),
        new GrammarQ("I ___ a student.", new String[]{"am", "is", "are"}, 0, "I 后面用 am。"),
        new GrammarQ("There ___ two apples on the table.", new String[]{"is", "are", "be"}, 1, "two apples 是复数，用 there are。"),
        new GrammarQ("This is ___ orange.", new String[]{"a", "an", "/"}, 1, "orange 以元音音素开头，用 an。"),
        new GrammarQ("They ___ football after school.", new String[]{"play", "plays", "playing"}, 0, "They 是复数，动词用原形 play。"),
        new GrammarQ("___ is your pencil?  — It's on the desk.", new String[]{"What", "Where", "Who"}, 1, "回答是地点，问句用 Where。")
    };
}
