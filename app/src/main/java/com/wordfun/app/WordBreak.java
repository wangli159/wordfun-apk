package com.wordfun.app;

import java.util.ArrayList;
import java.util.List;

/**
 * 拆词记忆法。
 *
 * 长单词难记，是因为它被当成一串没有意义的字母。但只要拆成
 * 「前缀 + 词干 + 后缀」，每个零件都有固定含义，记忆量立刻从 N 个字母降到 2~3 块。
 *
 * 例：
 *   unhappy    = un（不）+ happy（快乐）           → 不开心
 *   teacher    = teach（教）+ er（…的人）           → 老师
 *   carefully  = care（关心）+ ful（充满）+ ly（地） → 小心地
 *   weekend    = week（周）+ end（结束）            → 周末
 *   computer   = comput + er                       （拆不出词缀就按字母分块）
 */
public final class WordBreak {

    /** 一个零件：文字 + 中文提示（提示为空表示只是分段，没有含义）。 */
    public static final class Part {
        public final String text;
        public final String note;

        Part(String text, String note) {
            this.text = text;
            this.note = note;
        }
    }

    /* 常见复合词：两个完整的词拼在一起，最好记。 {整词, 前半, 前半释义, 后半, 后半释义} */
    private static final String[][] COMPOUND = {
        {"weekend", "week", "周", "end", "结束"},
        {"weekday", "week", "周", "day", "天"},
        {"homework", "home", "家", "work", "工作"},
        {"housework", "house", "房子", "work", "工作"},
        {"classroom", "class", "班级", "room", "房间"},
        {"bedroom", "bed", "床", "room", "房间"},
        {"bathroom", "bath", "洗澡", "room", "房间"},
        {"schoolbag", "school", "学校", "bag", "包"},
        {"birthday", "birth", "出生", "day", "日子"},
        {"birthplace", "birth", "出生", "place", "地方"},
        {"playground", "play", "玩", "ground", "地面"},
        {"afternoon", "after", "之后", "noon", "中午"},
        {"breakfast", "break", "打破", "fast", "禁食"},
        {"basketball", "basket", "篮子", "ball", "球"},
        {"football", "foot", "脚", "ball", "球"},
        {"volleyball", "volley", "凌空击", "ball", "球"},
        {"baseball", "base", "基地", "ball", "球"},
        {"notebook", "note", "笔记", "book", "书"},
        {"newspaper", "news", "新闻", "paper", "纸"},
        {"sunflower", "sun", "太阳", "flower", "花"},
        {"rainbow", "rain", "雨", "bow", "弧形"},
        {"snowman", "snow", "雪", "man", "人"},
        {"watermelon", "water", "水", "melon", "瓜"},
        {"grandfather", "grand", "隔一代", "father", "父亲"},
        {"grandmother", "grand", "隔一代", "mother", "母亲"},
        {"grandparent", "grand", "隔一代", "parent", "父母"},
        {"sometimes", "some", "一些", "times", "次"},
        {"something", "some", "一些", "thing", "东西"},
        {"someone", "some", "一些", "one", "人"},
        {"everything", "every", "每一个", "thing", "东西"},
        {"everybody", "every", "每一个", "body", "人"},
        {"everyone", "every", "每一个", "one", "人"},
        {"nobody", "no", "没有", "body", "人"},
        {"outside", "out", "外面", "side", "边"},
        {"inside", "in", "里面", "side", "边"},
        {"beside", "be", "在", "side", "边"},
        {"upstairs", "up", "上", "stairs", "楼梯"},
        {"downstairs", "down", "下", "stairs", "楼梯"},
        {"policeman", "police", "警察", "man", "人"},
        {"postman", "post", "邮", "man", "人"},
        {"fireman", "fire", "火", "man", "人"},
        {"supermarket", "super", "超级", "market", "市场"},
        {"headache", "head", "头", "ache", "疼"},
        {"toothache", "tooth", "牙", "ache", "疼"},
        {"stomachache", "stomach", "胃", "ache", "疼"},
        {"storybook", "story", "故事", "book", "书"},
        {"textbook", "text", "课文", "book", "书"},
        {"blackboard", "black", "黑", "board", "板"},
        {"underground", "under", "下面", "ground", "地面"}
    };

    /* 前缀：按长度从长到短，保证最长匹配优先 */
    private static final String[][] PREFIX = {
        {"under", "不足、在下"}, {"super", "超级"}, {"trans", "跨越"},
        {"micro", "微小"}, {"multi", "多"}, {"semi", "一半"}, {"anti", "反对"},
        {"auto", "自己、自动"}, {"over", "过度、在上"}, {"post", "之后"}, {"fore", "前"},
        {"non", "不、非"}, {"mis", "错误地"}, {"pre", "在…之前"}, {"dis", "不、分开"},
        {"sub", "在下面"}, {"tele", "远"}, {"mid", "中间"}, {"tri", "三"},
        {"uni", "单一"}, {"out", "超出、向外"}, {"co", "共同"}, {"de", "向下、去除"},
        {"ex", "向外、以前"}, {"en", "使…"}, {"re", "再一次、回"}, {"un", "不、相反"},
        {"in", "不、进入"}, {"im", "不"}, {"bi", "两个"}
    };

    /* 后缀：同样最长优先 */
    private static final String[][] SUFFIX = {
        {"ization", "…化（名词）"}, {"ation", "…的行为（名词）"}, {"ness", "…的性质"},
        {"ment", "…的行为、结果"}, {"tion", "…的行为（名词）"}, {"sion", "…的行为（名词）"},
        {"able", "可以…的"}, {"ible", "可以…的"}, {"less", "没有…的"},
        {"ship", "…的身份、状态"}, {"hood", "…的时期、身份"}, {"ward", "朝…方向"},
        {"wise", "在…方面"}, {"ful", "充满…的"}, {"ous", "多…的"}, {"ive", "…的"},
        {"ity", "…性（名词）"}, {"ist", "…的人"}, {"ism", "…主义"},
        {"ish", "略…的、像…的"}, {"est", "最…（最高级）"}, {"ing", "正在…（进行）"},
        {"ed", "…的、已经（过去）"}, {"ly", "…地（副词）"},
        {"er", "…的人 / 更…"}, {"or", "…的人"}, {"al", "…的"}, {"ic", "…的"},
        {"en", "使…变得"}, {"es", "复数 / 第三人称"}, {"s", "复数 / 第三人称"}
    };

    /* 高频词干释义（拆出来的中间部分如果在表里，就给出意思） */
    private static final String[][] STEM = {
        {"happy", "快乐"}, {"teach", "教"}, {"care", "关心"}, {"help", "帮助"},
        {"use", "使用"}, {"hope", "希望"}, {"play", "玩"}, {"work", "工作"},
        {"read", "读"}, {"write", "写"}, {"sing", "唱"}, {"dance", "跳舞"},
        {"friend", "朋友"}, {"child", "孩子"}, {"sun", "太阳"}, {"rain", "雨"},
        {"snow", "雪"}, {"wind", "风"}, {"book", "书"}, {"hand", "手"},
        {"day", "天"}, {"night", "夜晚"}, {"light", "光"}, {"dark", "黑暗"},
        {"warm", "温暖"}, {"cold", "冷"}, {"quick", "快"}, {"slow", "慢"},
        {"loud", "响"}, {"quiet", "安静"}, {"beauty", "美"}, {"color", "颜色"},
        {"colour", "颜色"}, {"music", "音乐"}, {"art", "艺术"}, {"farm", "农场"},
        {"home", "家"}, {"school", "学校"}, {"class", "班级"}, {"learn", "学习"},
        {"drive", "驾驶"}, {"swim", "游泳"}, {"run", "跑"}, {"jump", "跳"},
        {"eat", "吃"}, {"drink", "喝"}, {"sleep", "睡觉"}, {"talk", "交谈"},
        {"walk", "走"}, {"look", "看"}, {"watch", "观看"}, {"see", "看见"},
        {"hear", "听见"}, {"listen", "听"}, {"speak", "说"}, {"tell", "讲述"},
        {"know", "知道"}, {"think", "思考"}, {"love", "爱"}, {"like", "喜欢"},
        {"want", "想要"}, {"need", "需要"}, {"give", "给"}, {"take", "拿"},
        {"make", "制作"}, {"build", "建造"}, {"break", "打破"}, {"fix", "修理"},
        {"clean", "清洁"}, {"wash", "洗"}, {"cook", "烹饪"}, {"grow", "生长"},
        {"plant", "种植"}, {"move", "移动"}, {"stop", "停止"}, {"start", "开始"},
        {"open", "打开"}, {"close", "关闭"}, {"push", "推"}, {"pull", "拉"},
        {"count", "数"}, {"number", "数字"}, {"time", "时间"}, {"year", "年"},
        {"month", "月"}, {"week", "周"}, {"hour", "小时"}, {"minute", "分钟"},
        {"danger", "危险"}, {"power", "力量"}, {"wonder", "惊奇"}, {"thank", "感谢"},
        {"end", "结束"}, {"kind", "善良"}, {"real", "真实"}, {"sure", "确定"},
        {"true", "真的"}, {"large", "大"}, {"strong", "强壮"}, {"weak", "弱"},
        {"safe", "安全"}, {"health", "健康"}, {"nature", "自然"}, {"science", "科学"},
        {"study", "学习"}, {"mind", "心智"}, {"life", "生命"}, {"earth", "地球"},
        {"world", "世界"}, {"peace", "和平"}, {"joy", "欢乐"}, {"luck", "运气"},
        {"pain", "疼痛"}, {"turn", "转"}, {"port", "搬运、港口"}, {"form", "形状"},
        {"sign", "记号"}, {"press", "压"}, {"cover", "覆盖"}, {"point", "点"},
        {"board", "板"}, {"phone", "声音"}, {"photo", "光"}, {"graph", "写、画"},
        {"box", "盒子"}, {"room", "房间"}, {"place", "地方"}, {"ground", "地面"},
        {"ache", "疼"}, {"ball", "球"}, {"side", "边"}, {"thing", "东西"}
    };

    private WordBreak() {}

    /* ------------------------------------------------------------------ */

    /** 拆词结果：2~3 个零件，按正确顺序。 */
    public static List<Part> parts(String word) {
        List<Part> out = new ArrayList<>();
        String w = word == null ? "" : word.trim().toLowerCase();
        if (w.isEmpty()) return out;
        if (!w.matches("[a-z]+")) return chunk(w);        // 含空格、撇号、连字符：直接分块

        // 整词本身就是认识的词（如 danger、number），不要再硬拆出假后缀
        if (!stemNote(w).isEmpty()) return chunk(w);

        // 0) 复合词命中，最直观
        for (String[] c : COMPOUND) {
            if (c[0].equals(w)) {
                out.add(new Part(c[1], c[2]));
                out.add(new Part(c[3], c[4]));
                return out;
            }
        }

        // 1) 前缀
        String pre = null, preNote = null;
        for (String[] p : PREFIX) {
            int restLen = w.length() - p[0].length();
            if (!w.startsWith(p[0]) || restLen < 4) continue;
            // 两字母前缀最容易误伤（computer→co+mputer），要求词干是认识的词
            if (p[0].length() <= 2 && stemNote(w.substring(p[0].length())).isEmpty()) continue;
            pre = p[0];
            preNote = p[1];
            break;
        }
        String rest = pre == null ? w : w.substring(pre.length());

        // 2) 后缀，最多两层；第二层只在第一层很短（ly / er / s…）时才允许，避免过度拆分
        List<String> sufList = new ArrayList<>();
        List<String> sufNote = new ArrayList<>();
        int lastLen = 99;
        for (int round = 0; round < 2; round++) {
            if (round == 1 && lastLen > 2) break;
            boolean hit = false;
            for (String[] s : SUFFIX) {
                if (round == 1 && s[0].length() < 3) continue;
                if (rest.endsWith(s[0]) && rest.length() - s[0].length() >= 3) {
                    rest = rest.substring(0, rest.length() - s[0].length());
                    sufList.add(0, s[0]);
                    sufNote.add(0, s[1]);
                    lastLen = s[0].length();
                    hit = true;
                    break;
                }
            }
            if (!hit) break;
        }

        // 拆不出任何词缀 → 按字母分块（分块记忆本身也是有效的记忆方法）
        if (pre == null && sufList.isEmpty()) return chunk(w);
        // 拆得太碎也退回分块
        if (rest.length() < 3) return chunk(w);

        out.clear();
        if (pre != null) out.add(new Part(pre, preNote));
        out.add(new Part(rest, stemNote(rest)));
        for (int i = 0; i < sufList.size(); i++) {
            out.add(new Part(sufList.get(i), sufNote.get(i)));
        }
        return out;
    }

    /** 拼回去的算式文本，如 `un + happy = unhappy`。 */
    public static String formula(String word) {
        List<Part> ps = parts(word);
        if (ps.size() < 2) return word;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ps.size(); i++) {
            if (i > 0) sb.append(" + ");
            sb.append(ps.get(i).text);
        }
        return sb.append(" = ").append(word).toString();
    }

    /** 各零件的中文提示，如 `un（不、相反）  happy（快乐）`。 */
    public static String notes(String word) {
        List<Part> ps = parts(word);
        StringBuilder sb = new StringBuilder();
        for (Part p : ps) {
            if (p.note == null || p.note.isEmpty()) continue;
            if (sb.length() > 0) sb.append("   ");
            sb.append(p.text).append("（").append(p.note).append("）");
        }
        return sb.toString();
    }

    /** 这个词是否真的拆得出含义（复合词或词缀），否则只是按字母分组。 */
    public static boolean hasAffix(String word) {
        for (Part p : parts(word)) {
            if (p.note != null && !p.note.isEmpty()) return true;
        }
        return false;
    }

    /** 按字母分块，尽量平均，不出现孤零零的单字母。 */
    private static List<Part> chunk(String w) {
        List<Part> out = new ArrayList<>();
        int n = w.length();
        if (n == 0) return out;
        int k = Math.max(1, (n + 2) / 3);
        int base = n / k, extra = n % k;
        int pos = 0;
        for (int i = 0; i < k && pos < n; i++) {
            int len = base + (i < extra ? 1 : 0);
            if (len <= 0) len = 1;
            int endIdx = Math.min(n, pos + len);
            out.add(new Part(w.substring(pos, endIdx), ""));
            pos = endIdx;
        }
        return out;
    }

    private static String stemNote(String stem) {
        for (String[] s : STEM) {
            if (s[0].equals(stem)) return s[1];
        }
        return "";
    }
}
