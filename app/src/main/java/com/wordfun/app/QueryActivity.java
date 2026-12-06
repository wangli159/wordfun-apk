package com.wordfun.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 单词查询：输入一个词，看读音、音标、意思、例句，还能直接发音、拆词、加进自己的词库。
 * 词库覆盖 教材 7092 词 + 托福 3278 词 + 内置趣味词，全部离线。
 */
public class QueryActivity extends Activity {

    private static final int INK = 0xFF2F2A41, MUTED = 0xFF8B879C;
    private static final int CORAL = 0xFFFF6B6B, PAPER = 0xFFFFF9F2, WHITE = 0xFFFFFFFF;
    private static final int PURPLE = 0xFFA78BFA, TEAL = 0xFFE4F9F7;

    private EditText input;
    private LinearLayout result;
    private TextView hintLine;
    private boolean fromWatcher = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(PAPER);
        root.setPadding(Ui.dp(this, pad()), Ui.dp(this, 10), Ui.dp(this, pad()), Ui.dp(this, 20));

        LinearLayout head = Ui.row(this);
        TextView back = Ui.text(this, "‹", 26, INK);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setOnClickListener(v -> finish());
        head.addView(back, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40), 0));
        TextView title = Ui.text(this, "🔍 单词查询", 20, INK);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title, Ui.lp(0, Ui.dp(this, 40), 1));
        root.addView(head);

        hintLine = Ui.text(this, "可查 " + WordRepo.get(this).allTextbook().size()
                + " 个教材词 + 托福词，输入就出音标、意思、例句", 12, MUTED);
        hintLine.setGravity(Gravity.LEFT);
        root.addView(hintLine);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        input = new EditText(this);
        input.setHint("输入英文单词，如 happy");
        input.setSingleLine(true);
        input.setTextSize(20);
        input.setTextColor(INK);
        Ui.round(input, 0xFFF7F3FA, 14);
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        bar.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1));
        Button go = Ui.button(this, "查询", CORAL, WHITE, 17);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 54));
        gp.leftMargin = Ui.dp(this, 8);
        gp.topMargin = 0;
        go.setLayoutParams(gp);
        go.setOnClickListener(v -> doSearch(input.getText().toString()));
        bar.addView(go);
        root.addView(bar);

        final LinearLayout recent = Ui.row(this);
        recent.setPadding(0, Ui.dp(this, 4), 0, 0);
        root.addView(recent);
        drawRecent(recent);

        ScrollView scroll = new ScrollView(this);
        result = Ui.col(this);
        result.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 10));
        scroll.addView(result, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, actionId, ev) -> {
            doSearch(input.getText().toString());
            return true;
        });

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                if (fromWatcher) return;
                String q = e.toString().trim();
                if (q.length() >= 2) peek(q);
            }
        });

        if (getIntent().hasExtra("word")) {
            String w = getIntent().getStringExtra("word");
            input.setText(w);
            input.setSelection(input.getText().length());
            doSearch(w);
        } else {
            showWelcome();
            input.requestFocus();
        }
    }

    private int pad() {
        return getResources().getConfiguration().screenWidthDp >= 600 ? 26 : 16;
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void showWelcome() {
        result.removeAllViews();
        LinearLayout c = card(TEAL);
        c.addView(Ui.text(this, "🔎", 46, INK));
        c.addView(Ui.text(this, "不会的词，查一下就懂了", 17, INK));
        c.addView(Ui.text(this, "读音 · 音标 · 中文意思 · 例句 · 拆词记忆", 13, MUTED));
        c.addView(Ui.text(this, "支持 教材词 / 托福词 / 你导入的词", 13, MUTED));
        result.addView(c);

        LinearLayout tip = card(WHITE);
        tip.addView(Ui.text(this, "推荐先查这几个", 12, MUTED));
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER);
        for (String w : new String[]{"happy", "unhappy", "abandon", "environment"}) {
            TextView chip = chip(w);
            chip.setOnClickListener(v -> {
                input.setText(w);
                input.setSelection(w.length());
                doSearch(w);
            });
            row.addView(chip);
        }
        tip.addView(row);
        result.addView(tip);
    }

    private TextView chip(String label) {
        TextView t = Ui.text(this, label, 13, INK);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        Ui.round(t, 0xFFF1EBF8, 20);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        t.setLayoutParams(p);
        return t;
    }

    /** 边打字边给的联想，不发音、不弹提示。 */
    private void peek(String q) {
        GameWord exact = WordRepo.get(this).find(q);
        if (exact != null && exact.word.equalsIgnoreCase(q)) return;
        List<GameWord> sug = WordRepo.get(this).suggest(q, 6);
        if (sug.isEmpty()) return;
        result.removeAllViews();
        LinearLayout c = card(WHITE);
        TextView t = Ui.text(this, "你是不是要找…", 13, MUTED);
        t.setGravity(Gravity.LEFT);
        c.addView(t);
        for (GameWord w : sug) {
            LinearLayout row = Ui.row(this);
            TextView left = Ui.text(this, w.word, 18, INK);
            left.setGravity(Gravity.LEFT);
            row.addView(left, Ui.lp(0, Ui.dp(this, 44), 1));
            TextView right = Ui.text(this, w.meaning == null ? "" : w.meaning, 12, MUTED);
            row.addView(right, Ui.lp(0, Ui.dp(this, 44), 1));
            row.setOnClickListener(v -> {
                fromWatcher = true;
                input.setText(w.word);
                input.setSelection(w.word.length());
                fromWatcher = false;
                doSearch(w.word);
            });
            c.addView(row);
        }
        result.addView(c);
    }

    private void doSearch(String raw) {
        String q = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (q.isEmpty()) { showWelcome(); return; }
        addRecent(q);
        GameWord w = WordRepo.get(this).find(q);
        if (w == null) { showMiss(q); return; }
        render(w, q);
        Speaker.get(this).setAccent(AppStore.accent(this));
        Speaker.get(this).say(w.word);
    }

    private void showMiss(String q) {
        result.removeAllViews();
        LinearLayout c = card(WHITE);
        c.addView(Ui.text(this, "🙈", 40, INK));
        c.addView(Ui.text(this, "词库里暂时没有 “" + q + "”", 16, INK));
        c.addView(Ui.text(this, "可以试试：去掉 -s / -ed / -ing 查原形；或者只输入前几个字母",
                12, MUTED));
        List<GameWord> sug = WordRepo.get(this).suggest(q, 8);
        if (!sug.isEmpty()) {
            TextView t = Ui.text(this, "相近的词", 12, MUTED);
            t.setGravity(Gravity.LEFT);
            c.addView(t);
            LinearLayout row = Ui.row(this);
            for (GameWord w : sug) {
                TextView chip = chip(w.word);
                chip.setOnClickListener(v -> {
                    fromWatcher = true;
                    input.setText(w.word);
                    input.setSelection(w.word.length());
                    fromWatcher = false;
                    doSearch(w.word);
                });
                row.addView(chip);
            }
            c.addView(row);
        }
        Button add = Ui.button(this, "➕ 把这个词加进我的词库，自己补意思", TEAL, INK, 14);
        add.setOnClickListener(v -> {
            List<String> one = new ArrayList<>();
            one.add(q);
            int n = WordRepo.get(this).addCustom(one);
            toast(n > 0 ? "已加入我的词库" : "这个词已经完全一样啦");
        });
        c.addView(add);
        result.addView(c);
    }

    private void render(GameWord w, String q) {
        result.removeAllViews();

        LinearLayout c = card(WHITE);
        TextView word = Ui.text(this, w.word, q.length() > 12 ? 26 : 36, INK);
        word.setTypeface(null, Typeface.BOLD);
        c.addView(word);
        c.addView(Ui.text(this, w.phonetic == null || w.phonetic.isEmpty()
                ? "音标暂缺 · 点下面听发音" : w.phonetic, 18, PURPLE));

        LinearLayout acts = Ui.row(this);
        acts.setGravity(Gravity.CENTER);
        Button us = Ui.button(this, "🔊 美式", CORAL, WHITE, 14);
        Button gb = Ui.button(this, "🔊 英式", 0xFF60A5FA, WHITE, 14);
        Button slow = Ui.button(this, "🐢 慢读", TEAL, INK, 14);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1);
        bp.setMargins(Ui.dp(this, 3), Ui.dp(this, 4), Ui.dp(this, 3), Ui.dp(this, 4));
        us.setLayoutParams(bp);
        gb.setLayoutParams(bp);
        slow.setLayoutParams(bp);
        us.setOnClickListener(v -> {
            AppStore.setAccent(this, 0);
            Speaker.get(this).setAccent(0);
            Speaker.get(this).say(w.word);
        });
        gb.setOnClickListener(v -> {
            AppStore.setAccent(this, 1);
            Speaker.get(this).setAccent(1);
            Speaker.get(this).say(w.word);
        });
        slow.setOnClickListener(v -> {
            Speaker.get(this).say(w.word);
            android.os.Handler h = new android.os.Handler(getMainLooper());
            h.postDelayed(() -> Speaker.get(this).say(w.word), 1500);
        });
        acts.addView(us); acts.addView(gb); acts.addView(slow);
        c.addView(acts);

        LinearLayout mean = Ui.row(this);
        mean.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        TextView label = Ui.text(this, "意思", 13, MUTED);
        label.setGravity(Gravity.LEFT);
        mean.addView(label, Ui.lp(Ui.dp(this, 44), ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        TextView mv = Ui.text(this, w.meaning == null || w.meaning.isEmpty() ? "（暂时没有释义）" : w.meaning,
                18, CORAL);
        mv.setGravity(Gravity.LEFT);
        mv.setTypeface(null, Typeface.BOLD);
        mean.addView(mv, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        c.addView(mean);

        String[] ex = WordRepo.get(this).example(w);
        LinearLayout exBox = Ui.col(this);
        exBox.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        Ui.round(exBox, 0xFFF7F3FA, 12);
        TextView exLabel = Ui.text(this, "例句", 12, MUTED);
        exLabel.setGravity(Gravity.LEFT);
        exBox.addView(exLabel);
        TextView exEn = Ui.text(this, ex[0], 17, INK);
        exEn.setGravity(Gravity.LEFT);
        exBox.addView(exEn);
        if (ex[1] != null && !ex[1].isEmpty()) {
            TextView exZh = Ui.text(this, ex[1], 13, MUTED);
            exZh.setGravity(Gravity.LEFT);
            exBox.addView(exZh);
        }
        Button readEx = Ui.button(this, "🔊 读例句", TEAL, INK, 13);
        readEx.setOnClickListener(v -> Speaker.get(this).say(ex[0]));
        exBox.addView(readEx);
        c.addView(exBox);

        // 拆词记忆：能拆出 2 块以上才显示
        List<WordBreak.Part> parts = WordBreak.parts(w.word);
        if (parts.size() >= 2) {
            LinearLayout sp = Ui.col(this);
            sp.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            Ui.round(sp, 0xFFFFF6E0, 12);
            TextView t1 = Ui.text(this, "✂️ 拆开记：", 12, MUTED);
            t1.setGravity(Gravity.LEFT);
            sp.addView(t1);
            TextView f = Ui.text(this, WordBreak.formula(w.word), 17, INK);
            f.setGravity(Gravity.LEFT);
            sp.addView(f);
            String notes = WordBreak.notes(w.word);
            if (!notes.isEmpty()) {
                TextView nt = Ui.text(this, notes, 12, MUTED);
                nt.setGravity(Gravity.LEFT);
                sp.addView(nt);
            }
            Button play = Ui.button(this, "🧩 去玩「拆词小工匠」", 0xFFF0E9FF, INK, 13);
            play.setOnClickListener(v -> {
                Intent i = new Intent(this, GameActivity.class);
                i.putExtra("game", "split");
                startActivity(i);
            });
            sp.addView(play);
            c.addView(sp);
        }

        c.addView(Ui.text(this, "📚 " + WordRepo.get(this).where(w), 12, MUTED));
        result.addView(c);

        LinearLayout actions = card(TEAL);
        Button add = Ui.button(this, "➕ 加进我的词库，用这个词玩游戏", TEAL, INK, 14);
        add.setOnClickListener(v -> {
            int n = WordRepo.get(this).addCustom(java.util.Collections.singletonList(w.word));
            toast(n > 0 ? "已加入我的词库，训练词库也切过来了" : "我的词库里已经有这个词了");
        });
        actions.addView(add);
        result.addView(actions);
    }

    private LinearLayout card(int bg) {
        LinearLayout c = Ui.col(this);
        Ui.round(c, bg, 20);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, 10);
        c.setLayoutParams(p);
        return c;
    }

    private void drawRecent(LinearLayout bar) {
        bar.removeAllViews();
        List<String> recent = recent();
        if (recent.isEmpty()) return;
        TextView l = Ui.text(this, "最近：", 12, MUTED);
        bar.addView(l);
        for (String r : recent) {
            TextView chip = chip(r);
            chip.setOnClickListener(v -> {
                fromWatcher = true;
                input.setText(r);
                input.setSelection(r.length());
                fromWatcher = false;
                doSearch(r);
            });
            bar.addView(chip);
        }
    }

    private List<String> recent() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(AppStore.get(this, "recent_query", "[]"));
            for (int i = 0; i < a.length() && i < 6; i++) out.add(a.optString(i));
        } catch (Exception ignored) {}
        return out;
    }

    private void addRecent(String word) {
        List<String> list = recent();
        list.remove(word);
        list.add(0, word);
        while (list.size() > 6) list.remove(list.size() - 1);
        JSONArray a = new JSONArray();
        for (String s : list) a.put(s);
        AppStore.set(this, "recent_query", a.toString());
    }
}
