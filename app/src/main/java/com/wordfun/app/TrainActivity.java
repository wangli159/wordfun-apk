package com.wordfun.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 针对性训练：独立入口，单独上传 / 设置训练词汇与训练句子。
 * 这里存进去的词和句子与「导入词库」共用一份，导入一次所有游戏通用。
 */
public class TrainActivity extends Activity {

    private static final int INK = 0xFF2F2A41, MUTED = 0xFF8B879C;
    private static final int CORAL = 0xFFFF6B6B, PAPER = 0xFFFFF9F2, WHITE = 0xFFFFFFFF;
    private static final int TEAL = 0xFF4ECDC4, PURPLE = 0xFFA78BFA, AMBER = 0xFFFFD166;

    private LinearLayout area;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(PAPER);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 24));

        LinearLayout head = Ui.row(this);
        TextView back = Ui.text(this, "<", 24, INK);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setOnClickListener(v -> finish());
        head.addView(back, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40), 0));
        TextView title = Ui.text(this, "针对性训练", 19, INK);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title, Ui.lp(0, Ui.dp(this, 40), 1));
        root.addView(head);

        ScrollView scroll = new ScrollView(this);
        area = Ui.col(this);
        scroll.addView(area, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        build();
    }

    private void build() {
        area.removeAllViews();
        final WordRepo repo = WordRepo.get(this);
        int wc = repo.custom().size();
        int sc = repo.customSentences().size();

        LinearLayout summary = card(0xFFEFE7FF);
        summary.addView(Ui.text(this, "🎯 当前训练内容", 15, INK));
        summary.addView(Ui.text(this, wc + " 个单词 · " + sc + " 个句子", 12, MUTED));
        summary.addView(Ui.text(this, wc == 0
                ? "还没有训练词汇，下面粘贴或从词库导入即可"
                : "这些内容所有小游戏和训练项都会自动用上", 11, MUTED));
        area.addView(summary);

        /* ---------- 训练词汇 ---------- */
        LinearLayout c1 = card(WHITE);
        c1.addView(Ui.text(this, "① 训练词汇", 15, INK));
        c1.addView(Ui.text(this, "每行一个，格式：英文 空格 中文。没有中文也能拼写，但做不了英译汉",
                11, MUTED));

        final EditText wordIn = new EditText(this);
        wordIn.setHint("apple 苹果\nbanana 香蕉\nruler 尺子");
        wordIn.setMinLines(4);
        wordIn.setGravity(Gravity.TOP | Gravity.LEFT);
        wordIn.setTextSize(15);
        Ui.round(wordIn, 0xFFF7F3FA, 12);
        wordIn.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        c1.addView(wordIn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));

        final TextView wordFeed = Ui.text(this, "", 12, MUTED);
        wordFeed.setGravity(Gravity.LEFT);
        c1.addView(wordFeed);

        Button addWords = Ui.button(this, "加入训练词库", CORAL, WHITE, 14);
        addWords.setOnClickListener(v -> {
            String t = wordIn.getText().toString();
            if (TextUtils.isEmpty(t.trim())) { toast("请先粘贴或输入单词"); return; }
            List<String[]> pairs = parsePairs(t);
            if (pairs.isEmpty()) { toast("没有识别到英文单词"); return; }
            int n = WordRepo.get(this).addCustomPairs(pairs);
            toast(n > 0 ? "已加入 " + n + " 个单词，所有游戏通用" : "这些词已经在词库里了");
            wordIn.setText("");
            build();
        });
        c1.addView(addWords);

        Button fromBook = Ui.button(this, "从人教版教材 / 拍照 导入", 0xFFE4F9F7, INK, 14);
        fromBook.setOnClickListener(v -> startActivity(new Intent(this, ImportActivity.class)));
        c1.addView(fromBook);

        if (wc > 0) {
            Button clearWords = Ui.button(this, "清空训练词库（" + wc + " 个）", 0xFFFFF0F0, 0xFF9A4A4A, 13);
            clearWords.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("确定清空训练词库？")
                    .setMessage("会删掉全部 " + wc + " 个导入的单词，训练句子会保留")
                    .setPositiveButton("确定清空", (dlg, which) -> {
                        WordRepo.get(this).clearCustom();
                        toast("训练词库已清空");
                        build();
                    })
                    .setNegativeButton("取消", null).show());
            c1.addView(clearWords);
        }
        area.addView(c1);

        /* ---------- 训练句子 ---------- */
        LinearLayout c2 = card(WHITE);
        c2.addView(Ui.text(this, "② 训练句子", 15, INK));
        c2.addView(Ui.text(this, "每行一句，可带中文意思：英文句子 | 中文。"
                + "语法小侦探会从这些句子挖空，并整句朗读", 11, MUTED));

        final EditText sentIn = new EditText(this);
        sentIn.setHint("He goes to school every day. | 他每天去上学。\n"
                + "Look! The cat is sleeping on the sofa.");
        sentIn.setMinLines(4);
        sentIn.setGravity(Gravity.TOP | Gravity.LEFT);
        sentIn.setTextSize(15);
        Ui.round(sentIn, 0xFFF7F3FA, 12);
        sentIn.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        c2.addView(sentIn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 140)));

        final TextView sentFeed = Ui.text(this, "", 12, MUTED);
        sentFeed.setGravity(Gravity.LEFT);
        c2.addView(sentFeed);

        Button addSents = Ui.button(this, "保存训练句子", PURPLE, WHITE, 14);
        addSents.setOnClickListener(v -> {
            String t = sentIn.getText().toString();
            if (TextUtils.isEmpty(t.trim())) { toast("请先输入英文句子"); return; }
            List<String[]> sents = parseSentences(t);
            if (sents.isEmpty()) { toast("没有识别到英文句子"); return; }
            int n = WordRepo.get(this).addSentences(sents);
            toast(n > 0 ? "已保存 " + n + " 个句子" : "这些句子已经保存过了");
            sentIn.setText("");
            build();
        });
        c2.addView(addSents);

        if (sc > 0) {
            c2.addView(Ui.text(this, "已保存的句子（点句子朗读，点右边删除）", 11, MUTED));
            List<String[]> list = repo.customSentences();
            for (int i = 0; i < list.size() && i < 12; i++) {
                final int idx = i;
                final String sentText = list.get(i)[0];
                LinearLayout r = Ui.row(this);
                TextView s = Ui.text(this, "🔊 " + sentText, 12, INK);
                s.setGravity(Gravity.LEFT);
                s.setOnClickListener(v -> Speaker.get(this).say(sentText));
                r.addView(s, Ui.lp(0, Ui.dp(this, 36), 1));
                Button del = Ui.textButton(this, "删除");
                del.setTextColor(CORAL);
                del.setOnClickListener(v -> { WordRepo.get(this).removeSentence(idx); build(); });
                r.addView(del, Ui.lp(Ui.dp(this, 52), Ui.dp(this, 36), 0));
                c2.addView(r);
            }
            if (list.size() > 12)
                c2.addView(Ui.text(this, "…… 还有 " + (list.size() - 12) + " 句", 11, MUTED));
            Button clearSents = Ui.button(this, "清空训练句子（" + sc + " 句）", 0xFFFFF0F0, 0xFF9A4A4A, 13);
            clearSents.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("确定清空训练句子？")
                    .setMessage("会删掉全部 " + sc + " 个句子，单词会保留")
                    .setPositiveButton("确定清空", (dlg, which) -> {
                        WordRepo.get(this).clearSentences();
                        toast("训练句子已清空");
                        build();
                    })
                    .setNegativeButton("取消", null).show());
            c2.addView(clearSents);
        }
        area.addView(c2);

        /* ---------- 选择题型开始 ---------- */
        LinearLayout c3 = card(WHITE);
        c3.addView(Ui.text(this, "③ 选一个玩法开始训练", 15, INK));
        c3.addView(Ui.text(this, "全部使用上面这份词汇和句子", 11, MUTED));
        area.addView(c3);

        LinearLayout grid = Ui.col(this);
        int cols = getResources().getConfiguration().screenWidthDp >= 600 ? 4 : 2;
        List<WordData.GameDef> gs = java.util.Arrays.asList(WordData.GAMES);
        for (int i = 0; i < gs.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, gs.size()); j++) {
                final WordData.GameDef g = gs.get(j);
                LinearLayout t = Ui.col(this);
                Ui.round(t, 0xFFF7F3FA, 16);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 92), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                t.setLayoutParams(p);
                t.addView(Ui.text(this, g.emoji, 24, INK));
                TextView n = Ui.text(this, g.name, 12, INK);
                n.setTypeface(null, Typeface.BOLD);
                t.addView(n);
                t.addView(Ui.text(this, g.desc, 9, MUTED));
                t.setOnClickListener(v -> startGame(g.id));
                row.addView(t);
            }
            grid.addView(row);
        }
        area.addView(grid);

        Button quick = Ui.button(this, "🎯 直接开始针对性训练（英译汉）", CORAL, WHITE, 14);
        quick.setOnClickListener(v -> startGame("e2c"));
        area.addView(quick);
    }

    private void startGame(String id) {
        if (WordRepo.get(this).custom().isEmpty() && WordRepo.get(this).customSentences().isEmpty()) {
            toast("先在上面加入训练词汇或句子吧");
            return;
        }
        if (!WordRepo.get(this).custom().isEmpty()) AppStore.setTrainSource(this, "custom");
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra("game", id);
        startActivity(i);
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

    /** 解析「英文 中文」，也支持纯英文列表（与导入页保持一致）。 */
    private List<String[]> parsePairs(String text) {
        List<String[]> out = new ArrayList<>();
        if (text == null) return out;
        String[] lines = text.split("[\\r\\n]+");
        for (String line : lines) {
            String s = line.trim().replaceAll("^[-•*\\d.\\s]+", "");
            if (s.isEmpty()) continue;
            boolean hasChinese = s.matches(".*[\\u4e00-\\u9fa5].*");
            if (hasChinese) {
                java.util.regex.Matcher em = java.util.regex.Pattern
                        .compile("^([A-Za-z][A-Za-z' -]{0,39}?)(?:[\\t,，:：=]+|\\s{2,}|\\s+|$)")
                        .matcher(s);
                if (em.find()) {
                    String word = em.group(1).trim();
                    String meaning = s.substring(em.end())
                            .replaceAll("^[-—:：=,\\s]+", "").trim();
                    if (word.matches("[A-Za-z][A-Za-z' -]{0,39}"))
                        out.add(new String[]{word, meaning});
                }
            } else {
                for (String part : s.split("[\\s,;，；]+")) {
                    String w = part.replaceAll("[^A-Za-z'-]", "");
                    if (w.matches("[A-Za-z][A-Za-z'-]{0,39}")) out.add(new String[]{w, ""});
                }
            }
        }
        return out;
    }

    /** 解析训练句子：支持「英文 | 中文」「英文\\t中文」或纯英文。 */
    private List<String[]> parseSentences(String text) {
        List<String[]> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("[\\r\\n]+")) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            String en = s, zh = "";
            int cut = -1;
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch >= 0x4E00 && ch <= 0x9FA5) { cut = i; break; }
            }
            if (cut > 0) {
                en = s.substring(0, cut);
                zh = s.substring(cut);
            } else if (cut == 0) {
                continue;   // 整行中文，没有英文句子
            }
            en = en.replaceAll("[|｜\\t]+", " ").replaceAll("\\s+", " ").trim();
            en = en.replaceAll("^[-—:：=,\\s]+", "").trim();
            zh = zh.replaceAll("^[-—:：=|｜\\s]+", "").trim();
            if (!en.matches(".*[A-Za-z].*")) continue;
            if (en.length() < 3) continue;
            out.add(new String[]{en, zh});
        }
        return out;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
