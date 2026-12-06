package com.wordfun.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 课本精讲：课文 + 重点句型 + 语法 + 考点 + 练习，独立学习单元。
 *
 * 小学部分是人教精通版 8 册（45 个单元），每单元一条完整课文对话、重点句型、
 * 语法点、考试考点和三道练习；中学部分按中考 / 高考考点分成 26 个专题。
 * 每句英文都能点读，也能整段连读；中文可以隐藏起来做自测。
 */
public class LessonActivity extends Activity {

    private static final int INK = 0xFF2F2A41, MUTED = 0xFF8B879C;
    private static final int CORAL = 0xFFFF6B6B, PAPER = 0xFFFFF9F2, WHITE = 0xFFFFFFFF;
    private static final int PURPLE = 0xFFA78BFA, TEAL = 0xFFE4F9F7;
    private static final int GREEN = 0xFF2FBF71, AMBER = 0xFFFFD166;
    private static final String DONE = "lesson_done";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable readChain;
    private LinearLayout content;
    private ScrollView scroll;
    private TextView subtitle;

    private JSONObject index;
    private boolean showZh = true;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(PAPER);

        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(this, pad()), Ui.dp(this, 8), Ui.dp(this, pad()), 0);
        TextView back = Ui.text(this, "‹", 28, INK);
        back.setOnClickListener(v -> onBackPressed());
        head.addView(back, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 42), 0));
        LinearLayout titles = Ui.col(this);
        TextView t = Ui.text(this, "📖 课本精讲", 20, INK);
        t.setGravity(Gravity.LEFT);
        t.setTypeface(null, Typeface.BOLD);
        subtitle = Ui.text(this, "课文 · 句型 · 语法 · 考点 · 练习，一个单元一次学透", 11, MUTED);
        subtitle.setGravity(Gravity.LEFT);
        titles.addView(t);
        titles.addView(subtitle);
        head.addView(titles, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(head);

        scroll = new ScrollView(this);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, pad()), Ui.dp(this, 6), Ui.dp(this, pad()), Ui.dp(this, 24));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        index = json("lessons/index.json");
        showLanding();
    }

    /* ---------------------------------------------------------- 基础工具 */

    private int pad() { return isTablet() ? 24 : 15; }
    private boolean isTablet() { return getResources().getConfiguration().screenWidthDp >= 600; }
    private int bigSp() { return isTablet() ? 26 : 21; }

    private JSONObject json(String asset) {
        try (InputStream in = getAssets().open(asset)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return new JSONObject(bo.toString("UTF-8"));
        } catch (Throwable e) {
            return new JSONObject();
        }
    }

    private void say(String text) { Speaker.get(this).say(text); }

    private void clear() {
        stopRead();
        content.removeAllViews();
        scroll.scrollTo(0, 0);
    }

    private void stopRead() {
        if (readChain != null) {
            handler.removeCallbacks(readChain);
            readChain = null;
        }
        Speaker.get(this).stop();
    }

    @Override protected void onPause() {
        super.onPause();
        stopRead();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        stopRead();
    }

    private LinearLayout card(int bg) {
        LinearLayout l = Ui.col(this);
        Ui.round(l, bg, 16);
        l.setPadding(Ui.dp(this, 13), Ui.dp(this, 11), Ui.dp(this, 13), Ui.dp(this, 11));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, 8);
        l.setLayoutParams(p);
        return l;
    }

    private TextView line(String s, int sp, int color, boolean boldLeft) {
        TextView v = Ui.text(this, s, sp, color);
        v.setGravity(boldLeft ? (Gravity.LEFT | Gravity.CENTER_VERTICAL) : Gravity.CENTER);
        if (boldLeft) v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private LinearLayout sectionTitle(String s, String right) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        TextView a = line(s, 16, INK, true);
        r.addView(a, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (right != null) r.addView(Ui.text(this, right, 11, MUTED));
        return r;
    }

    private Button smallBtn(String label, int bg, int fg) {
        Button b = Ui.button(this, label, bg, fg, 14);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 44), 1);
        p.rightMargin = Ui.dp(this, 4);
        p.leftMargin = Ui.dp(this, 4);
        p.topMargin = 0;
        b.setLayoutParams(p);
        return b;
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    /* ---------------------------------------------------------- 首页 */

    private void showLanding() {
        clear();
        subtitle.setText("课文 · 句型 · 语法 · 考点 · 练习，一个单元一次学透");

        Set<String> done = doneSet();
        int totalUnits = index.optJSONObject("stats") == null ? 0
                : index.optJSONObject("stats").optInt("units");
        int finished = 0;
        for (String k : done) if (k.startsWith("lesson#")) finished++;

        LinearLayout hero = card(PURPLE);
        hero.addView(line("课本精讲 · 独立学习单元", bigSp() - 4, WHITE, true));
        hero.addView(line("小学：人教精通版 8 册 " + totalUnits + " 个单元，逐句带读\n"
                + "中学：中考 16 个考点专题 + 高考 10 个考点专题", 13, WHITE, true));
        hero.addView(line(finished > 0 ? "已学完 " + finished + " 个单元，继续加油 ✓" : "每学完一个单元可以打勾，进度自动保存",
                11, WHITE, true));
        content.addView(hero);

        content.addView(sectionTitle("🏫 小学 · 人教精通版（课文 + 考点）", null));
        JSONArray books = index.optJSONArray("books");
        if (books != null) {
            for (int i = 0; i < books.length(); i++) {
                JSONObject b = books.optJSONObject(i);
                if (b == null) continue;
                final String id = b.optString("id");
                LinearLayout c = card(WHITE);
                LinearLayout r = Ui.row(this);
                LinearLayout col = Ui.col(this);
                TextView name = line(b.optString("title"), 15, INK, true);
                TextView meta = line(b.optInt("units") + " 个单元 · " + b.optInt("lines")
                        + " 句课文对话 · 点开就能听", 11, MUTED, true);
                col.addView(name);
                col.addView(meta);
                r.addView(col, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                int doneHere = countDone(done, id);
                r.addView(Ui.text(this, doneHere + "/" + b.optInt("units") + " ›", 12,
                        doneHere >= b.optInt("units") && b.optInt("units") > 0 ? GREEN : CORAL));
                c.addView(r);
                c.setOnClickListener(v -> showBook(id));
                content.addView(c);
            }
        }

        content.addView(sectionTitle("🎯 中学 · 考试考点专项", null));
        JSONArray exams = index.optJSONArray("exams");
        if (exams != null) {
            for (int i = 0; i < exams.length(); i++) {
                JSONObject e = exams.optJSONObject(i);
                if (e == null) continue;
                final String id = e.optString("id");
                final String stage = e.optString("stage");
                LinearLayout c = card("senior".equals(stage) ? 0xFFF0E9FF : 0xFFE4F9F7);
                LinearLayout r = Ui.row(this);
                LinearLayout col = Ui.col(this);
                col.addView(line(e.optString("title"), 15, INK, true));
                col.addView(line(e.optInt("topics") + " 个专题 · 讲解 + 例句 + 易错点 + 练习", 11, MUTED, true));
                r.addView(col, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                r.addView(Ui.text(this, "›", 20, MUTED));
                c.addView(r);
                c.setOnClickListener(v -> showExamList(id));
                content.addView(c);
            }
        }

        LinearLayout tip = card(0xFFFFF6E0);
        tip.addView(line("怎么用最有效", 14, INK, true));
        tip.addView(line("① 先听课文连读，听两遍不看中文\n"
                + "② 关掉中文自己读一遍，卡住就点句子重听\n"
                + "③ 看语法和考点，把易错点抄一遍\n"
                + "④ 做练习，错题回课文找原句", 12, MUTED, true));
        content.addView(tip);
    }

    private Set<String> doneSet() {
        return AppStore.stringSet(this, DONE);
    }

    private int countDone(Set<String> done, String bookId) {
        int n = 0;
        for (String k : done) if (k.startsWith("lesson#" + bookId + "#")) n++;
        return n;
    }

    /* ---------------------------------------------------------- 册 → 单元列表 */

    private void showBook(String bookId) {
        clear();
        JSONObject book = json("lessons/" + bookId + ".json");
        String title = book.optString("title", "课文");
        subtitle.setText(title);

        LinearLayout top = card(0xFFF7F3FA);
        top.addView(line(title, isTablet() ? 22 : 18, INK, true));
        JSONArray units = book.optJSONArray("units");
        int unitCount = units == null ? 0 : units.length();
        top.addView(line(unitCount + " 个单元 · 逐句点读 · 语法考点 · 配套练习", 12, MUTED, true));
        content.addView(top);

        LinearLayout nav = Ui.row(this);
        Button back = smallBtn("‹ 返回总览", WHITE, INK);
        back.setOnClickListener(v -> showLanding());
        nav.addView(back);
        content.addView(nav);

        if (units == null) return;
        Set<String> done = doneSet();
        for (int i = 0; i < units.length(); i++) {
            JSONObject u = units.optJSONObject(i);
            if (u == null) continue;
            final int idx = i;
            boolean ok = done.contains("lesson#" + bookId + "#" + u.optString("id"));
            LinearLayout c = card(ok ? 0xFFE9F9F0 : WHITE);
            LinearLayout r = Ui.row(this);
            LinearLayout col = Ui.col(this);
            col.addView(line(u.optString("title") + " · " + u.optString("topic"), 15, INK, true));
            col.addView(line(unitSummary(u), 11, MUTED, true));
            r.addView(col, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            r.addView(Ui.text(this, ok ? "✓" : "›", 16, ok ? GREEN : CORAL));
            c.addView(r);
            c.setOnClickListener(v -> showUnit(bookId, idx, 0));
            content.addView(c);
        }
    }

    private String unitSummary(JSONObject u) {
        int lines = u.optJSONArray("dialogue") == null ? 0 : u.optJSONArray("dialogue").length();
        int keys = u.optJSONArray("key") == null ? 0 : u.optJSONArray("key").length();
        int gram = u.optJSONArray("grammar") == null ? 0 : u.optJSONArray("grammar").length();
        int exams = u.optJSONArray("exams") == null ? 0 : u.optJSONArray("exams").length();
        int ex = u.optJSONArray("exercises") == null ? 0 : u.optJSONArray("exercises").length();
        return "课文 " + lines + " 句 · 句型 " + keys + " · 语法 " + gram + " · 考点 " + exams + " · 练习 " + ex;
    }

    /* ---------------------------------------------------------- 单元页（5 个分栏） */

    private void showUnit(String bookId, int unitIndex, int tab) {
        clear();
        JSONObject book = json("lessons/" + bookId + ".json");
        JSONArray units = book.optJSONArray("units");
        if (units == null || unitIndex < 0 || unitIndex >= units.length()) return;
        JSONObject unit = units.optJSONObject(unitIndex);

        subtitle.setText(book.optString("title") + " · " + unit.optString("title"));

        LinearLayout head = card(0xFFF7F3FA);
        head.addView(line(unit.optString("title") + "　" + unit.optString("topic"), isTablet() ? 23 : 19, INK, true));

        boolean done = doneSet().contains("lesson#" + bookId + "#" + unit.optString("id"));
        LinearLayout tools = Ui.row(this);
        Button zh = smallBtn(showZh ? "中文 显示中" : "中文 已隐藏", showZh ? WHITE : AMBER, INK);
        zh.setOnClickListener(v -> { showZh = !showZh; showUnit(bookId, unitIndex, tab); });
        Button read = smallBtn("▶ 整段连读", CORAL, WHITE);
        read.setOnClickListener(v -> {
            List<String> all = new ArrayList<>();
            JSONArray d = unit.optJSONArray("dialogue");
            for (int i = 0; d != null && i < d.length(); i++) {
                String en = d.optJSONObject(i).optString("en");
                if (!en.isEmpty()) all.add(en);
            }
            readAll(all, "正在连读整段课文…");
        });
        Button mark = smallBtn(done ? "✓ 已学完" : "标记已学完", done ? GREEN : 0xFFE4F9F7,
                done ? WHITE : INK);
        mark.setOnClickListener(v -> {
            Set<String> s = doneSet();
            String key = "lesson#" + bookId + "#" + unit.optString("id");
            if (s.contains(key)) s.remove(key); else s.add(key);
            setLearned(s);
            AppStore.addStars(this, s.contains(key) ? 2 : 0);
            showUnit(bookId, unitIndex, tab);
        });
        tools.addView(zh);
        tools.addView(read);
        tools.addView(mark);
        head.addView(tools);
        content.addView(head);

        content.addView(tabBar(tab, i -> showUnit(bookId, unitIndex, i)));

        switch (tab) {
            case 1: unitKey(unit); break;
            case 2: unitGrammar(unit); break;
            case 3: unitExams(unit); break;
            case 4: unitExercises(unit, bookId, unitIndex); break;
            default: unitDialogue(unit);
        }

        LinearLayout nav = Ui.row(this);
        Button prev = smallBtn("‹ 上一单元", WHITE, unitIndex == 0 ? MUTED : INK);
        prev.setOnClickListener(v -> {
            if (unitIndex > 0) showUnit(bookId, unitIndex - 1, 0);
        });
        Button next = smallBtn(unitIndex + 1 >= units.length() ? "已是最后一课" : "下一单元 ›",
                WHITE, unitIndex + 1 >= units.length() ? MUTED : INK);
        next.setOnClickListener(v -> {
            if (unitIndex + 1 < units.length()) showUnit(bookId, unitIndex + 1, 0);
        });
        nav.addView(prev);
        nav.addView(next);
        content.addView(Ui.space(this, 6));
        content.addView(nav);
    }

    private void setLearned(Set<String> s) {
        AppStore.setStringSet(this, DONE, s);
    }

    private LinearLayout tabBar(int active, final TabPick pick) {
        String[] names = {"课文", "句型", "语法", "考点", "练习"};
        LinearLayout bar = Ui.row(this);
        bar.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        for (int i = 0; i < names.length; i++) {
            final int which = i;
            TextView t = Ui.text(this, names[i], 14, i == active ? WHITE : INK);
            t.setTypeface(null, i == active ? Typeface.BOLD : Typeface.NORMAL);
            Ui.round(t, i == active ? CORAL : WHITE, 14);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1);
            p.rightMargin = Ui.dp(this, 4);
            t.setLayoutParams(p);
            t.setOnClickListener(v -> {
                stopRead();
                pick.onPick(which);
            });
            bar.addView(t);
        }
        return bar;
    }

    private interface TabPick { void onPick(int tab); }

    private void unitDialogue(JSONObject unit) {
        LinearLayout tip = card(0xFFFFF6E0);
        tip.addView(line("点任意一句就单独朗读；也可以按「整段连读」从头听一遍。", 12, INK, true));
        content.addView(tip);

        JSONArray d = unit.optJSONArray("dialogue");
        if (d == null) return;
        for (int i = 0; i < d.length(); i++) {
            JSONObject o = d.optJSONObject(i);
            if (o == null) continue;
            final String en = o.optString("en");
            LinearLayout c = card(i % 2 == 0 ? WHITE : 0xFFFCF7FA);
            TextView who = line("👤 " + o.optString("who"), 11, MUTED, true);
            TextView e = line(en, bigSp(), INK, true);
            e.setTextIsSelectable(true);
            e.setOnClickListener(v -> say(en));
            c.addView(who);
            c.addView(e);
            if (showZh) c.addView(line(o.optString("zh"), 13, MUTED, true));
            c.setOnClickListener(v -> say(en));
            content.addView(c);
        }
    }

    private void unitKey(JSONObject unit) {
        JSONArray k = unit.optJSONArray("key");
        if (k == null) return;
        for (int i = 0; i < k.length(); i++) {
            JSONObject o = k.optJSONObject(i);
            if (o == null) continue;
            final String en = o.optString("en");
            LinearLayout c = card(0xFFE4F9F7);
            LinearLayout r = Ui.row(this);
            LinearLayout col = Ui.col(this);
            col.addView(line(en, isTablet() ? 22 : 18, INK, true));
            if (showZh) col.addView(line(o.optString("zh"), 13, MUTED, true));
            String tag = o.optString("tag");
            if (!tag.isEmpty()) col.addView(line("用途：" + tag, 11, CORAL, true));
            r.addView(col, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Button sp = Ui.button(this, "🔊", CORAL, WHITE, 16);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 48));
            lp.topMargin = 0;
            sp.setLayoutParams(lp);
            sp.setOnClickListener(v -> say(en));
            r.addView(sp);
            c.addView(r);
            content.addView(c);
        }
    }

    private void unitGrammar(JSONObject unit) {
        JSONArray g = unit.optJSONArray("grammar");
        if (g == null) return;
        for (int i = 0; i < g.length(); i++) {
            JSONObject o = g.optJSONObject(i);
            if (o == null) continue;
            LinearLayout c = card(0xFFF0E9FF);
            c.addView(line("📐 " + o.optString("point"), 16, INK, true));
            c.addView(line(o.optString("explain"), 13, INK, true));
            JSONArray ex = o.optJSONArray("examples");
            for (int j = 0; ex != null && j < ex.length(); j++) {
                final String s = ex.optString(j);
                TextView t = line("· " + s, 14, 0xFF5B3FA8, true);
                t.setOnClickListener(v -> say(s));
                c.addView(t);
            }
            content.addView(c);
        }
    }

    private void unitExams(JSONObject unit) {
        JSONArray es = unit.optJSONArray("exams");
        if (es == null) return;
        for (int i = 0; i < es.length(); i++) {
            JSONObject o = es.optJSONObject(i);
            if (o == null) continue;
            LinearLayout c = card(0xFFFFF6E0);
            c.addView(line("🎯 考点：" + o.optString("point"), 16, INK, true));
            c.addView(line("易错提醒：" + o.optString("tip"), 13, INK, true));
            final String ex = o.optString("example");
            TextView t = line("例：" + ex, 14, 0xFF9A5B00, true);
            t.setOnClickListener(v -> say(ex));
            c.addView(t);
            content.addView(c);
        }
    }

    /* ---------------------------------------------------------- 单元练习 */

    private void unitExercises(JSONObject unit, final String bookId, final int unitIndex) {
        JSONArray ex = unit.optJSONArray("exercises");
        if (ex == null || ex.length() == 0) return;

        final int total = ex.length();
        final int[] right = {0};
        final int[] done = {0};

        LinearLayout top = card(WHITE);
        TextView score = line("做完点开答案，看看哪里错", 13, MUTED, true);
        top.addView(score);
        content.addView(top);

        for (int i = 0; i < total; i++) {
            final JSONObject o = ex.optJSONObject(i);
            if (o == null) continue;
            String type = o.optString("type");
            final String q = o.optString("q");
            final String explain = o.optString("explain");

            LinearLayout c = card(i % 2 == 0 ? WHITE : 0xFFFCF7FA);
            c.addView(line("第 " + (i + 1) + " 题  " + typeName(type), 11, CORAL, true));
            c.addView(line(q, isTablet() ? 20 : 17, INK, true));

            final TextView feedback = line("", 12, MUTED, true);

            if ("choice".equals(type)) {
                JSONArray opts = o.optJSONArray("options");
                final int answer = o.optInt("answer");
                LinearLayout wrap = Ui.col(this);
                final List<Button> btns = new ArrayList<>();
                for (int j = 0; opts != null && j < opts.length(); j++) {
                    final int pick = j;
                    Button b = Ui.button(this, String.valueOf((char) ('A' + j)) + ". " + opts.optString(j),
                            0xFFF3EFF8, INK, 16);
                    b.setOnClickListener(v -> {
                        if (done[0] > 0 && feedback.getTag() != null) {
                            toast("这题已经答过了，先点下面「重做一遍」");
                            return;
                        }
                        boolean ok = pick == answer;
                        if (!ok) {
                            b.setTextColor(WHITE);
                            Ui.round(b, CORAL, 14);
                            Fx.get(this).no();
                        } else {
                            b.setTextColor(WHITE);
                            Ui.round(b, GREEN, 14);
                            Fx.get(this).ok();
                            right[0]++;
                        }
                        // 把正确选项标绿，便于看一眼就知道答案
                        for (int k = 0; k < btns.size(); k++) {
                            if (k == answer) {
                                btns.get(k).setTextColor(WHITE);
                                Ui.round(btns.get(k), GREEN, 14);
                            }
                        }
                        feedback.setText((ok ? "✅ 答对了。" : "❌ 答错了。") + "解析：" + explain);
                        feedback.setTextColor(ok ? GREEN : CORAL);
                        feedback.setTag("done");
                        done[0]++;
                        score.setText("已做 " + done[0] + "/" + total + " · 答对 " + right[0]);
                    });
                    btns.add(b);
                    wrap.addView(b);
                }
                c.addView(wrap);
            } else if ("fill".equals(type)) {
                final JSONArray ans = o.optJSONArray("answer");
                EditText input = new EditText(this);
                input.setHint("在这里填入答案");
                input.setTextSize(17);
                input.setTextColor(INK);
                input.setSingleLine(true);
                input.setInputType(InputType.TYPE_CLASS_TEXT);
                Ui.round(input, 0xFFF7F3FA, 12);
                input.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
                c.addView(input, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));
                Button check = Ui.button(this, "对答案", CORAL, WHITE, 15);
                check.setOnClickListener(v -> {
                    boolean ok = matchAny(input.getText().toString(), ans);
                    if (ok) { Fx.get(this).ok(); right[0]++; }
                    else Fx.get(this).no();
                    feedback.setText((ok ? "✅ 答对了。" : "❌ 参考答案：" + join(ans) + "。")
                            + "解析：" + explain);
                    feedback.setTextColor(ok ? GREEN : CORAL);
                    if (!ok) input.setTextColor(CORAL); else input.setTextColor(GREEN);
                    done[0]++;
                    score.setText("已做 " + done[0] + "/" + total + " · 答对 " + right[0]);
                });
                c.addView(check);
            } else {
                final JSONArray ans = o.optJSONArray("answer");
                EditText input = new EditText(this);
                input.setHint("先自己翻译，再对答案");
                input.setTextSize(17);
                input.setTextColor(INK);
                input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                input.setMinLines(2);
                Ui.round(input, 0xFFF7F3FA, 12);
                input.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
                c.addView(input, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                Button reveal = Ui.button(this, "对答案", CORAL, WHITE, 15);
                reveal.setOnClickListener(v -> {
                    boolean ok = matchAny(input.getText().toString(), ans);
                    if (ok) { Fx.get(this).ok(); right[0]++; } else Fx.get(this).no();
                    feedback.setText((ok ? "✅ 和参考答案一致。" : "参考答案：" + join(ans)));
                    feedback.setTextColor(ok ? GREEN : INK);
                    TextView extra = line("解析：" + explain, 12, MUTED, true);
                    c.addView(extra);
                    if (ans.length() > 0) say(ans.optString(0));
                    done[0]++;
                    score.setText("已做 " + done[0] + "/" + total + " · 答对 " + right[0]);
                });
                c.addView(reveal);
            }

            c.addView(feedback);
            content.addView(c);
        }

        LinearLayout nav = Ui.row(this);
        Button redo = smallBtn("重做一遍", 0xFFE4F9F7, INK);
        redo.setOnClickListener(v -> showUnit(bookId, unitIndex, 4));
        Button back = smallBtn("回课文找原句", WHITE, INK);
        back.setOnClickListener(v -> showUnit(bookId, unitIndex, 0));
        nav.addView(redo);
        nav.addView(back);
        content.addView(nav);
    }

    private String typeName(String t) {
        if ("choice".equals(t)) return "单项选择";
        if ("fill".equals(t)) return "填空";
        return "翻译";
    }

    private String join(JSONArray a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; a != null && i < a.length(); i++) {
            if (i > 0) sb.append(" / ");
            sb.append(a.optString(i));
        }
        return sb.toString();
    }

    private boolean matchAny(String raw, JSONArray ans) {
        String mine = normalize(raw);
        if (mine.isEmpty()) return false;
        for (int i = 0; ans != null && i < ans.length(); i++) {
            if (mine.equals(normalize(ans.optString(i)))) return true;
        }
        return false;
    }

    private String normalize(String s) {
        if (s == null) return "";
        String t = s.trim().toLowerCase(Locale.ROOT)
                .replace('’', '\'')
                .replace('，', ',')
                .replace('。', '.')
                .replace('？', '?')
                .replace('！', '!');
        t = t.replaceAll("\\s+", " ");
        t = t.replaceAll("^[\"'\\s]+|[\"'\\s]+$", "");
        t = t.replaceAll("[.!?,;:]+$", "");
        return t;
    }

    /* ---------------------------------------------------------- 中学考点 */

    private void showExamList(String examId) {
        clear();
        JSONObject data = json("lessons/" + examId + ".json");
        String title = data.optString("title", "考点专项");
        subtitle.setText(title);

        LinearLayout top = card(0xFFE4F9F7);
        top.addView(line(title, isTablet() ? 22 : 18, INK, true));
        JSONArray topics = data.optJSONArray("topics");
        top.addView(line((topics == null ? 0 : topics.length())
                + " 个专题 · 讲解 / 例句 / 易错点 / 练习，四步走", 12, MUTED, true));
        content.addView(top);

        LinearLayout nav = Ui.row(this);
        Button back = smallBtn("‹ 返回总览", WHITE, INK);
        back.setOnClickListener(v -> showLanding());
        nav.addView(back);
        content.addView(nav);

        Set<String> done = doneSet();
        for (int i = 0; topics != null && i < topics.length(); i++) {
            JSONObject t = topics.optJSONObject(i);
            if (t == null) continue;
            final String examIdFinal = examId;
            final int idx = i;
            boolean ok = done.contains("lesson#" + examId + "#" + t.optString("id"));
            LinearLayout c = card(ok ? 0xFFE9F9F0 : WHITE);
            c.addView(line(t.optString("title"), 15, INK, true));
            c.addView(line(t.optString("tag") + " · 易错点 " + (t.optJSONArray("traps") == null ? 0
                    : t.optJSONArray("traps").length()) + " 条 · 练习 "
                    + (t.optJSONArray("exercises") == null ? 0 : t.optJSONArray("exercises").length()) + " 题",
                    11, MUTED, true));
            c.setOnClickListener(v -> showTopic(examIdFinal, idx, 0));
            content.addView(c);
        }
    }

    private void showTopic(String examId, int idx, int tab) {
        clear();
        JSONObject data = json("lessons/" + examId + ".json");
        JSONArray topics = data.optJSONArray("topics");
        if (topics == null || idx < 0 || idx >= topics.length()) return;
        JSONObject t = topics.optJSONObject(idx);
        subtitle.setText(data.optString("title") + " · " + t.optString("title"));

        LinearLayout head = card(0xFFF7F3FA);
        head.addView(line(t.optString("title"), isTablet() ? 22 : 19, INK, true));
        head.addView(line(t.optString("tag"), 11, CORAL, true));
        boolean done = doneSet().contains("lesson#" + examId + "#" + t.optString("id"));
        LinearLayout tools = Ui.row(this);
        Button read = smallBtn("▶ 连读例句", CORAL, WHITE);
        read.setOnClickListener(v -> {
            List<String> all = new ArrayList<>();
            JSONArray ex = t.optJSONArray("examples");
            for (int i = 0; ex != null && i < ex.length(); i++) {
                all.add(ex.optJSONObject(i).optString("en"));
            }
            readAll(all, "正在连读例句…");
        });
        Button mark = smallBtn(done ? "✓ 已掌握" : "标记已掌握", done ? GREEN : 0xFFE4F9F7,
                done ? WHITE : INK);
        mark.setOnClickListener(v -> {
            Set<String> s = doneSet();
            String key = "lesson#" + examId + "#" + t.optString("id");
            if (s.contains(key)) s.remove(key); else s.add(key);
            setLearned(s);
            showTopic(examId, idx, tab);
        });
        tools.addView(read);
        tools.addView(mark);
        head.addView(tools);
        content.addView(head);

        content.addView(tabBar(tab, i -> showTopic(examId, idx, i)));

        switch (tab) {
            case 1: topicExamples(t); break;
            case 2: topicTraps(t); break;
            case 3: topicPractice(t, examId, idx); break;
            default: topicExplain(t);
        }
    }

    private void topicExplain(JSONObject t) {
        LinearLayout a = card(WHITE);
        a.addView(line("📌 一句话说明", 15, INK, true));
        a.addView(line(t.optString("explain"), 14, INK, true));
        content.addView(a);

        JSONArray rules = t.optJSONArray("rules");
        for (int i = 0; rules != null && i < rules.length(); i++) {
            LinearLayout c = card(i % 2 == 0 ? 0xFFF0E9FF : 0xFFFCF7FA);
            c.addView(line("规则 " + (i + 1), 12, PURPLE, true));
            c.addView(line(rules.optString(i), 13, INK, true));
            content.addView(c);
        }
    }

    private void topicExamples(JSONObject t) {
        JSONArray ex = t.optJSONArray("examples");
        for (int i = 0; ex != null && i < ex.length(); i++) {
            JSONObject o = ex.optJSONObject(i);
            if (o == null) continue;
            final String en = o.optString("en");
            LinearLayout c = card(0xFFE4F9F7);
            c.addView(line(en, isTablet() ? 21 : 17, INK, true));
            c.addView(line(o.optString("zh"), 12, MUTED, true));
            c.addView(line("🔊 点一下听这句", 11, CORAL, true));
            c.setOnClickListener(v -> say(en));
            content.addView(c);
        }
    }

    private void topicTraps(JSONObject t) {
        JSONArray traps = t.optJSONArray("traps");
        for (int i = 0; traps != null && i < traps.length(); i++) {
            LinearLayout c = card(0xFFFFF6E0);
            c.addView(line("⚠️ 易错点 " + (i + 1), 13, CORAL, true));
            c.addView(line(traps.optString(i), 14, INK, true));
            content.addView(c);
        }
    }

    private void topicPractice(JSONObject t, final String examId, final int idx) {
        JSONArray ex = t.optJSONArray("exercises");
        if (ex == null) return;
        final int total = ex.length();
        final int[] right = {0};
        final int[] done = {0};
        LinearLayout top = card(WHITE);
        TextView score = line("共 " + total + " 题，做完可以重做", 13, MUTED, true);
        top.addView(score);
        content.addView(top);

        for (int i = 0; i < ex.length(); i++) {
            final JSONObject o = ex.optJSONObject(i);
            if (o == null) continue;
            String type = o.optString("type");
            final String explain = o.optString("explain");
            LinearLayout c = card(WHITE);
            c.addView(line("第 " + (i + 1) + " 题  " + typeName(type), 11, CORAL, true));
            c.addView(line(o.optString("q"), isTablet() ? 20 : 17, INK, true));
            final TextView feedback = line("", 12, MUTED, true);

            if ("choice".equals(type)) {
                JSONArray opts = o.optJSONArray("options");
                final int answer = o.optInt("answer");
                final List<Button> btns = new ArrayList<>();
                for (int j = 0; opts != null && j < opts.length(); j++) {
                    final int pick = j;
                    Button b = Ui.button(this, String.valueOf((char) ('A' + j)) + ". " + opts.optString(j),
                            0xFFF3EFF8, INK, 16);
                    b.setOnClickListener(v -> {
                        boolean ok = pick == answer;
                        if (ok) { Fx.get(this).ok(); right[0]++; } else Fx.get(this).no();
                        for (int k = 0; k < btns.size(); k++) {
                            if (k == answer) {
                                btns.get(k).setTextColor(WHITE);
                                Ui.round(btns.get(k), GREEN, 14);
                            }
                        }
                        if (!ok) {
                            b.setTextColor(WHITE);
                            Ui.round(b, CORAL, 14);
                        }
                        feedback.setText((ok ? "✅ 正确。" : "❌ 正确答案是 " + (char) ('A' + answer) + "。")
                                + explain);
                        feedback.setTextColor(ok ? GREEN : CORAL);
                        done[0]++;
                        score.setText("已做 " + done[0] + "/" + total + " · 答对 " + right[0]);
                    });
                    btns.add(b);
                    c.addView(b);
                }
            } else {
                final JSONArray ans = o.optJSONArray("answer");
                EditText input = new EditText(this);
                input.setHint("写在这里");
                input.setTextSize(17);
                input.setTextColor(INK);
                input.setInputType(InputType.TYPE_CLASS_TEXT);
                Ui.round(input, 0xFFF7F3FA, 12);
                input.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
                c.addView(input, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));
                Button check = Ui.button(this, "对答案", CORAL, WHITE, 15);
                check.setOnClickListener(v -> {
                    boolean ok = matchAny(input.getText().toString(), ans);
                    if (ok) { Fx.get(this).ok(); right[0]++; } else Fx.get(this).no();
                    feedback.setText((ok ? "✅ 正确。" : "参考答案：" + join(ans) + "。") + explain);
                    feedback.setTextColor(ok ? GREEN : CORAL);
                    done[0]++;
                    score.setText("已做 " + done[0] + "/" + total + " · 答对 " + right[0]);
                });
                c.addView(check);
            }
            c.addView(feedback);
            content.addView(c);
        }

        Button redo = Ui.button(this, "重做一遍", 0xFFE4F9F7, INK, 15);
        redo.setOnClickListener(v -> showTopic(examId, idx, 3));
        content.addView(redo);
    }

    /* ---------------------------------------------------------- 连读 */

    private void readAll(List<String> lines, String hint) {
        stopRead();
        if (lines.isEmpty()) return;
        toast(hint);
        final int[] i = {0};
        final List<String> list = lines;
        readChain = new Runnable() {
            @Override public void run() {
                if (i[0] >= list.size()) { readChain = null; return; }
                String text = list.get(i[0]++);
                say(text);
                long delay = 780 + Math.min(4200L, text.length() * 78L);
                handler.postDelayed(this, delay);
            }
        };
        handler.post(readChain);
    }
}
