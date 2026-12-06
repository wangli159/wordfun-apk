package com.wordfun.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** 五款小游戏：词库来自用户选择的教材 / 自定义词库。 */
public class GameActivity extends Activity {

    private static final int INK = 0xFF2F2A41, MUTED = 0xFF8B879C;
    private static final int CORAL = 0xFFFF6B6B, PAPER = 0xFFFFF9F2, WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF43C77A;
    private static final Random RND = new Random();

    private LinearLayout area;
    private TextView status;
    private String gameId;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable delayed, whackTick;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private List<GameWord> pool = new ArrayList<>();

    private int correct = 0, round = 1, total = 5;
    private boolean answered = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gameId = getIntent().getStringExtra("game");
        if (gameId == null) gameId = "flip";

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(PAPER);
        root.setPadding(Ui.dp(this, pad()), Ui.dp(this, 10), Ui.dp(this, pad()), Ui.dp(this, 24));
        LinearLayout head = Ui.row(this);
        TextView back = Ui.text(this, "‹", 24, INK);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setOnClickListener(v -> finish());
        head.addView(back, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40), 0));
        String name = "小游戏";
        for (WordData.GameDef g : WordData.GAMES) if (g.id.equals(gameId)) name = g.name;
        TextView title = Ui.text(this, name, 19, INK);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, Ui.lp(0, Ui.dp(this, 40), 1));
        root.addView(head);

        status = Ui.text(this, "", 12, MUTED);
        status.setGravity(Gravity.LEFT);
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        area = Ui.col(this);
        scroll.addView(area, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        pool = WordRepo.get(this).wordsFor(AppStore.trainSource(this));
        if (pool.isEmpty()) pool = WordRepo.get(this).builtin();
        setStatus("训练词库：" + sourceName() + " · " + pool.size() + " 词");

        tts = new TextToSpeech(this, s -> {
            ttsReady = s == TextToSpeech.SUCCESS;
            if (ttsReady) {
                int r = tts.setLanguage(AppStore.accent(this) == 1 ? Locale.UK : Locale.US);
                if (r != TextToSpeech.LANG_AVAILABLE) tts.setLanguage(Locale.US);
            }
        });

        switch (gameId) {
            case "listen": setupListen(); break;
            case "spell": setupSpell(); break;
            case "grammar": setupGrammar(); break;
            case "whack": setupWhack(); break;
            case "e2c": setupE2C(); break;
            case "c2e": setupC2E(); break;
            default: setupFlip(); break;
        }
    }

    private int pad() { return getResources().getConfiguration().screenWidthDp >= 600 ? 26 : 16; }
    private boolean tablet() { return getResources().getConfiguration().screenWidthDp >= 600; }
    private String sourceName() {
        String s = AppStore.trainSource(this);
        if ("builtin".equals(s)) return "趣味内置词";
        if ("custom".equals(s)) return "我的导入词";
        if ("all".equals(s)) return "全部教材词";
        if ("primary".equals(s)) return "小学 PEP";
        if ("junior".equals(s)) return "初中新目标";
        if ("senior".equals(s)) return "高中 2019";
        for (WordRepo.Book b : WordRepo.get(this).books()) if (b.id.equals(s)) return b.title;
        return "教材词库";
    }

    private void say(String text) {
        if (ttsReady && tts != null) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wordfun");
    }
    private void clearDelayed() { if (delayed != null) { handler.removeCallbacks(delayed); delayed = null; } }
    private void later(Runnable r, long ms) { clearDelayed(); delayed = r; handler.postDelayed(r, ms); }
    private void setStatus(String s) { status.setText(s); }

    private static String repeat(String s, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(s);
        return b.toString();
    }

    private List<GameWord> pickWords(int n) {
        List<GameWord> src = new ArrayList<>(pool);
        Collections.shuffle(src, RND);
        return new ArrayList<>(src.subList(0, Math.min(n, src.size())));
    }

    /** 选出有中文意思的词（翻译题必须有释义），不足 then 用内置词补齐。 */
    private List<GameWord> meaningfulPool() {
        List<GameWord> out = new ArrayList<>();
        for (GameWord w : pool) {
            if (w.meaning != null && !w.meaning.trim().isEmpty()) out.add(w);
        }
        if (out.size() < 4) {
            for (GameWord w : WordRepo.get(this).builtin()) {
                if (w.meaning != null && !w.meaning.trim().isEmpty() && !out.contains(w)) out.add(w);
            }
        }
        return out;
    }

    /** 从池子里取 n 个「意思互不相同」的词，保证选择题只有一个正确答案。 */
    private List<GameWord> pickDistinct(int n) {
        List<GameWord> src = meaningfulPool();
        Collections.shuffle(src, RND);
        List<GameWord> out = new ArrayList<>();
        for (GameWord w : src) {
            boolean dup = false;
            for (GameWord x : out) {
                if (x.meaning.equals(w.meaning) || x.word.equalsIgnoreCase(w.word)) { dup = true; break; }
            }
            if (!dup) out.add(w);
            if (out.size() == n) break;
        }
        return out;
    }

    private LinearLayout qcard() {
        LinearLayout c = Ui.col(this);
        Ui.round(c, WHITE, 22);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, 10);
        c.setLayoutParams(p);
        return c;
    }

    private void finishGame(int c, int t) {
        int stars = Math.max(1, Math.min(5, c + (c >= t ? 1 : 0)));
        AppStore.addStars(this, stars);
        AppStore.addCorrect(this, c);
        new AlertDialog.Builder(this)
                .setTitle(c >= t ? "满分！太厉害啦！" : "完成啦！")
                .setMessage("答对 " + c + "/" + t + " 题 · 获得 " + stars + " 颗星星\n"
                        + repeat("⭐", stars))
                .setPositiveButton("再玩一次", (d, w) -> recreate())
                .setNegativeButton("返回", (d, w) -> finish())
                .setCancelable(false).show();
    }

    /* ---------------- 1. 记忆翻翻乐 ---------------- */
    private String[] flipText, flipKey, flipRef;
    private boolean[] flipMatched, flipOpen = new boolean[8];
    private int first = -1, matches = 0;
    private boolean flipLock = false;

    private void setupFlip() {
        List<GameWord> use = new ArrayList<>();
        for (GameWord w : pool) if (w.meaning != null && !w.meaning.isEmpty()) use.add(w);
        if (use.size() < 4) use = pool;
        List<GameWord> four = new ArrayList<>();
        List<GameWord> shuffled = new ArrayList<>(use);
        Collections.shuffle(shuffled, RND);
        for (GameWord w : shuffled) {
            if (!four.contains(w)) four.add(w);
            if (four.size() == 4) break;
        }
        // 词库不足 4 个（例如只导入了 1~2 个词）时用内置词补齐，避免下标越界
        if (four.size() < 4) {
            List<GameWord> extra = new ArrayList<>(WordRepo.get(this).builtin());
            Collections.shuffle(extra, RND);
            for (GameWord w : extra) {
                if (w.meaning == null || w.meaning.isEmpty()) continue;
                boolean dup = false;
                for (GameWord x : four) if (x.word.equalsIgnoreCase(w.word)) { dup = true; break; }
                if (dup) continue;
                four.add(w);
                if (four.size() == 4) break;
            }
        }
        flipText = new String[8]; flipKey = new String[8]; flipRef = new String[8];
        flipMatched = new boolean[8]; flipOpen = new boolean[8];
        List<String[]> cards = new ArrayList<>();
        for (GameWord w : four) {
            cards.add(new String[]{"W", w.word, w.word});
            cards.add(new String[]{"M", w.meaning, w.word});
        }
        // 极端情况下不足 8 张时循环补齐，保证数组不会越界
        while (cards.size() < 8 && !cards.isEmpty()) cards.add(cards.get(cards.size() % cards.size()));
        Collections.shuffle(cards, RND);
        for (int i = 0; i < 8; i++) {
            flipKey[i] = cards.get(i)[0];
            flipText[i] = cards.get(i)[1];
            flipRef[i] = cards.get(i)[2];
        }
        first = -1; matches = 0; flipLock = false;
        setStatus("训练词库：" + sourceName() + " · 找到 4 对");
        drawFlip();
    }

    private void drawFlip() {
        area.removeAllViews();
        int cols = tablet() ? 8 : 4;
        LinearLayout grid = Ui.col(this);
        int rows = 8 / cols;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = Ui.row(this);
            for (int c = 0; c < cols; c++) {
                final int i = r * cols + c;
                Button b = new Button(this);
                b.setText(flipMatched[i] || flipOpen[i] ? flipText[i] : "❓");
                b.setTextSize(13);
                b.setAllCaps(false);
                Ui.round(b, flipMatched[i] ? GREEN : (flipOpen[i] ? 0xFFA78BFA : 0xFFF1EBF8), 12);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 74), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                final Button bb = b;
                b.setOnClickListener(v -> flipClick(i, bb));
                row.addView(b);
            }
            grid.addView(row);
        }
        area.addView(grid);
    }

    private void flipClick(int i, Button b) {
        if (flipLock || flipMatched[i] || flipOpen[i]) return;
        flipOpen[i] = true;
        b.setText(flipText[i]);
        Ui.round(b, 0xFFA78BFA, 12);
        if (first < 0) { first = i; return; }
        int a = first; first = -1;
        // 同一单词的「英文卡」和「中文卡」配对；用的就是发牌时记录的归属词，
        // 即使补了内置词也不会误判。
        boolean ok = flipRef[a] != null && flipRef[a].equals(flipRef[i])
                && !flipKey[a].equals(flipKey[i]);
        if (ok) {
            flipMatched[a] = true; flipMatched[i] = true; matches++;
            String spoken = flipText[a].matches("[A-Za-z' -]+") ? flipText[a] : flipText[i];
            say(spoken);
            setStatus("配对成功！已找到 " + matches + "/4 对");
            drawFlip();
            if (matches == 4) later(() -> finishGame(4, 4), 600);
        } else {
            flipLock = true;
            setStatus("不是一对，再看看～");
            later(() -> {
                flipOpen[a] = false; flipOpen[i] = false; flipLock = false;
                setStatus("训练词库：" + sourceName() + " · 找到 4 对");
                drawFlip();
            }, 850);
        }
    }

    /* ---------------- 2. 听音抢答 ---------------- */
    private GameWord listenWord;
    private List<GameWord> listenOptions;

    private void setupListen() { correct = 0; round = 1; total = 6; nextListen(); }

    private void nextListen() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> four = pickWords(4);
        listenWord = four.get(0);
        listenOptions = new ArrayList<>(four);
        Collections.shuffle(listenOptions, RND);
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "🎧", 42, INK));
        Button sp = Ui.button(this, "🔊 再听一遍", CORAL, WHITE, 16);
        sp.setOnClickListener(v -> say(listenWord.word));
        c.addView(sp);
        String hint = listenWord.meaning == null || listenWord.meaning.isEmpty()
                ? "听发音，选出正确的单词" : "“" + listenWord.meaning + "” 是哪个单词？";
        c.addView(Ui.text(this, hint, 17, INK));

        int cols = tablet() ? 4 : 2;
        for (int i = 0; i < listenOptions.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, listenOptions.size()); j++) {
                final GameWord w = listenOptions.get(j);
                Button b = Ui.button(this, w.word, 0xFFF3EFF8, INK, 14);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                b.setOnClickListener(v -> answerListen(b, w));
                row.addView(b);
            }
            c.addView(row);
        }
        area.removeAllViews(); area.addView(c);
        later(() -> say(listenWord.word), 350);
    }

    private void answerListen(Button b, GameWord w) {
        if (answered) return;
        answered = true;
        boolean ok = w.word.equals(listenWord.word);
        Ui.round(b, ok ? GREEN : CORAL, 14);
        b.setTextColor(WHITE);
        if (ok) correct++;
        later(() -> { round++; nextListen(); }, 1200);
    }

    /* ---------------- 3. 字母拼拼乐 ---------------- */
    private String spellAnswer;
    private StringBuilder spellFilled;
    private List<Character> spellLetters;

    private void setupSpell() { correct = 0; round = 1; total = 5; nextSpell(); }

    private void nextSpell() {
        if (round > total) { finishGame(correct, total); return; }
        GameWord w = pickWords(1).get(0);
        spellAnswer = w.word.replaceAll("[^A-Za-z]", "");
        if (spellAnswer.isEmpty()) spellAnswer = "word";
        spellFilled = new StringBuilder();
        spellLetters = new ArrayList<>();
        for (char ch : spellAnswer.toCharArray()) spellLetters.add(ch);
        Collections.shuffle(spellLetters, RND);
        answered = false;
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, w.emoji == null ? "📚" : w.emoji, 46, INK));
        c.addView(Ui.text(this, "“" + (w.meaning == null ? w.word : w.meaning) + "” 的英文怎么拼？", 14, MUTED));
        final TextView slots = Ui.text(this, "", 23, INK);
        slots.setTypeface(null, android.graphics.Typeface.BOLD);
        c.addView(slots);
        int cols = tablet() ? 10 : 7;
        List<Button> bs = new ArrayList<>();
        for (int i = 0; i < spellLetters.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER);
            for (int j = i; j < Math.min(i + cols, spellLetters.size()); j++) {
                final int idx = j;
                Button b = new Button(this);
                b.setText(String.valueOf(spellLetters.get(j)));
                b.setTextSize(17); b.setAllCaps(false);
                Ui.round(b, 0xFFF1EBF8, 12);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 44));
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                b.setOnClickListener(v -> {
                    if (answered || spellFilled.length() >= spellAnswer.length()) return;
                    spellFilled.append(spellLetters.get(idx));
                    b.setEnabled(false);
                    refreshSlots(slots);
                });
                row.addView(b); bs.add(b);
            }
            c.addView(row);
        }
        Button undo = Ui.button(this, "撤销一个", 0xFFF3EFF8, INK, 13);
        undo.setOnClickListener(v -> {
            if (answered || spellFilled.length() == 0) return;
            spellFilled.deleteCharAt(spellFilled.length() - 1);
            for (Button b : bs) b.setEnabled(true);
            refreshSlots(slots);
        });
        c.addView(undo);
        Button check = Ui.button(this, "检查一下 ✅", CORAL, WHITE, 14);
        check.setOnClickListener(v -> {
            if (answered) return;
            if (spellFilled.length() < spellAnswer.length()) { setStatus("还有空格没填满哦～"); return; }
            answered = true;
            boolean ok = spellFilled.toString().equals(spellAnswer);
            if (ok) correct++;
            setStatus(ok ? "✅ 拼对啦！" + spellAnswer : "❌ 正确拼写：" + spellAnswer);
            say(spellAnswer);
            later(() -> { round++; nextSpell(); }, 1400);
        });
        c.addView(check);
        area.removeAllViews(); area.addView(c);
        refreshSlots(slots);
    }

    private void refreshSlots(TextView slots) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < spellAnswer.length(); i++)
            s.append(i < spellFilled.length() ? spellFilled.charAt(i) : "_").append(' ');
        slots.setText(s.toString());
    }

    /* ---------------- 4. 语法小侦探 ---------------- */
    private WordData.GrammarQ gq;
    private List<WordData.GrammarQ> grammarQs;

    private void setupGrammar() {
        correct = 0; round = 1; total = 5;
        grammarQs = new ArrayList<>(java.util.Arrays.asList(WordData.GRAMMAR));
        // 用户导入的词也生成冠词题，让语法训练针对自己的词库
        List<GameWord> src = new ArrayList<>(pool);
        Collections.shuffle(src, RND);
        for (GameWord w : src) {
            if (grammarQs.size() >= WordData.GRAMMAR.length + 5) break;
            String word = w.word == null ? "" : w.word.trim().toLowerCase();
            if (!word.matches("[a-z][a-z'-]{1,20}")) continue;
            boolean vowel = "aeiou".indexOf(word.charAt(0)) >= 0;
            String correctArt = vowel ? "an" : "a";
            String wrongArt = vowel ? "a" : "an";
            List<String> opts = new ArrayList<>();
            opts.add(correctArt); opts.add(wrongArt); opts.add("the");
            Collections.shuffle(opts, RND);
            int answer = opts.indexOf(correctArt);
            grammarQs.add(new WordData.GrammarQ("It is ___ " + word + ".",
                    opts.toArray(new String[0]), answer,
                    vowel ? word + " 以元音音素开头，用 an。" : word + " 以辅音音素开头，用 a。"));
        }
        nextGrammar();
    }

    private void nextGrammar() {
        if (round > total) { finishGame(correct, total); return; }
        List<WordData.GrammarQ> qs = new ArrayList<>(grammarQs);
        Collections.shuffle(qs, RND);
        gq = qs.get(0);
        answered = false;
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");
        LinearLayout c = qcard();
        c.addView(Ui.text(this, "🔍", 40, INK));
        TextView q = Ui.text(this, gq.q, 17, INK);
        q.setTypeface(null, android.graphics.Typeface.BOLD);
        q.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12));
        c.addView(q);
        List<Button> bs = new ArrayList<>();
        for (int i = 0; i < gq.options.length; i++) {
            final int idx = i;
            Button b = Ui.button(this, gq.options[i], 0xFFF3EFF8, INK, 15);
            b.setOnClickListener(v -> answerGrammar(idx, bs));
            bs.add(b); c.addView(b);
        }
        area.removeAllViews(); area.addView(c);
    }

    private void answerGrammar(int i, List<Button> bs) {
        if (answered) return;
        answered = true;
        boolean ok = i == gq.answer;
        if (ok) correct++;
        Ui.round(bs.get(i), ok ? GREEN : CORAL, 14);
        bs.get(i).setTextColor(WHITE);
        if (!ok) { Ui.round(bs.get(gq.answer), GREEN, 14); bs.get(gq.answer).setTextColor(WHITE); }
        setStatus((ok ? "✅ 答对啦！" : "❌ 正确答案：" + gq.options[gq.answer]) + "  " + gq.tip);
        later(() -> { round++; nextGrammar(); }, 1800);
    }

    /* ---------------- 6. 英译汉挑战 ---------------- */
    private GameWord e2cWord;
    private List<GameWord> e2cOptions;

    private void setupE2C() { correct = 0; round = 1; total = 6; nextE2C(); }

    private void nextE2C() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> four = pickDistinct(4);
        if (four.size() < 4) { finishGame(correct, round - 1); return; }
        e2cWord = four.get(0);
        e2cOptions = new ArrayList<>(four);
        Collections.shuffle(e2cOptions, RND);
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "🌏 看英文，选中文意思", 13, MUTED));
        TextView en = Ui.text(this, e2cWord.word, 28, INK);
        en.setTypeface(null, android.graphics.Typeface.BOLD);
        c.addView(en);
        if (e2cWord.phonetic != null && !e2cWord.phonetic.isEmpty())
            c.addView(Ui.text(this, e2cWord.phonetic, 12, MUTED));
        Button sp = Ui.button(this, "🔊 听发音", CORAL, WHITE, 13);
        sp.setOnClickListener(v -> say(e2cWord.word));
        c.addView(sp);

        int cols = tablet() ? 2 : 1;
        final List<Button> btns = new ArrayList<>();
        final List<GameWord> opts = new ArrayList<>(e2cOptions);
        for (int i = 0; i < e2cOptions.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, e2cOptions.size()); j++) {
                final GameWord w = e2cOptions.get(j);
                Button b = Ui.button(this, w.meaning, 0xFFF3EFF8, INK, 15);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                b.setOnClickListener(v -> answerTranslate(b, w, e2cWord, true, true, btns, opts));
                btns.add(b);
                row.addView(b);
            }
            c.addView(row);
        }
        area.removeAllViews(); area.addView(c);
        later(() -> say(e2cWord.word), 300);
    }

    /* ---------------- 7. 汉译英挑战 ---------------- */
    private GameWord c2eWord;
    private List<GameWord> c2eOptions;

    private void setupC2E() { correct = 0; round = 1; total = 6; nextC2E(); }

    private void nextC2E() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> four = pickDistinct(4);
        if (four.size() < 4) { finishGame(correct, round - 1); return; }
        c2eWord = four.get(0);
        c2eOptions = new ArrayList<>(four);
        Collections.shuffle(c2eOptions, RND);
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "🈶 看中文，选英文单词", 13, MUTED));
        TextView zh = Ui.text(this, c2eWord.meaning, 24, INK);
        zh.setTypeface(null, android.graphics.Typeface.BOLD);
        c.addView(zh);

        int cols = tablet() ? 2 : 1;
        final List<Button> btns = new ArrayList<>();
        final List<GameWord> opts = new ArrayList<>(c2eOptions);
        for (int i = 0; i < c2eOptions.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, c2eOptions.size()); j++) {
                final GameWord w = c2eOptions.get(j);
                Button b = Ui.button(this, w.word, 0xFFF3EFF8, INK, 16);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                b.setOnClickListener(v -> answerTranslate(b, w, c2eWord, false, false, btns, opts));
                btns.add(b);
                row.addView(b);
            }
            c.addView(row);
        }
        area.removeAllViews(); area.addView(c);
    }

    /** 翻译题统一判分：答错时通过「选项按钮 → 词条」映射精确高亮正确答案。 */
    private void answerTranslate(Button b, GameWord chosen, GameWord target,
                                 boolean speakOnAnswer, boolean isE2C,
                                 List<Button> btns, List<GameWord> opts) {
        if (answered) return;
        answered = true;
        boolean ok = target.word.equalsIgnoreCase(chosen.word);
        Ui.round(b, ok ? GREEN : CORAL, 14);
        b.setTextColor(WHITE);
        if (ok) correct++;
        if (!ok) {
            for (int i = 0; i < opts.size() && i < btns.size(); i++) {
                if (opts.get(i).word.equalsIgnoreCase(target.word)) {
                    Ui.round(btns.get(i), GREEN, 14);
                    btns.get(i).setTextColor(WHITE);
                    break;
                }
            }
        }
        if (speakOnAnswer) say(target.word);
        setStatus(ok ? "✅ 答对啦！" + target.word + " = " + target.meaning
                : "❌ 正确答案：" + target.word + " = " + target.meaning);
        later(() -> { round++; if (isE2C) nextE2C(); else nextC2E(); }, 1300);
    }

    /* ---------------- 5. 单词打地鼠 ---------------- */
    private GameWord whackTarget;
    private List<GameWord> whackChoices;
    private int lives = 3, up = -1;
    private boolean whackLocked = false;
    private List<Button> holes = new ArrayList<>();

    private void setupWhack() { correct = 0; round = 1; total = 8; lives = 3; nextWhack(); }

    private void nextWhack() {
        if (round > total || lives <= 0) { finishGame(correct, total); return; }
        whackLocked = false; up = -1;
        List<GameWord> three = pickWords(3);
        whackTarget = three.get(0);
        whackChoices = new ArrayList<>(three);
        Collections.shuffle(whackChoices, RND);
        setStatus("第 " + round + "/" + total + " 回合 · 敲中 " + whackTarget.word
                + repeat(" ❤️", Math.max(0, lives)));

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "地鼠冒头时，快敲中目标单词！", 13, MUTED));
        int cols = tablet() ? 5 : 3;
        holes = new ArrayList<>();
        for (int i = 0; i < whackChoices.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, whackChoices.size()); j++) {
                final int idx = j;
                GameWord w = whackChoices.get(j);
                Button b = new Button(this);
                b.setText((w.emoji == null ? "🐹" : w.emoji) + "\n" + w.word);
                b.setTextSize(14); b.setAllCaps(false);
                Ui.round(b, 0xFFF3E9F8, 12);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 106), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                b.setOnClickListener(v -> hitWhack(idx));
                row.addView(b); holes.add(b);
            }
            c.addView(row);
        }
        area.removeAllViews(); area.addView(c);
        startWhackTick();
    }

    private void startWhackTick() {
        if (whackTick != null) handler.removeCallbacks(whackTick);
        whackTick = new Runnable() {
            @Override public void run() {
                for (Button b : holes) Ui.round(b, 0xFFF3E9F8, 12);
                if (!holes.isEmpty()) {
                    up = RND.nextInt(holes.size());
                    Ui.round(holes.get(up), 0xFFFFD166, 12);
                }
                handler.postDelayed(this, 950);
            }
        };
        handler.postDelayed(whackTick, 450);
    }

    private void stopWhackTick() { if (whackTick != null) { handler.removeCallbacks(whackTick); whackTick = null; } }

    private void hitWhack(int i) {
        if (whackLocked || i != up || i >= whackChoices.size()) return;
        whackLocked = true;
        stopWhackTick();
        GameWord w = whackChoices.get(i);
        if (w.word.equals(whackTarget.word)) {
            correct++;
            Ui.round(holes.get(i), GREEN, 12);
            setStatus("✅ 敲中啦！" + w.word);
            say(w.word);
        } else {
            lives--;
            Ui.round(holes.get(i), CORAL, 12);
            setStatus("❌ 敲错啦！目标是 " + whackTarget.word);
        }
        later(() -> { round++; nextWhack(); }, 1100);
    }

    @Override protected void onDestroy() {
        clearDelayed(); stopWhackTick();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
