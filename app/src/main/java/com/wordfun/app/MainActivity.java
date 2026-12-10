package com.wordfun.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** 主界面：教材词库 / 小剧场 / 游戏入口 / 导入 / 我的。原生实现，适配手机和平板。 */
public class MainActivity extends Activity {

    private static final int INK = 0xFF2F2A41, MUTED = 0xFF8B879C;
    private static final int CORAL = 0xFFFF6B6B, PAPER = 0xFFFFF9F2, WHITE = 0xFFFFFFFF;

    private LinearLayout content, nav;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable skitTick;
    private boolean playing = false;
    private int scene = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(PAPER);
        ScrollView scroll = new ScrollView(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, pad()), Ui.dp(this, 8), Ui.dp(this, pad()), Ui.dp(this, 90));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(scroll);
        nav = buildNav();
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 62));
        np.gravity = Gravity.BOTTOM;
        root.addView(nav, np);
        setContentView(root);

        Speaker.get(this).setAccent(AppStore.accent(this));
        WordRepo.get(this);
        showHome();
    }

    private int pad() { return isTablet() ? 26 : 16; }
    private boolean isTablet() {
        return getResources().getConfiguration().screenWidthDp >= 600;
    }
    private int columns() { return isTablet() ? 4 : 2; }

    private void applyVoice() {
        Speaker.get(this).setAccent(AppStore.accent(this));
    }

    private void say(String text) {
        Speaker.get(this).say(text);
    }

    private LinearLayout buildNav() {
        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(WHITE);
        bar.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        String[] labels = {"🏠\n首页", "📚\n词库", "🎮\n玩游戏", "🎬\n小剧场", "👤\n我的"};
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            TextView t = Ui.text(this, labels[i], 11, MUTED);
            t.setLines(2);
            t.setOnClickListener(v -> go(which));
            bar.addView(t, Ui.lp(0, Ui.dp(this, 50), 1));
        }
        return bar;
    }

    private void markNav(int active) {
        for (int i = 0; i < nav.getChildCount(); i++) {
            TextView t = (TextView) nav.getChildAt(i);
            t.setTextColor(i == active ? CORAL : MUTED);
            t.setTypeface(null, i == active ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void go(int which) {
        stopSkit();
        switch (which) {
            case 0: showHome(); break;
            case 1: showLibrary(); break;
            case 2: showGames(); break;
            case 3: showTheater(); break;
            case 4: showProfile(); break;
        }
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    /** 当前训练词库的中文名，带词数，让用户一眼看出「导入的词已经在用」。 */
    private String sourceLabel(String s) {
        if (s == null) return "全部词库";
        switch (s) {
            case "custom":
                return "我的导入词（" + WordRepo.get(this).custom().size() + " 个）";
            case "builtin": return "趣味内置词";
            case "all": return "全部教材词";
            case "jingtong":
            case "primary": return "小学 人教精通版（8 册）";
            case "junior": return "初中新目标";
            case "senior": return "高中 2019";
            case "toefl": return "托福核心词汇";
            default:
                for (WordRepo.Book b : WordRepo.get(this).books())
                    if (b.id.equals(s)) return b.title;
                return "教材词库";
        }
    }

    private void screen(View v, int nav) {
        content.removeAllViews();
        content.addView(v);
        markNav(nav);
    }

    private LinearLayout card(int bg) {
        LinearLayout l = Ui.col(this);
        Ui.round(l, bg, 18);
        l.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, 10);
        l.setLayoutParams(p);
        return l;
    }

    private LinearLayout section(String s, View.OnClickListener more) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        TextView t = Ui.text(this, s, 16, INK);
        t.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        t.setTypeface(null, Typeface.BOLD);
        r.addView(t, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (more != null) {
            TextView m = Ui.text(this, "全部 ›", 12, CORAL);
            m.setOnClickListener(more);
            r.addView(m, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        }
        return r;
    }

    private TextView back(String label, View.OnClickListener l) {
        TextView b = Ui.text(this, label, 14, INK);
        b.setGravity(Gravity.LEFT);
        b.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        Ui.round(b, WHITE, 12);
        b.setOnClickListener(l);
        return b;
    }

    /* ---------------- 首页 ---------------- */
    private void showHome() {
        LinearLayout page = Ui.col(this);
        LinearLayout hero = card(CORAL);
        TextView h = Ui.text(this, "快乐学，玩着就记住啦！", isTablet() ? 26 : 22, WHITE);
        h.setGravity(Gravity.LEFT); h.setTypeface(null, Typeface.BOLD);
        hero.addView(h);
        TextView sub = Ui.text(this, "教材 + 托福 1 万词 · 14 款小游戏 · 内置离线发音", 12, WHITE);
        sub.setGravity(Gravity.LEFT);
        hero.addView(sub);
        Button start = Ui.button(this, "开始背单词 →", WHITE, CORAL, 14);
        start.setOnClickListener(v -> showLibrary());
        hero.addView(start);
        hero.addView(Ui.text(this, "🐻 🍎 🐸 ✨", 32, WHITE));
        page.addView(hero);
        screen(page, 0);

        LinearLayout lesson = card(0xFFF0E9FF);
        LinearLayout lr = Ui.row(this);
        lr.addView(Ui.text(this, "📖", 30, INK), Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44), 0));
        LinearLayout lm = Ui.col(this);
        TextView lt = Ui.text(this, "课本精讲 · 课文 + 考点", 15, INK);
        lt.setGravity(Gravity.LEFT);
        lt.setTypeface(null, Typeface.BOLD);
        TextView ls = Ui.text(this, "精通版 8 册 45 个单元逐句带读，中小学 26 个考点专题", 11, MUTED);
        ls.setGravity(Gravity.LEFT);
        lm.addView(lt); lm.addView(ls);
        lr.addView(lm, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        lr.addView(Ui.text(this, "›", 20, CORAL), Ui.lp(Ui.dp(this, 20),
                ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        lesson.addView(lr);
        lesson.setOnClickListener(v -> startActivity(new Intent(this, LessonActivity.class)));
        content.addView(lesson);

        LinearLayout find = card(0xFFFFF6E0);
        LinearLayout fr = Ui.row(this);
        fr.addView(Ui.text(this, "🔍", 30, INK), Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44), 0));
        LinearLayout fm = Ui.col(this);
        TextView ft = Ui.text(this, "单词查询 · 不会就读一下", 15, INK);
        ft.setGravity(Gravity.LEFT);
        ft.setTypeface(null, Typeface.BOLD);
        TextView fs = Ui.text(this, "读音 · 音标 · 意思 · 例句 · 拆词，输入就能查", 11, MUTED);
        fs.setGravity(Gravity.LEFT);
        fm.addView(ft); fm.addView(fs);
        fr.addView(fm, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        fr.addView(Ui.text(this, "›", 20, MUTED), Ui.lp(Ui.dp(this, 20),
                ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        find.addView(fr);
        find.setOnClickListener(v -> startActivity(new Intent(this, QueryActivity.class)));
        content.addView(find);

        content.addView(section("🎯 针对性训练（我的词汇 + 句子）",
                v -> startActivity(new Intent(this, TrainActivity.class))));
        content.addView(targetGrid());
        LinearLayout trCard = card(0xFFF0E9FF);
        trCard.addView(Ui.text(this, "🎯 上传 / 设置训练内容", 14, INK));
        trCard.addView(Ui.text(this, "单独入口：自定义训练词汇和训练句子，设置一次全局通用", 11, MUTED));
        trCard.setOnClickListener(v -> startActivity(new Intent(this, TrainActivity.class)));
        content.addView(trCard);
        content.addView(section("🎮 玩游戏记单词", v -> showGames()));
        content.addView(gameGrid());
        content.addView(section("🎬 搞笑单词小剧场", v -> showTheater()));
        LinearLayout banner = card(WHITE);
        banner.addView(Ui.text(this, "🎬 跟着小演员，笑出单词读音", 14, INK));
        banner.addView(Ui.text(this, "按单元挑一段：比如三年级上 Unit 1~3 连着演", 11, MUTED));
        banner.setOnClickListener(v -> showTheater());
        content.addView(banner);

        content.addView(section("🧠 单词记忆方法", v -> showTrick()));
        LinearLayout memo = card(0xFFFFF6E0);
        memo.addView(Ui.text(this, "✂️ 拆词记忆法：把长单词拆成有意义的零件", 14, INK));
        memo.addView(Ui.text(this,
                "unhappy = un（不）+ happy（快乐）    teacher = teach（教）+ er（…的人）", 11, MUTED));
        memo.addView(Ui.text(this, "点这里看四种记忆法，还有「拆词小工匠」小游戏", 11, MUTED));
        memo.setOnClickListener(v -> showTrick());
        content.addView(memo);

        content.addView(section("📥 我的单词", v -> startActivity(new Intent(this, ImportActivity.class))));
        LinearLayout imp = card(0xFFE4F9F7);
        imp.addView(Ui.text(this, "📷 拍照导入 / 从教材挑选", 14, INK));
        imp.addView(Ui.text(this, "自定义词库可直接用于小游戏训练", 11, MUTED));
        imp.setOnClickListener(v -> startActivity(new Intent(this, ImportActivity.class)));
        content.addView(imp);
    }

    /* ---------------- 单词记忆方法 ---------------- */
    private void showTrick() {
        LinearLayout page = Ui.col(this);

        LinearLayout head = card(0xFFF0E9FF);
        TextView ht = Ui.text(this, "🧠 四种记忆法，挑一个顺手的", isTablet() ? 22 : 19, INK);
        ht.setTypeface(null, Typeface.BOLD);
        head.addView(ht);
        head.addView(Ui.text(this,
                "人的短时记忆一次只能装 3~4 块东西。所以「把块数变少」比「多念二十遍」管用得多。",
                12, MUTED));
        page.addView(head);

        LinearLayout a = card(WHITE);
        a.addView(Ui.text(this, "① ✂️ 拆词法 —— 长单词首选", 15, INK));
        a.addView(Ui.text(this,
                "unhappy    =  un（不）+ happy（快乐）\n"
                + "teacher    =  teach（教）+ er（…的人）\n"
                + "carefully  =  care（关心）+ ful（充满）+ ly（地）\n"
                + "weekend    =  week（周）+ end（结束）", 13, INK));
        a.addView(Ui.text(this,
                "为什么有效：你会念 unhappy，但常常拼错。拆成「不 + 快乐」两块后，"
                + "要记的不是 7 个字母，而是 2 个认识的东西。", 11, MUTED));
        Button g1 = Ui.button(this, "试试「拆词小工匠」→", CORAL, WHITE, 14);
        g1.setOnClickListener(v -> startGame("split"));
        a.addView(g1);
        page.addView(a);

        LinearLayout b = card(0xFFE4F9F7);
        b.addView(Ui.text(this, "② 🧩 分块法 —— 拆不出零件时用", 15, INK));
        b.addView(Ui.text(this,
                "ele | phant      com | put | er      um | brel | la", 15, INK));
        b.addView(Ui.text(this,
                "按 3 个字母切一块。8 个字母的词，切成 3 块之后，大脑只记 3 件事。"
                + "拆词小工匠遇到拆不开的词，会自动切成这样的块。", 11, MUTED));
        page.addView(b);

        LinearLayout c = card(0xFFFFF6E0);
        c.addView(Ui.text(this, "③ 🔊 拼读法 —— 先会读，就会写", 15, INK));
        c.addView(Ui.text(this, "/k/ /æ/ /t/  →  c-a-t\n/ʃ/ /iː/ /p/  →  s-h-e-e-p", 15, INK));
        c.addView(Ui.text(this,
                "英语是拼音文字，会读基本就会拼。所以每次答对都要跟着读一遍——"
                + "这也是游戏里不断播放标准发音的原因。", 11, MUTED));
        page.addView(c);

        LinearLayout d = card(0xFFF2EDFF);
        d.addView(Ui.text(this, "④ 🎬 画面法 —— 越荒诞越难忘", 15, INK));
        d.addView(Ui.text(this,
                "banana：剥开香蕉「啵—那—那」；大象鼻子把蚂蚁吹飞。\n"
                + "给单词配一个夸张画面，回忆时画面会把她带回来。", 13, INK));
        Button g4 = Ui.button(this, "去看搞笑小剧场 →", 0xFFE4F9F7, INK, 14);
        g4.setOnClickListener(v -> showTheater());
        d.addView(g4);
        page.addView(d);

        LinearLayout e = card(0xFFE4F9F7);
        e.addView(Ui.text(this, "🔍 拿我自己的词现场拆一个", 15, INK));
        TextView out = Ui.text(this, "点下面的按钮，从你当前的词库里随机抽一个词拆给你看。", 13, MUTED);
        e.addView(out);
        Button demo = Ui.button(this, "拆一个看看", 0xFFFFD166, INK, 14);
        demo.setOnClickListener(v -> {
            List<GameWord> ps = WordRepo.get(this).wordsFor(AppStore.trainSource(this));
            if (ps.isEmpty()) ps = WordRepo.get(this).builtin();
            GameWord pick = null;
            for (GameWord w : ps) {
                if (w.word != null && w.word.length() >= 5
                        && WordBreak.parts(w.word).size() >= 2) { pick = w; break; }
            }
            if (pick == null) { out.setText("这个词库里的词都太短啦，换成教材词库再试。"); return; }
            StringBuilder sb = new StringBuilder();
            sb.append(WordBreak.formula(pick.word)).append("\n");
            sb.append(WordBreak.notes(pick.word)).append("\n");
            if (pick.meaning != null && !pick.meaning.isEmpty()) {
                String m = pick.meaning;
                sb.append("意思：").append(m.length() > 40 ? m.substring(0, 40) + "…" : m);
            }
            out.setText(sb.toString());
            out.setTextColor(INK);
            say(pick.word);
        });
        e.addView(demo);
        page.addView(e);

        page.addView(section("🎮 去玩一局", v -> showGames()));
        page.addView(gameGrid());

        screen(page, 0);
    }

    private LinearLayout targetGrid() {
        LinearLayout grid = Ui.col(this);
        String[] ids = {"e2c", "c2e", "grammar", "spell"};
        String[] emos = {"🌏", "🈶", "🕵️", "🔤"};
        String[] names = {"英译汉", "汉译英", "英语语法", "英语单词"};
        String[] descs = {"看英文选中文", "看中文选英文", "句子填空闯关", "打乱字母拼写"};
        int[] colors = {0xFF60A5FA, 0xFF34D399, 0xFFFFD166, 0xFFA78BFA};
        for (int i = 0; i < ids.length; i += columns()) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + columns(), ids.length); j++) {
                final String gid = ids[j];
                LinearLayout c = card(tint(colors[j]));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 96), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                c.setLayoutParams(p);
                c.addView(Ui.text(this, emos[j], 25, INK));
                TextView n = Ui.text(this, names[j], 13, INK);
                n.setTypeface(null, Typeface.BOLD);
                c.addView(n);
                c.addView(Ui.text(this, descs[j], 10, MUTED));
                c.setOnClickListener(v -> {
                    if (WordRepo.get(this).custom().isEmpty()
                            && WordRepo.get(this).customSentences().isEmpty()) {
                        toast("先上传训练词汇，练起来更有针对性");
                        startActivity(new Intent(this, TrainActivity.class));
                        return;
                    }
                    AppStore.setTrainSource(this, "custom");
                    startGame(gid);
                });
                row.addView(c);
            }
            grid.addView(row);
        }
        return grid;
    }

    private LinearLayout gameGrid() {
        LinearLayout grid = Ui.col(this);
        List<WordData.GameDef> gs = java.util.Arrays.asList(WordData.GAMES);
        for (int i = 0; i < gs.size(); i += columns()) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + columns(), gs.size()); j++) {
                final WordData.GameDef g = gs.get(j);
                LinearLayout c = card(tint(g.color));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 100), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                c.setLayoutParams(p);
                c.addView(Ui.text(this, g.emoji, 27, INK));
                TextView n = Ui.text(this, g.name, 13, INK);
                n.setTypeface(null, Typeface.BOLD);
                c.addView(n);
                c.addView(Ui.text(this, g.desc, 10, MUTED));
                c.setOnClickListener(v -> startGame(g.id));
                row.addView(c);
            }
            grid.addView(row);
        }
        return grid;
    }

    private int tint(int color) {
        return Color.rgb((Color.red(color) + 255) / 2,
                (Color.green(color) + 255) / 2, (Color.blue(color) + 255) / 2);
    }

    /* ---------------- 词库 ---------------- */
    private void showLibrary() {
        LinearLayout page = Ui.col(this);
        page.addView(Ui.text(this, "📚 教材词库", 19, INK));
        page.addView(Ui.text(this, "共 " + WordRepo.get(this).allTextbook().size()
                + " 个词条 · " + WordRepo.get(this).books().size() + " 册（含托福词汇）", 12, MUTED));
        screen(page, 1);

        LinearLayout goLesson = card(0xFFF0E9FF);
        goLesson.addView(Ui.text(this, "📖 想读课文、看考点？去「课本精讲」", 14, INK));
        goLesson.addView(Ui.text(this, "小学精通版 8 册 45 个单元 + 中学 26 个考点专题", 11, MUTED));
        goLesson.setOnClickListener(v -> startActivity(new Intent(this, LessonActivity.class)));
        content.addView(goLesson);

        String[] stages = {"全部学段", "小学 精通版", "初中 新目标", "高中 2019", "托福 TOEFL"};
        final String[] ids = {"all", "primary", "junior", "senior", "toefl"};
        int span = columns() == 4 ? 4 : 2;
        for (int i = 0; i < stages.length; i += span) {
            LinearLayout r = Ui.row(this);
            for (int j = i; j < Math.min(i + span, stages.length); j++) {
                final String sid = ids[j];
                Button b = Ui.button(this, stages[j], 0xFFF0EAF5, INK, 12);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                b.setOnClickListener(v -> showBooks(sid));
                r.addView(b);
            }
            content.addView(r);
        }
        content.addView(section("📖 全部册次", null));
        showBooks("all", true);
    }

    private void showBooks(String stage) { showBooks(stage, false); }

    private void showBooks(String stage, boolean append) {
        if (!append) {
            LinearLayout page = Ui.col(this);
            LinearLayout head = Ui.row(this);
            head.addView(back("‹ 返回词库", v -> showLibrary()),
                    Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36), 0));
            head.addView(Ui.text(this, "选择册次", 17, INK), Ui.lp(0, Ui.dp(this, 36), 1));
            page.addView(head);
            screen(page, 1);
        }
        for (WordRepo.Book b : WordRepo.get(this).books()) {
            if (!"all".equals(stage) && !stage.equals(b.stage)) continue;
            LinearLayout r = card(WHITE);
            LinearLayout inner = Ui.row(this);
            TextView t = Ui.text(this, b.title + "  ·  " + b.count + " 词", 14, INK);
            t.setGravity(Gravity.LEFT);
            inner.addView(t, Ui.lp(0, Ui.dp(this, 46), 1));
            inner.addView(Ui.text(this, "›", 18, MUTED), Ui.lp(Ui.dp(this, 24), Ui.dp(this, 46), 0));
            final WordRepo.Book bb = b;
            r.setOnClickListener(v -> showUnits(bb));
            r.addView(inner);
            content.addView(r);
        }
    }

    private void showUnits(WordRepo.Book b) {
        LinearLayout page = Ui.col(this);
        LinearLayout head = Ui.row(this);
        head.addView(back("‹ 返回", v -> showLibrary()),
                Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36), 0));
        head.addView(Ui.text(this, b.title, 15, INK), Ui.lp(0, Ui.dp(this, 36), 1));
        page.addView(head);
        screen(page, 1);
        for (final String unit : b.unitTitles) {
            List<GameWord> ws = b.units.get(unit);
            LinearLayout r = card(WHITE);
            LinearLayout inner = Ui.row(this);
            TextView t = Ui.text(this, unit + "  ·  " + (ws == null ? 0 : ws.size()) + " 词", 14, INK);
            t.setGravity(Gravity.LEFT);
            inner.addView(t, Ui.lp(0, Ui.dp(this, 46), 1));
            inner.addView(Ui.text(this, "›", 18, MUTED), Ui.lp(Ui.dp(this, 24), Ui.dp(this, 46), 0));
            r.setOnClickListener(v -> showUnitWords(b, unit, ws));
            r.addView(inner);
            content.addView(r);
        }
    }

    private void showUnitWords(WordRepo.Book b, String unit, List<GameWord> ws) {
        LinearLayout page = Ui.col(this);
        LinearLayout head = Ui.row(this);
        head.addView(back("‹ 返回", v -> showUnits(b)),
                Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36), 0));
        head.addView(Ui.text(this, b.title + " · " + unit, 14, INK), Ui.lp(0, Ui.dp(this, 36), 1));
        page.addView(head);
        screen(page, 1);
        if (ws != null) {
            for (GameWord w : ws) {
                LinearLayout r = card(WHITE);
                LinearLayout inner = Ui.row(this);
                inner.addView(Ui.text(this, w.emoji, 24, INK), Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36), 0));
                LinearLayout mid = Ui.col(this);
                TextView en = Ui.text(this, w.word, 15, INK);
                en.setGravity(Gravity.LEFT); en.setTypeface(null, Typeface.BOLD);
                TextView ph = Ui.text(this, w.phonetic, 10, MUTED);
                ph.setGravity(Gravity.LEFT);
                mid.addView(en); mid.addView(ph);
                inner.addView(mid, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView zh = Ui.text(this, w.meaning, 11, CORAL);
                zh.setMaxLines(1);
                zh.setEllipsize(android.text.TextUtils.TruncateAt.END);
                inner.addView(zh, Ui.lp(Ui.dp(this, isTablet() ? 220 : 110),
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0));
                final GameWord gw = w;
                r.setOnClickListener(v -> showSkit(gw));
                r.addView(inner);
                content.addView(r);
            }
        }
    }

    /* ---------------- 玩游戏（一次导入，全部通用） ---------------- */
    private void showGames() {
        LinearLayout page = Ui.col(this);
        page.addView(Ui.text(this, "🎮 玩游戏记单词", 19, INK));
        page.addView(Ui.text(this, "共 " + WordData.GAMES.length + " 款小玩法", 12, MUTED));
        screen(page, 2);

        String src = AppStore.trainSource(this);
        List<GameWord> pool = WordRepo.get(this).wordsFor(src);
        LinearLayout info = card(0xFFE4F9F7);
        info.addView(Ui.text(this, "训练词库：" + sourceLabel(src), 14, INK));
        info.addView(Ui.text(this, pool.isEmpty()
                ? "还没有词，先点这里导入自己的单词"
                : "共 " + pool.size() + " 个词 · 点这里可切换词库", 11, MUTED));
        info.setOnClickListener(v -> pickSource());
        content.addView(info);

        LinearLayout q = card(0xFFFFF6E0);
        q.addView(Ui.text(this, "🔍 有词不会？点这里查读音和意思", 14, INK));
        q.setOnClickListener(v -> startActivity(new Intent(this, QueryActivity.class)));
        content.addView(q);

        content.addView(section("👇 点一个直接开始", null));
        content.addView(gameGrid());
    }

    /** 切换训练词库；导入的单词默认就是训练词库，一般不需要来这里改。 */
    private void pickSource() {
        String cur = AppStore.trainSource(this);
        String[] names = {"我的导入词", "趣味内置词", "全部教材词", "小学 人教精通版（8 册）",
                "初中新目标", "高中 2019", "托福词汇"};
        final String[] ids = {"custom", "builtin", "all", "jingtong", "junior", "senior", "toefl"};
        int checked = 0;
        for (int i = 0; i < ids.length; i++) if (ids[i].equals(cur)) checked = i;
        new AlertDialog.Builder(this)
                .setTitle("选择训练词库")
                .setMessage("导入的单词会自动成为训练词库，通常不用改这里")
                .setSingleChoiceItems(names, checked, (dlg, which) -> {
                    AppStore.setTrainSource(this, ids[which]);
                    dlg.dismiss();
                    showGames();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void startGame(String id) {
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra("game", id);
        startActivity(i);
    }

    /* ---------------- 小剧场：选册 + 单元范围（像刷短剧一样一个接一个） ---------------- */
    /** 当前在演的训练队列；为空表示单独看一个词。 */
    private List<GameWord> theaterQueue;
    private int theaterAt = 0;
    private Runnable advanceTick;

    private void showTheater() {
        stopSkit();
        theaterQueue = null;
        theaterAt = 0;
        LinearLayout page = Ui.col(this);
        page.addView(Ui.text(this, "🎬 单词小剧场", 19, INK));
        page.addView(Ui.text(this, "挑一个单元或一段范围（比如三年级上 Unit 1~3），"
                + "演完一个自动接下一个，像刷短剧", 12, MUTED));
        screen(page, 3);

        LinearLayout rndCard = card(0xFFFFF6E0);
        rndCard.addView(Ui.text(this, "🎲 随机来一段", 14, INK));
        rndCard.addView(Ui.text(this, "从当前训练词库里抽一个词，立刻开演", 11, MUTED));
        rndCard.setOnClickListener(v -> {
            List<GameWord> tb = WordRepo.get(this).wordsFor(AppStore.trainSource(this));
            if (tb.isEmpty()) tb = WordRepo.get(this).builtin();
            showSkit(tb.get(new java.util.Random().nextInt(tb.size())));
        });
        content.addView(rndCard);

        content.addView(section("📚 按课本单元训练", null));
        for (WordRepo.Book b : WordRepo.get(this).books()) {
            if ("toefl".equals(b.stage)) continue;      // 托福没有课文单元
            LinearLayout r = card(WHITE);
            LinearLayout inner = Ui.row(this);
            TextView t = Ui.text(this, b.title, 14, INK);
            t.setGravity(Gravity.LEFT);
            inner.addView(t, Ui.lp(0, Ui.dp(this, 46), 1));
            inner.addView(Ui.text(this, b.unitTitles.size() + " 单元 ›", 11, MUTED),
                    Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 46), 0));
            final WordRepo.Book bb = b;
            r.setOnClickListener(v -> pickStartUnit(bb));
            r.addView(inner);
            content.addView(r);
        }
    }

    private void pickStartUnit(final WordRepo.Book b) {
        int n = b.unitTitles.size();
        if (n == 0) { toast("这册没有单元数据"); return; }
        String[] items = new String[n];
        for (int i = 0; i < n; i++) {
            List<GameWord> ws = b.units.get(b.unitTitles.get(i));
            items[i] = b.unitTitles.get(i) + "  ·  " + (ws == null ? 0 : ws.size()) + " 词";
        }
        new AlertDialog.Builder(this)
                .setTitle(b.title + " · 从哪个单元开始？")
                .setItems(items, (d, which) -> pickEndUnit(b, which))
                .setNegativeButton("取消", null)
                .show();
    }

    /** 选结束单元：只练这一个，或连着练到后面某个单元。 */
    private void pickEndUnit(final WordRepo.Book b, final int start) {
        int n = b.unitTitles.size();
        List<String> labels = new java.util.ArrayList<>();
        List<Integer> ends = new java.util.ArrayList<>();
        for (int e = start; e < n; e++) {
            int words = 0;
            for (int i = start; i <= e; i++) {
                List<GameWord> ws = b.units.get(b.unitTitles.get(i));
                if (ws != null) words += ws.size();
            }
            labels.add(e == start
                    ? "只练 " + b.unitTitles.get(start) + "（" + words + " 词）"
                    : b.unitTitles.get(start) + " ~ " + b.unitTitles.get(e) + "（" + words + " 词）");
            ends.add(e);
        }
        if (labels.size() <= 1) { startTheater(b, start, ends.get(0)); return; }
        new AlertDialog.Builder(this)
                .setTitle("练到哪个单元结束？")
                .setItems(labels.toArray(new String[0]),
                        (d, which) -> startTheater(b, start, ends.get(which)))
                .setNegativeButton("取消", null)
                .show();
    }

    private void startTheater(WordRepo.Book b, int from, int to) {
        List<GameWord> q = new java.util.ArrayList<>();
        for (int i = from; i <= to; i++) {
            List<GameWord> ws = b.units.get(b.unitTitles.get(i));
            if (ws != null) q.addAll(ws);
        }
        if (q.isEmpty()) { toast("这个范围里没有单词"); return; }
        theaterQueue = q;
        theaterAt = 0;
        toast(b.title + " · " + b.unitTitles.get(from)
                + (to == from ? "" : " ~ " + b.unitTitles.get(to))
                + "，共 " + q.size() + " 个词");
        showSkitPage(q.get(0));
    }

    /* ---------------- 小剧场（动画角色 + 真人发音） ---------------- */
    private void showSkit(GameWord w) {
        theaterQueue = null;
        theaterAt = 0;
        showSkitPage(w);
    }

    private void showSkitPage(GameWord w) {
        stopSkit();
        AppStore.markLearned(this, w.word);
        if (w.skit == null) w.skit = autoSkit(w);
        scene = 0;

        LinearLayout page = Ui.col(this);
        LinearLayout head = Ui.row(this);
        head.addView(back("‹", v -> { if (theaterQueue != null) showTheater(); else showLibrary(); }),
                Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36), 0));
        head.addView(Ui.text(this, "单词小剧场", 18, INK), Ui.lp(0, Ui.dp(this, 36), 1));
        String tail = theaterQueue == null
                ? (w.bookTitle == null ? "" : w.bookTitle)
                : (theaterAt + 1) + "/" + theaterQueue.size();
        head.addView(Ui.text(this, tail, 10, MUTED),
                Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36), 0));
        page.addView(head);
        screen(page, 3);

        // 舞台
        LinearLayout stage = card(0xFF241B3A);
        stage.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout stageTop = Ui.row(this);
        TextView brand = Ui.text(this, "🎬 玩转单词小剧场", 11, 0xFFB9AACF);
        brand.setGravity(Gravity.LEFT);
        stageTop.addView(brand, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final TextView ep = Ui.text(this, "第 1/" + w.skit.length + " 幕", 11, 0xFFB9AACF);
        stageTop.addView(ep, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        stage.addView(stageTop);

        final FrameLayout box = new FrameLayout(this);
        stage.addView(box, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 168)));

        // 背景装饰：撒花、星星
        final TextView deco = Ui.text(this, "✨", 26, 0xFFB9AACF);
        FrameLayout.LayoutParams dp1 = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dp1.gravity = Gravity.TOP | Gravity.END;
        dp1.topMargin = Ui.dp(this, 8);
        dp1.rightMargin = Ui.dp(this, 12);
        box.addView(deco, dp1);

        final TextView actor = Ui.text(this, w.emoji == null ? "📚" : firstEmoji(w.emoji), 88, WHITE);
        FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150));
        ap.gravity = Gravity.CENTER;
        box.addView(actor, ap);

        // 台词（字幕条）
        final TextView line = Ui.text(this, "", 19, WHITE);
        line.setMinHeight(Ui.dp(this, 66));
        line.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        Ui.round(line, 0x33FFFFFF, 14);
        stage.addView(line);

        final TextView sfx = Ui.text(this, "", 11, 0xFFB9AACF);
        stage.addView(sfx);

        // 进度点
        final LinearLayout dots = Ui.row(this);
        dots.setGravity(Gravity.CENTER);
        stage.addView(dots);
        final TextView[] dotViews = new TextView[w.skit.length];
        for (int i = 0; i < w.skit.length; i++) {
            dotViews[i] = Ui.text(this, "●", 12, 0xFF6B5C87);
            LinearLayout.LayoutParams dpp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dpp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), Ui.dp(this, 4));
            dots.addView(dotViews[i], dpp);
        }

        final Button play = small("⏸");
        final Runnable refreshDots = () -> {
            for (int i = 0; i < dotViews.length; i++)
                dotViews[i].setTextColor(i <= scene ? 0xFFFFD166 : 0xFF6B5C87);
        };

        LinearLayout ctrl = Ui.row(this);
        ctrl.setGravity(Gravity.CENTER);
        Button prev = small("⏮"), next = small("⏭"), replay = small("🔁"), speak = small("🔊");
        Button readAloud = Ui.button(this, "🐢 跟读三遍", 0xFF3A2F55, WHITE, 14);
        readAloud.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(this, 118), Ui.dp(this, 44)));
        prev.setOnClickListener(v -> {
            stopSkit();
            if (theaterQueue != null && !theaterQueue.isEmpty()) {   // 训练队列里换上一个词
                theaterAt = (theaterAt - 1 + theaterQueue.size()) % theaterQueue.size();
                showSkitPage(theaterQueue.get(theaterAt));
                return;
            }
            scene = (scene - 1 + w.skit.length) % w.skit.length;
            playScene(actor, line, sfx, ep, deco, w);
            refreshDots.run();
            play.setText("▶");
        });
        next.setOnClickListener(v -> {
            stopSkit();
            if (theaterQueue != null && !theaterQueue.isEmpty()) {   // 队列里换下一个词
                theaterAt = (theaterAt + 1) % theaterQueue.size();
                showSkitPage(theaterQueue.get(theaterAt));
                return;
            }
            scene = (scene + 1) % w.skit.length;
            playScene(actor, line, sfx, ep, deco, w);
            refreshDots.run();
            play.setText("▶");
        });
        replay.setOnClickListener(v -> {
            stopSkit();
            scene = 0;
            playScene(actor, line, sfx, ep, deco, w);
            refreshDots.run();
            play.setText("⏸");
            startSkit(actor, line, sfx, ep, deco, w, play, refreshDots);
        });
        speak.setOnClickListener(v -> say(w.word));
        readAloud.setOnClickListener(v -> {
            say(w.word);
            handler.postDelayed(() -> say(w.word), 1000);
            handler.postDelayed(() -> say(w.word), 2000);
        });
        play.setOnClickListener(v -> {
            if (playing) { stopSkit(); play.setText("▶"); }
            else {
                play.setText("⏸");
                startSkit(actor, line, sfx, ep, deco, w, play, refreshDots);
            }
        });
        ctrl.addView(prev); ctrl.addView(play); ctrl.addView(next);
        ctrl.addView(replay); ctrl.addView(speak); ctrl.addView(readAloud);
        stage.addView(ctrl);
        content.addView(stage);

        // 单词信息
        LinearLayout info = card(WHITE);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.text(this, w.emoji == null ? "📚" : w.emoji, 38, INK),
                Ui.lp(Ui.dp(this, 46), Ui.dp(this, 46), 0));
        LinearLayout mid = Ui.col(this);
        TextView n = Ui.text(this, w.word, 24, INK);
        n.setGravity(Gravity.LEFT);
        n.setTypeface(null, Typeface.BOLD);
        TextView ph = Ui.text(this, w.phonetic == null || w.phonetic.isEmpty() ? "" : w.phonetic,
                14, MUTED);
        ph.setGravity(Gravity.LEFT);
        mid.addView(n);
        mid.addView(ph);
        top.addView(mid, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button sp = Ui.button(this, "🔊", 0xFFE4F9F7, INK, 18);
        sp.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
        sp.setOnClickListener(v -> say(w.word));
        top.addView(sp);
        info.addView(top);
        info.addView(infoRow("意思", w.meaning));
        info.addView(infoRow("单元", w.unit == null ? (w.bookTitle == null ? "-" : w.bookTitle) : w.unit));

        // 能拆就顺便教一下拆词
        List<WordBreak.Part> parts = WordBreak.parts(w.word);
        if (parts.size() >= 2) {
            TextView f = Ui.text(this, "✂️ " + WordBreak.formula(w.word), 14, 0xFF22A18C);
            f.setGravity(Gravity.LEFT);
            f.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            info.addView(f);
        }

        Button more = Ui.button(this, theaterQueue == null ? "🎲 换一个词接着看" : "▶ 这一段看完，下一个词",
                0xFFF0E9FF, INK, 14);
        more.setOnClickListener(v -> {
            if (theaterQueue != null && !theaterQueue.isEmpty()) {
                theaterAt = (theaterAt + 1) % theaterQueue.size();
                showSkitPage(theaterQueue.get(theaterAt));
                return;
            }
            List<GameWord> tb = WordRepo.get(this).allTextbook();
            GameWord pick = tb.isEmpty() ? WordRepo.get(this).builtin().get(0)
                    : tb.get(new java.util.Random().nextInt(tb.size()));
            showSkit(pick);
        });
        info.addView(more);
        Button go = Ui.button(this, "用这个单词玩游戏 →", CORAL, WHITE, 14);
        go.setOnClickListener(v -> showGames());
        info.addView(go);
        content.addView(info);

        // 进来就自动播，像刷短视频一样
        playScene(actor, line, sfx, ep, deco, w);
        refreshDots.run();
        play.setText("⏸");
        startSkit(actor, line, sfx, ep, deco, w, play, refreshDots);
    }

    /**
     * 播一幕：角色从侧边弹进来（带旋转回弹），字幕淡入，装饰飞一下。
     * 这是「视频感」的核心，纯原生 View 动画实现，不依赖任何素材。
     */
    private void playScene(TextView actor, TextView line, TextView sfx, TextView ep,
                           TextView deco, GameWord w) {
        String[] sc = w.skit[scene];
        actor.setText(firstEmoji(sc[0]));
        actor.setAlpha(0f);
        actor.setScaleX(0.55f);
        actor.setScaleY(0.55f);
        actor.setTranslationX(scene % 2 == 0 ? -Ui.dp(this, 90) : Ui.dp(this, 90));
        actor.setRotation(scene % 2 == 0 ? -18f : 18f);
        actor.animate().alpha(1f).scaleX(1f).scaleY(1f).translationX(0f).rotation(0f)
                .setDuration(380)
                .setInterpolator(new android.view.animation.OvershootInterpolator(2.4f))
                .start();

        line.setAlpha(0f);
        line.setTranslationY(Ui.dp(this, 14));
        line.setText(sc[1]);
        line.animate().alpha(1f).translationY(0f).setDuration(280).start();

        deco.setAlpha(0f);
        deco.setTranslationY(Ui.dp(this, 26));
        deco.animate().alpha(1f).translationY(-Ui.dp(this, 10)).setDuration(600).start();

        ep.setText("第 " + (scene + 1) + "/" + w.skit.length + " 幕");
        sfx.setText(sceneSfx(scene));
        say(w.word);
    }

    private String sceneSfx(int i) {
        String[] s = {"🔊 真人发音 · 第 1 遍", "🔊 真人发音 · 再听一遍", "🎉 记住了！跟读一遍试试"};
        return s[Math.min(i, s.length - 1)];
    }

    private String[][] autoSkit(GameWord w) {
        String en = w.word == null ? "" : w.word;
        String zh = w.meaning == null ? "" : w.meaning.trim();
        String core = WordRepo.get(this).coreMeaning(zh);
        if (core == null || core.isEmpty()) core = zh;
        // 形容词用「表情 + 照片」的梗，其他（名词/动词）用「登场 + 念三遍打结」的梗
        if (core.endsWith("的")) {
            return new String[][]{
                    {"🎬🎭", "第 1 幕：今天的主角心情是 “" + en + "”！"},
                    {"🪞😲", "小明照镜子：我看起来好" + core + "啊！"},
                    {"📸🤣", "同学：咔嚓！这张照片也太" + core + "了吧！"},
                    {"✅🎉", en + " = " + core + "，边说边做表情，记得最牢！"}
            };
        }
        return new String[][]{
                {"🎬🎪", "第 1 幕：主角 “" + en + "” 闪亮登场！"},
                {"🤔👉", "小明：这词啥意思？老师：就是「" + core + "」！"},
                {"🤣💥", "小明：" + en + "、" + en + "、" + en + "——三遍念完，舌头打结啦！"},
                {"✅🎉", en + " = " + core + "，这下忘不掉了吧？"}
        };
    }

    /** 训练队列里往前/往后翻一个词；不在队列里就按当前词库顺序找。 */
    private void shiftSkit(GameWord w, int step) {
        if (theaterQueue != null && !theaterQueue.isEmpty()) {
            theaterAt = (theaterAt + step + theaterQueue.size()) % theaterQueue.size();
            showSkitPage(theaterQueue.get(theaterAt));
            return;
        }
        List<GameWord> pool = WordRepo.get(this).wordsFor(AppStore.trainSource(this));
        if (pool.isEmpty()) pool = WordRepo.get(this).builtin();
        int idx = -1;
        for (int i = 0; i < pool.size(); i++) if (pool.get(i).word.equals(w.word)) { idx = i; break; }
        if (idx < 0) idx = 0;
        int next = (idx + step + pool.size()) % pool.size();
        showSkit(pool.get(next));
    }

    private Button small(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(16);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setTextColor(WHITE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44));
        p.rightMargin = Ui.dp(this, 3);
        b.setLayoutParams(p);
        return b;
    }

    private LinearLayout infoRow(String label, String value) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        r.addView(Ui.text(this, label, 12, MUTED),
                Ui.lp(Ui.dp(this, 36), ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        TextView v = Ui.text(this, value == null ? "-" : value, 13, label.equals("意思") ? CORAL : INK);
        v.setGravity(Gravity.LEFT);
        r.addView(v, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return r;
    }

    private String firstEmoji(String s) {
        if (s == null || s.isEmpty()) return "📚";
        return new String(Character.toChars(s.codePointAt(0)));
    }

    private void startSkit(final TextView actor, final TextView line, final TextView sfx,
                           final TextView ep, final TextView deco, final GameWord w,
                           final Button play, final Runnable refreshDots) {
        stopSkit();
        playing = true;
        skitTick = new Runnable() {
            @Override public void run() {
                if (scene < w.skit.length - 1) {
                    scene++;
                    playScene(actor, line, sfx, ep, deco, w);
                    refreshDots.run();
                    handler.postDelayed(this, 3000);
                } else {
                    playing = false;
                    play.setText("▶");
                    // 训练队列里还有下一个词：像刷短视频一样自动接上
                    if (theaterQueue != null && theaterAt + 1 < theaterQueue.size()) {
                        advanceTick = () -> {
                            theaterAt++;
                            showSkitPage(theaterQueue.get(theaterAt));
                        };
                        handler.postDelayed(advanceTick, 1200);
                    }
                }
            }
        };
        handler.postDelayed(skitTick, 3000);
    }

    private void stopSkit() {
        playing = false;
        if (skitTick != null) { handler.removeCallbacks(skitTick); skitTick = null; }
        if (advanceTick != null) { handler.removeCallbacks(advanceTick); advanceTick = null; }
    }

    /* ---------------- 我的 ---------------- */
    private void showProfile() {
        LinearLayout page = Ui.col(this);
        page.addView(Ui.text(this, "我的成长册", 19, INK));
        LinearLayout p = card(0xFFA78BFA);
        LinearLayout r = Ui.row(this);
        r.addView(Ui.text(this, "🐻", 38, WHITE), Ui.lp(Ui.dp(this, 54), Ui.dp(this, 54), 0));
        LinearLayout mid = Ui.col(this);
        TextView n = Ui.text(this, "小小单词家", 16, WHITE);
        n.setGravity(Gravity.LEFT); n.setTypeface(null, Typeface.BOLD);
        TextView d = Ui.text(this, "已学会 " + AppStore.learned(this).size() + " 词 · 导入 "
                + WordRepo.get(this).custom().size() + " 词", 11, WHITE);
        d.setGravity(Gravity.LEFT);
        mid.addView(n); mid.addView(d);
        r.addView(mid, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.addView(Ui.text(this, "⭐ " + AppStore.stars(this), 13, WHITE),
                Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        p.addView(r);
        page.addView(p);

        LinearLayout les = card(0xFFF0E9FF);
        les.addView(Ui.text(this, "📖 课本精讲（课文 + 考点）", 15, INK));
        les.addView(Ui.text(this, "精通版 8 册 · 45 单元逐句带读 · 中考 16 + 高考 10 个专题", 11, MUTED));
        les.setOnClickListener(v -> startActivity(new Intent(this, LessonActivity.class)));
        page.addView(les);

        LinearLayout q = card(0xFFE4F9F7);
        q.addView(Ui.text(this, "🔍 单词查询", 15, INK));
        q.addView(Ui.text(this, "输入单词 → 读音、音标、意思、例句、拆词", 11, MUTED));
        q.setOnClickListener(v -> startActivity(new Intent(this, QueryActivity.class)));
        page.addView(q);
        screen(page, 4);

        content.addView(section("🔊 发音口音", null));
        int cur = AppStore.accent(this);
        String[] acc = {"美式发音 (US)", "英式发音 (UK)"};
        Button us = Ui.button(this, acc[0], cur == 0 ? CORAL : 0xFFF0EAF5, cur == 0 ? WHITE : INK, 13);
        us.setOnClickListener(v -> { AppStore.setAccent(this, 0); applyVoice(); say("hello"); showProfile(); });
        Button uk = Ui.button(this, acc[1], cur == 1 ? CORAL : 0xFFF0EAF5, cur == 1 ? WHITE : INK, 13);
        uk.setOnClickListener(v -> { AppStore.setAccent(this, 1); applyVoice(); say("hello"); showProfile(); });
        LinearLayout ar = Ui.row(this);
        ar.addView(us, Ui.lp(0, Ui.dp(this, 46), 1));
        ar.addView(Ui.text(this, "  ", 10, INK), Ui.lp(Ui.dp(this, 8), Ui.dp(this, 46), 0));
        ar.addView(uk, Ui.lp(0, Ui.dp(this, 46), 1));
        content.addView(ar);

        TextView voiceState = Ui.text(this, "语音状态：" + Speaker.get(this).status(), 12, MUTED);
        voiceState.setGravity(Gravity.LEFT);
        content.addView(voiceState);

        content.addView(Ui.text(this,
                "语音已经打包进 App 里（7000 多个教材词，美式 / 英式各一套真人音色），"
                + "不用手机装任何语音库，也不用联网。你自己新造的词才会借用手机语音。",
                11, MUTED));

        Button testVoice = Ui.button(this, "🔊 试听一句", WHITE, INK, 13);
        testVoice.setOnClickListener(v -> {
            say("hello");
            voiceState.setText("语音状态：" + Speaker.get(this).status());
            voiceState.setTextColor(INK);
        });
        content.addView(testVoice);

        if (!Speaker.get(this).isReady()) {
            Button fixVoice = Ui.button(this, "语音包还在准备中，稍等几秒", 0xFFFFF0F0, 0xFF9A4A4A, 13);
            fixVoice.setOnClickListener(v -> {
                voiceState.setText("语音状态：" + Speaker.get(this).status());
                voiceState.setTextColor(INK);
            });
            content.addView(fixVoice);
        }

        content.addView(section("🎮 每局玩几个词", null));
        int rcur = AppStore.rounds(this);
        int[] ropts = {5, 8, 10, 15, 20};
        LinearLayout rr = Ui.row(this);
        for (int rn : ropts) {
            boolean on = rcur == rn;
            Button b = Ui.button(this, String.valueOf(rn),
                    on ? CORAL : 0xFFF0EAF5, on ? WHITE : INK, 13);
            b.setOnClickListener(v -> {
                AppStore.setRounds(this, rn);
                showProfile();
                toast("已设为每局 " + rn + " 个词");
            });
            LinearLayout.LayoutParams bp = Ui.lp(0, Ui.dp(this, 46), 1);
            bp.setMargins(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
            rr.addView(b, bp);
        }
        content.addView(rr);
        TextView roundTip = Ui.text(this,
                "现在：每局 " + rcur + " 题。小游戏里点顶部那行字也能直接改，改完自动重开一局。", 11, MUTED);
        roundTip.setGravity(Gravity.LEFT);
        content.addView(roundTip);

        content.addView(section("📥 词库管理", null));
        Button imp = Ui.button(this, "拍照 / 相册 / 文件 / 教材 / 粘贴 导入单词", 0xFFE4F9F7, INK, 14);
        imp.setOnClickListener(v -> startActivity(new Intent(this, ImportActivity.class)));
        content.addView(imp);

        Button train = Ui.button(this, "🎯 针对性训练：设置训练词汇与句子", 0xFFF0E9FF, INK, 14);
        train.setOnClickListener(v -> startActivity(new Intent(this, TrainActivity.class)));
        content.addView(train);

        content.addView(section("🏅 徽章与统计", null));
        int stars = AppStore.stars(this);
        String[] names = {"初出茅庐", "小有成就", "记忆达人", "单词大王"};
        String[] emos = {"🌟", "🏅", "🏆", "👑"};
        int[] needs = {1, 10, 30, 60};
        badgeBoard(stars, names, emos, needs);

        Button reset = Ui.button(this, "重置学习记录", WHITE, MUTED, 13);
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("确定要重置吗？")
                .setMessage("星星、徽章和学习记录会清空，导入词库会保留")
                .setPositiveButton("确定重置", (dlg, which) -> {
                    int acc2 = AppStore.accent(this);
                    String src = AppStore.trainSource(this);
                    AppStore.reset(this);
                    AppStore.setAccent(this, acc2);
                    AppStore.setTrainSource(this, src);
                    showProfile();
                })
                .setNegativeButton("再想想", null).show());
        content.addView(reset);
    }

    private void badgeBoard(int stars, String[] names, String[] emos, int[] needs) {
        LinearLayout row = Ui.row(this);
        for (int i = 0; i < names.length; i++) {
            LinearLayout b = card(stars >= needs[i] ? 0xFFFFF3D6 : WHITE);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 78), 1);
            p.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
            b.setLayoutParams(p);
            b.addView(Ui.text(this, emos[i], 24, stars >= needs[i] ? INK : MUTED));
            b.addView(Ui.text(this, names[i], 9, MUTED));
            row.addView(b);
        }
        content.addView(row);
        LinearLayout row2 = Ui.row(this);
        int[] vals = {AppStore.learned(this).size(), AppStore.games(this), AppStore.correct(this)};
        String[] labels = {"认识单词", "游戏次数", "答对题目"};
        for (int i = 0; i < 3; i++) {
            LinearLayout b = card(WHITE);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 70), 1);
            p.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
            b.setLayoutParams(p);
            b.addView(Ui.text(this, String.valueOf(vals[i]), 20, CORAL));
            b.addView(Ui.text(this, labels[i], 9, MUTED));
            row2.addView(b);
        }
        content.addView(row2);
    }

    @Override protected void onDestroy() {
        stopSkit();
        Speaker.get(this).shutdown();
        super.onDestroy();
    }
}
