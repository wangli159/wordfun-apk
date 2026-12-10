package com.wordfun.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 十四款小游戏（含打地鼠双向出题、连线连连看、字母泡泡、单词射击场）。词库统一来自「导入的词 / 教材词 / 内置词」，
 * 导入一次后所有游戏与针对性训练通用（见 WordRepo 导入时自动切换训练词库）。
 */
public class GameActivity extends Activity {

    private static final int INK = 0xFF2F2A41, MUTED = 0xFF8B879C;
    private static final int CORAL = 0xFFFF6B6B, PAPER = 0xFFFFF9F2, WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF43C77A, PURPLE = 0xFFA78BFA, AMBER = 0xFFFFD166;
    private static final Random RND = new Random();

    /** 语法挖空时跳过的功能词——挖这些词孩子学不到东西。 */
    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "a", "an", "the", "is", "am", "are", "was", "were", "be", "been", "to", "of", "in",
            "on", "at", "and", "or", "but", "my", "your", "his", "her", "its", "our", "their",
            "this", "that", "these", "those", "i", "you", "he", "she", "it", "we", "they",
            "do", "does", "did", "can", "will", "would", "very", "not", "no", "there", "here"));

    private LinearLayout area;
    private TextView status;
    private String gameId;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable delayed, whackTick, bombTick, speakTick;
    private List<GameWord> pool = new ArrayList<>();
    private boolean emptyPool = false;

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
        TextView title = Ui.text(this, name, 21, INK);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title, Ui.lp(0, Ui.dp(this, 40), 1));
        root.addView(head);

        status = Ui.text(this, "", 14, MUTED);
        status.setGravity(Gravity.LEFT);
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        area = Ui.col(this);
        scroll.addView(area, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        String src = AppStore.trainSource(this);
        pool = WordRepo.get(this).wordsFor(src);
        if (pool.isEmpty()) {
            pool = WordRepo.get(this).builtin();
            emptyPool = true;
        }
        setStatus(emptyPool
                ? "还没导入单词，先用趣味内置词（" + pool.size() + " 个）· 每局 " + AppStore.rounds(this) + " 题"
                : "训练词库：" + sourceName() + " · " + pool.size() + " 词 · 每局 "
                        + AppStore.rounds(this) + " 题");
        // 点一下状态行就能改每局题数，不用退回「我的」去找
        status.setOnClickListener(v -> pickRounds());

        Speaker.get(this).setAccent(AppStore.accent(this));

        startGame();
    }

    /** 开一局（换每局题数后也走这里重开）。 */
    private void startGame() {
        switch (gameId) {
            case "listen": setupListen(); break;
            case "spell": setupSpell(); break;
            case "grammar": setupGrammar(); break;
            case "whack": setupWhack(); break;
            case "e2c": setupE2C(); break;
            case "c2e": setupC2E(); break;
            case "flash": setupFlash(); break;
            case "bomb": setupBomb(); break;
            case "dictation": setupDictation(); break;
            case "split": setupSplit(); break;
            case "match": setupMatch(); break;
            case "bubble": setupBubble(); break;
            case "shoot": setupShoot(); break;
            default: setupFlip(); break;
        }
    }

    /** 每局玩几个词：5 / 8 / 10 / 15 / 20。 */
    private void pickRounds() {
        final int[] opts = {5, 8, 10, 15, 20};
        String[] labels = {"5 个（热身）", "8 个", "10 个（推荐）", "15 个（加量）", "20 个（挑战）"};
        int cur = AppStore.rounds(this);
        int sel = 2;
        for (int i = 0; i < opts.length; i++) if (opts[i] == cur) sel = i;
        for (int i = 0; i < labels.length; i++) {
            if (i == sel) labels[i] = "✓ " + labels[i];
        }
        new AlertDialog.Builder(this)
                .setTitle("每局玩几个词？")
                .setItems(labels, (d, w) -> {
                    AppStore.setRounds(this, opts[w]);
                    setStatus("已设为每局 " + opts[w] + " 题 · 重新开始一局");
                    startGame();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private int pad() { return getResources().getConfiguration().screenWidthDp >= 600 ? 26 : 16; }
    private boolean tablet() { return getResources().getConfiguration().screenWidthDp >= 600; }

    private String sourceName() {
        String s = AppStore.trainSource(this);
        if ("builtin".equals(s)) return "趣味内置词";
        if ("custom".equals(s)) return "我的导入词";
        if ("all".equals(s)) return "全部教材词";
        if ("jingtong".equals(s) || "primary".equals(s)) return "小学 人教精通版";
        if ("junior".equals(s)) return "初中新目标";
        if ("senior".equals(s)) return "高中 2019";
        for (WordRepo.Book b : WordRepo.get(this).books()) if (b.id.equals(s)) return b.title;
        return "教材词库";
    }

    private void say(String text) { Speaker.get(this).say(text); }

    /** 延迟朗读：和「下一题」用的 delayed 分开，避免互相冲掉。 */
    private void sayLater(String text, long ms) {
        if (speakTick != null) handler.removeCallbacks(speakTick);
        speakTick = () -> say(text);
        handler.postDelayed(speakTick, ms);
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

    /** 选出有中文意思的词（翻译题必须有释义），不足时用内置词补齐。 */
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
        if (t > 0 && c >= t) Fx.get(this).win();
        int stars = Math.max(1, Math.min(5, c + (c >= t ? 1 : 0)));
        AppStore.addStars(this, stars);
        AppStore.addCorrect(this, c);
        new AlertDialog.Builder(this)
                .setTitle(c >= t ? "满分！太厉害啦！" : "完成啦！")
                .setMessage("答对 " + c + "/" + t + " 题 · 获得 " + stars + " 颗星星\n"
                        + repeat("⭐", stars))
                .setPositiveButton("再玩一次", (dlg, which) -> recreate())
                .setNegativeButton("返回", (dlg, which) -> finish())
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
                b.setTextSize(16);
                b.setAllCaps(false);
                Ui.round(b, flipMatched[i] ? GREEN : (flipOpen[i] ? PURPLE : 0xFFF1EBF8), 12);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 88), 1);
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
        Ui.round(b, PURPLE, 12);
        if (first < 0) { first = i; return; }
        int a = first; first = -1;
        // 同一单词的「英文卡」和「中文卡」配对；用的就是发牌时记录的归属词，
        // 即使补了内置词也不会误判。
        boolean ok = flipRef[a] != null && flipRef[a].equals(flipRef[i])
                && !flipKey[a].equals(flipKey[i]);
        if (ok) {
            flipMatched[a] = true; flipMatched[i] = true; matches++;
            Fx.get(this).ok();
            String spoken = flipText[a].matches("[A-Za-z' -]+") ? flipText[a] : flipText[i];
            say(spoken);
            setStatus("配对成功！已找到 " + matches + "/4 对");
            drawFlip();
            if (matches == 4) later(() -> finishGame(4, 4), 600);
        } else {
            flipLock = true;
            Fx.get(this).no();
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

    private void setupListen() { correct = 0; round = 1; total = AppStore.rounds(this); nextListen(); }

    private void nextListen() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> four = pickWords(4);
        listenWord = four.get(0);
        listenOptions = new ArrayList<>(four);
        Collections.shuffle(listenOptions, RND);
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "🎧", 54, INK));
        Button sp = Ui.button(this, "🔊 再听一遍", CORAL, WHITE, 19);
        sp.setOnClickListener(v -> say(listenWord.word));
        c.addView(sp);
        String hint = listenWord.meaning == null || listenWord.meaning.isEmpty()
                ? "听发音，选出正确的单词" : "“" + listenWord.meaning + "” 是哪个单词？";
        c.addView(Ui.text(this, hint, 22, INK));

        int cols = tablet() ? 4 : 2;
        for (int i = 0; i < listenOptions.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, listenOptions.size()); j++) {
                final GameWord w = listenOptions.get(j);
                Button b = Ui.button(this, w.word, 0xFFF3EFF8, INK, 20);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 60), 1);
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
        if (ok) Fx.get(this).ok(); else Fx.get(this).no();
        Ui.round(b, ok ? GREEN : CORAL, 14);
        b.setTextColor(WHITE);
        if (ok) correct++;
        later(() -> { round++; nextListen(); }, 1200);
    }

    /* ---------------- 3. 字母拼拼乐 ---------------- */
    private String spellAnswer;
    private StringBuilder spellFilled;
    private List<Character> spellLetters;

    private void setupSpell() { correct = 0; round = 1; total = AppStore.rounds(this); nextSpell(); }

    private void nextSpell() {
        if (round > total) { finishGame(correct, total); return; }
        List<GameWord> picked = pickWords(1);
        if (picked.isEmpty()) { finishGame(correct, round - 1); return; }
        GameWord w = picked.get(0);
        spellAnswer = w.word.replaceAll("[^A-Za-z]", "");
        if (spellAnswer.isEmpty()) spellAnswer = "word";
        spellFilled = new StringBuilder();
        spellLetters = new ArrayList<>();
        for (char ch : spellAnswer.toCharArray()) spellLetters.add(ch);
        Collections.shuffle(spellLetters, RND);
        answered = false;
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, w.emoji == null ? "📚" : w.emoji, 54, INK));
        c.addView(Ui.text(this, "“" + (w.meaning == null ? w.word : w.meaning) + "” 的英文怎么拼？", 18, MUTED));
        final TextView slots = Ui.text(this, "", 30, INK);
        slots.setTypeface(null, Typeface.BOLD);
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
                b.setTextSize(22); b.setAllCaps(false);
                Ui.round(b, 0xFFF1EBF8, 12);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 52));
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
        Button undo = Ui.button(this, "撤销一个", 0xFFF3EFF8, INK, 16);
        undo.setOnClickListener(v -> {
            if (answered || spellFilled.length() == 0) return;
            spellFilled.deleteCharAt(spellFilled.length() - 1);
            for (Button b : bs) b.setEnabled(true);
            refreshSlots(slots);
        });
        c.addView(undo);
        Button check = Ui.button(this, "检查一下 ✅", CORAL, WHITE, 18);
        check.setOnClickListener(v -> {
            if (answered) return;
            if (spellFilled.length() < spellAnswer.length()) { setStatus("还有空格没填满哦～"); return; }
            answered = true;
            boolean ok = spellFilled.toString().equals(spellAnswer);
            if (ok) { correct++; Fx.get(this).ok(); } else Fx.get(this).no();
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

    /* ---------------- 4. 语法小侦探（答完朗读整句） ---------------- */
    private WordData.GrammarQ gq;
    private List<WordData.GrammarQ> grammarDeck = new ArrayList<>();
    private TextView grammarFullLine;

    private void setupGrammar() {
        correct = 0; round = 1; total = AppStore.rounds(this);
        List<WordData.GrammarQ> all = new ArrayList<>(Arrays.asList(WordData.GRAMMAR));
        all.addAll(articleQuestions());
        all.addAll(sentenceQuestions());
        Collections.shuffle(all, RND);
        grammarDeck = all;
        nextGrammar();
    }

    /** 用用户导入的词生成冠词题，让语法训练贴合自己的词库。 */
    private List<WordData.GrammarQ> articleQuestions() {
        List<WordData.GrammarQ> out = new ArrayList<>();
        List<GameWord> src = new ArrayList<>(pool);
        Collections.shuffle(src, RND);
        int limit = Math.min(6, src.size());
        for (int i = 0; i < limit; i++) {
            GameWord w = src.get(i);
            String word = w.word == null ? "" : w.word.trim().toLowerCase();
            if (!word.matches("[a-z][a-z'-]{1,20}")) continue;
            boolean vowel = "aeiou".indexOf(word.charAt(0)) >= 0;
            String correctArt = vowel ? "an" : "a";
            String wrongArt = vowel ? "a" : "an";
            List<String> opts = new ArrayList<>(Arrays.asList(correctArt, wrongArt, "the"));
            Collections.shuffle(opts, RND);
            out.add(new WordData.GrammarQ("It is ___ " + word + ".",
                    opts.toArray(new String[0]), opts.indexOf(correctArt),
                    vowel ? word + " 以元音音素开头，用 an。"
                            : word + " 以辅音音素开头，用 a。"));
        }
        return out;
    }

    /** 把用户上传的训练句子挖一个空，做成语法选择题。 */
    private List<WordData.GrammarQ> sentenceQuestions() {
        List<WordData.GrammarQ> out = new ArrayList<>();
        List<String[]> sents = WordRepo.get(this).customSentences();
        if (sents == null || sents.isEmpty()) return out;
        List<String> dict = englishWords();
        for (String[] s : sents) {
            if (s == null || s.length == 0 || s[0] == null) continue;
            String en = s[0].trim().replaceAll("\\s+", " ");
            if (en.length() < 6) continue;
            String[] toks = en.split(" ");
            int idx = -1, bestLen = 0;
            for (int i = 0; i < toks.length; i++) {
                String t = toks[i].replaceAll("[^A-Za-z'-]", "");
                if (t.length() < 2 || STOP.contains(t.toLowerCase(Locale.US))) continue;
                if (t.length() > bestLen) { bestLen = t.length(); idx = i; }
            }
            if (idx < 0) continue;
            String answer = toks[idx].replaceAll("[^A-Za-z'-]", "");
            if (answer.isEmpty()) continue;
            List<String> opts = new ArrayList<>();
            opts.add(answer);
            for (String cand : dict) {
                if (opts.size() >= 3) break;
                if (cand.length() < 2 || cand.equalsIgnoreCase(answer)) continue;
                if (cand.substring(0, 1).equalsIgnoreCase(answer.substring(0, 1))) continue;
                boolean dup = false;
                for (String o : opts) if (o.equalsIgnoreCase(cand)) { dup = true; break; }
                if (!dup) opts.add(cand);
            }
            if (opts.size() < 3) continue;
            Collections.shuffle(opts, RND);
            String blanked = en.replaceFirst("(?<![A-Za-z])" + Pattern.quote(answer)
                    + "(?![A-Za-z])", "___");
            if (!blanked.contains("___")) continue;
            String zh = s.length > 1 && s[1] != null ? s[1].trim() : "";
            String tip = zh.isEmpty() ? "缺的词是 " + answer + "。" : "整句意思是：" + zh;
            out.add(new WordData.GrammarQ(blanked, opts.toArray(new String[0]),
                    opts.indexOf(answer), tip));
        }
        return out;
    }

    private List<String> englishWords() {
        List<String> out = new ArrayList<>();
        for (GameWord w : pool) {
            String s = w.word == null ? "" : w.word.trim();
            if (s.matches("[A-Za-z][A-Za-z'-]{1,20}")) out.add(s);
        }
        for (GameWord w : WordRepo.get(this).builtin()) {
            String s = w.word == null ? "" : w.word.trim();
            if (s.matches("[A-Za-z][A-Za-z'-]{1,20}") && !out.contains(s)) out.add(s);
        }
        Collections.shuffle(out, RND);
        return out;
    }

    private void nextGrammar() {
        if (round > total) { finishGame(correct, total); return; }
        if (grammarDeck == null || grammarDeck.isEmpty()) { finishGame(correct, round - 1); return; }
        answered = false;
        gq = grammarDeck.get((round - 1) % grammarDeck.size());
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "🔍", 52, INK));
        TextView q = Ui.text(this, gq.q, 22, INK);
        q.setTypeface(null, Typeface.BOLD);
        q.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12));
        c.addView(q);
        final List<Button> bs = new ArrayList<>();
        for (int i = 0; i < gq.options.length; i++) {
            final int idx = i;
            Button b = Ui.button(this, gq.options[i], 0xFFF3EFF8, INK, 20);
            b.setOnClickListener(v -> answerGrammar(idx, bs));
            bs.add(b); c.addView(b);
        }
        // 答完后在这里显示完整句子，边看边听
        grammarFullLine = Ui.text(this, "", 17, INK);
        grammarFullLine.setPadding(Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 6));
        c.addView(grammarFullLine);
        area.removeAllViews(); area.addView(c);
    }

    private String fullSentence(WordData.GrammarQ q) {
        String s = q.q.replace("___", " " + q.options[q.answer] + " ");
        return s.replaceAll("\\s+", " ").trim();
    }

    /** 延迟朗读整句：整句念不出来时，至少把答案那个词念出来，绝不留静音。 */
    private void readSentence(String full, String keyWord) {
        Speaker sp = Speaker.get(this);
        String say = sp.canSpeak(full) ? full
                : (keyWord != null && sp.canSpeak(keyWord) ? keyWord : full);
        sayLater(say, 700);
    }

    private void answerGrammar(int i, List<Button> bs) {
        if (answered) return;
        answered = true;
        boolean ok = i == gq.answer;
        if (ok) { correct++; Fx.get(this).ok(); } else Fx.get(this).no();
        Ui.round(bs.get(i), ok ? GREEN : CORAL, 14);
        bs.get(i).setTextColor(WHITE);
        if (!ok) { Ui.round(bs.get(gq.answer), GREEN, 14); bs.get(gq.answer).setTextColor(WHITE); }

        String full = fullSentence(gq);
        setStatus((ok ? "✅ 答对啦！" : "❌ 正确答案：" + gq.options[gq.answer]) + "  " + gq.tip);
        if (grammarFullLine != null) {
            grammarFullLine.setText("🔈 点一下重听整句：" + full);
            grammarFullLine.setOnClickListener(x -> say(full));
            grammarFullLine.setTextColor(ok ? GREEN : INK);
        }
        // 公布答案时把整句从头读一遍，加深一遍记忆。
        // 句子没录过整句音频时会用「短语 + 单词」拼接朗读，所以不会再出现静音。
        readSentence(full, gq.options[gq.answer]);
        // 停留时间按句子长短给足，长的句子也能读完再进下一题
        long stay = Math.min(13000L, 3600L + full.length() * 110L);
        later(() -> { round++; nextGrammar(); }, stay);
    }

    /* ---------------- 6. 英译汉挑战 ---------------- */
    private GameWord e2cWord;
    private List<GameWord> e2cOptions;

    private void setupE2C() { correct = 0; round = 1; total = AppStore.rounds(this); nextE2C(); }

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
        c.addView(Ui.text(this, "🌏 看英文，选中文意思", 15, MUTED));
        TextView en = Ui.text(this, e2cWord.word, 34, INK);
        en.setTypeface(null, Typeface.BOLD);
        c.addView(en);
        if (e2cWord.phonetic != null && !e2cWord.phonetic.isEmpty())
            c.addView(Ui.text(this, e2cWord.phonetic, 15, MUTED));
        Button sp = Ui.button(this, "🔊 听发音", CORAL, WHITE, 17);
        sp.setOnClickListener(v -> say(e2cWord.word));
        c.addView(sp);

        int cols = tablet() ? 2 : 1;
        final List<Button> btns = new ArrayList<>();
        final List<GameWord> opts = new ArrayList<>(e2cOptions);
        for (int i = 0; i < e2cOptions.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, e2cOptions.size()); j++) {
                final GameWord w = e2cOptions.get(j);
                Button b = Ui.button(this, w.meaning, 0xFFF3EFF8, INK, 20);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 62), 1);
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

    private void setupC2E() { correct = 0; round = 1; total = AppStore.rounds(this); nextC2E(); }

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
        c.addView(Ui.text(this, "🈶 看中文，选英文单词", 15, MUTED));
        TextView zh = Ui.text(this, c2eWord.meaning, 30, INK);
        zh.setTypeface(null, Typeface.BOLD);
        c.addView(zh);

        int cols = tablet() ? 2 : 1;
        final List<Button> btns = new ArrayList<>();
        final List<GameWord> opts = new ArrayList<>(c2eOptions);
        for (int i = 0; i < c2eOptions.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, c2eOptions.size()); j++) {
                final GameWord w = c2eOptions.get(j);
                Button b = Ui.button(this, w.word, 0xFFF3EFF8, INK, 20);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 62), 1);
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
        if (ok) Fx.get(this).ok(); else Fx.get(this).no();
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
        // 选对、选错都要把正确单词读一遍；选错还多读一遍，听清为止
        say(target.word);
        if (!ok) sayLater(target.word, 900);
        setStatus(ok ? "✅ 答对啦！" + target.word + " = " + target.meaning
                : "❌ 正确答案：" + target.word + " = " + target.meaning);
        later(() -> { round++; if (isE2C) nextE2C(); else nextC2E(); }, 1300);
    }

    /* ---------------- 5. 单词打地鼠（自绘地鼠从洞里冒头 + 锤子敲击） ---------------- */
    private GameWord whackTarget;
    private List<GameWord> whackChoices;
    private int lives = 3;
    private boolean whackLocked = false;
    /** true = 本轮汉译英（地鼠身上是英文）；false = 英译汉（地鼠身上是中文）。 */
    private boolean whackZh2En = false;
    private final List<FrameLayout> whackCells = new ArrayList<>();
    private final List<MoleView> whackMoles = new ArrayList<>();
    private final Set<Integer> whackUp = new HashSet<>();

    private void setupWhack() {
        correct = 0; round = 1; total = Math.max(6, AppStore.rounds(this)); lives = 3;
        nextWhack();
    }

    private void nextWhack() {
        if (round > total || lives <= 0) { finishGame(correct, total); return; }
        whackLocked = false;
        whackUp.clear();
        List<GameWord> three = pickDistinct(3);          // 意思互不相同，中文才不会撞车
        if (three.size() < 2) three = pickWords(3);
        if (three.isEmpty()) { finishGame(correct, round - 1); return; }
        whackTarget = three.get(0);
        whackChoices = new ArrayList<>(three);
        Collections.shuffle(whackChoices, RND);
        // 两种玩法随机混合：英文找中文 / 中文找英文，来回换着练
        whackZh2En = RND.nextBoolean();
        String prompt = whackZh2En ? shortMeaning(whackTarget) : whackTarget.word;
        setStatus("第 " + round + "/" + total + " 回合 · "
                + (whackZh2En ? "敲中意思是 “" + prompt + "” 的那个单词" : "找出 “" + prompt + "” 的意思")
                + repeat(" ❤️", Math.max(0, lives)));

        LinearLayout c = qcard();
        TextView tgt = Ui.text(this, prompt, whackZh2En ? 30 : 32, CORAL);
        tgt.setTypeface(null, Typeface.BOLD);
        // 中文出题时不能点读，否则等于把答案念出来了
        if (!whackZh2En) tgt.setOnClickListener(v -> say(whackTarget.word));
        c.addView(tgt);
        TextView way = Ui.text(this, whackZh2En ? "🈶 汉译英" : "🌏 英译汉", 12, PURPLE);
        way.setTypeface(null, Typeface.BOLD);
        c.addView(way);
        TextView tip = Ui.text(this, whackZh2En
                ? "地鼠肚皮上是英文单词，敲中对应那只就对了"
                : "🔊 点单词听读音 · 地鼠肚皮上是中文意思，敲中对应它的那只", 14, MUTED);
        if (!whackZh2En) tip.setOnClickListener(v -> say(whackTarget.word));
        c.addView(tip);

        int cols = Math.min(3, Math.max(1, whackChoices.size()));
        whackCells.clear();
        whackMoles.clear();
        for (int i = 0; i < whackChoices.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, whackChoices.size()); j++) {
                final int idx = j;
                FrameLayout cell = new FrameLayout(this);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, Ui.dp(this, 152), 1);
                cp.setMargins(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 2));
                cell.setLayoutParams(cp);
                cell.setClipChildren(true);

                // 地鼠全部用 Canvas 自绘：土堆 + 洞口 + 冒出来的地鼠（不依赖 emoji 字体）
                // 英译汉时肚皮写中文，汉译英时肚皮写英文；敲完才揭晓另一种语言
                MoleView mole = new MoleView(this);
                mole.setLabel(whackZh2En ? whackChoices.get(j).word : shortMeaning(whackChoices.get(j)));
                cell.addView(mole, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

                cell.setOnClickListener(v -> hitWhack(idx));
                row.addView(cell);
                whackCells.add(cell);
                whackMoles.add(mole);
            }
            c.addView(row);
        }
        area.removeAllViews();
        area.addView(c);
        startWhackTick();
    }

    /** 揭晓时显示另一种语言：英译汉亮英文，汉译英亮中文。 */
    private String whackReveal(GameWord w) {
        return whackZh2En ? shortMeaning(w) : w.word;
    }

    /** 让两只地鼠从洞里冒出来（错开 90ms），其余缩回去。 */
    private void popWhack() {
        if (whackMoles.isEmpty()) return;
        for (int i : new ArrayList<>(whackUp))
            if (i < whackMoles.size()) whackMoles.get(i).sink();
        whackUp.clear();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < whackMoles.size(); i++) order.add(i);
        Collections.shuffle(order, RND);
        int n = whackMoles.size() >= 2 ? 2 : 1;
        for (int k = 0; k < n; k++) {
            int i = order.get(k);
            whackUp.add(i);
            whackMoles.get(i).popUp(k * 90L);
        }
    }

    /** 地道鼠肚皮上的中文要短：去掉括号注释、只取第一个义项，避免字被压得太小。 */
    private String shortMeaning(GameWord w) {
        String s = w.meaning == null ? "" : w.meaning.trim();
        if (s.isEmpty()) return w.word;
        String bare = s.replaceAll("[（(][^）)]*[）)]", "").trim();
        if (!bare.isEmpty()) s = bare;
        int cut = s.length();
        for (String sep : new String[]{"；", ";", "，", ",", "、", "/", "|"}) {
            int p = s.indexOf(sep);
            if (p > 0 && p < cut) cut = p;
        }
        String out = s.substring(0, cut).trim();
        if (out.isEmpty()) out = w.meaning == null ? w.word : w.meaning.trim();
        return out.length() > 8 ? out.substring(0, 8) + "…" : out;
    }

    private void startWhackTick() {
        stopWhackTick();
        whackTick = new Runnable() {
            @Override public void run() {
                if (whackLocked) return;
                popWhack();
                handler.postDelayed(this, 1150);
            }
        };
        handler.postDelayed(whackTick, 420);
    }

    private void stopWhackTick() {
        if (whackTick != null) { handler.removeCallbacks(whackTick); whackTick = null; }
    }

    /** 锤子砸下去：在被打的那一格上飞出一道白色冲击波。 */
    private void swingHammer(int i, boolean hit) {
        if (i < 0 || i >= whackCells.size()) return;
        final FrameLayout cell = whackCells.get(i);
        final View ring = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(Ui.dp(this, 3), hit ? GREEN : CORAL);
        g.setColor(0x00000000);
        ring.setBackground(g);
        int size = Ui.dp(this, 40);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(size, size);
        p.gravity = Gravity.CENTER;
        p.topMargin = Ui.dp(this, 30);
        ring.setLayoutParams(p);
        ring.setScaleX(0.5f); ring.setScaleY(0.5f); ring.setAlpha(1f);
        cell.addView(ring);
        ring.animate().scaleX(2.1f).scaleY(2.1f).alpha(0f)
                .setDuration(430).withEndAction(() -> cell.removeView(ring)).start();
    }

    private void hitWhack(int i) {
        if (whackLocked || i < 0 || i >= whackChoices.size() || !whackUp.contains(i)) return;
        whackLocked = true;
        stopWhackTick();
        GameWord w = whackChoices.get(i);
        MoleView mole = whackMoles.get(i);
        // 敲完才揭晓另一种语言：先给被敲的这只换字，再把其他冒头的也揭晓，方便对照
        mole.reveal(whackReveal(w));
        for (int k : new ArrayList<>(whackUp))
            if (k != i && k < whackMoles.size()) whackMoles.get(k).reveal(whackReveal(whackChoices.get(k)));
        if (w.word.equalsIgnoreCase(whackTarget.word)) {
            correct++;
            Fx.get(this).ok();
            setStatus("✅ 咚！" + w.word
                    + (w.meaning == null || w.meaning.isEmpty() ? "" : " = " + w.meaning));
            say(w.word);
            swingHammer(i, true);
            mole.hitOk();
        } else {
            lives--;
            Fx.get(this).no();
            setStatus("❌ 敲错啦：“" + w.word + "” 是「" + (w.meaning == null ? "" : w.meaning)
                    + "」，应该敲 “" + whackTarget.word + "” · 还剩 " + Math.max(0, lives) + " 条命");
            say(whackTarget.word);
            swingHammer(i, false);
            mole.hitBad();
        }
        later(() -> { round++; nextWhack(); }, 1250);
    }

    /* ---------------- 8. 闪电记忆：看一眼就藏起来 ---------------- */
    private GameWord flashWord;

    private void setupFlash() { correct = 0; round = 1; total = AppStore.rounds(this); nextFlash(); }

    private void nextFlash() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> four = pickDistinct(4);
        if (four.size() < 4) { finishGame(correct, round - 1); return; }
        flashWord = four.get(0);
        List<GameWord> opts = new ArrayList<>(four);
        Collections.shuffle(opts, RND);
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        final TextView hint = Ui.text(this, "⚡ 记住这个词，1.5 秒后就消失", 15, MUTED);
        final TextView big = Ui.text(this, flashWord.word, 44, INK);
        big.setTypeface(null, Typeface.BOLD);
        c.addView(hint);
        c.addView(big);

        final LinearLayout box = Ui.col(this);
        box.setVisibility(View.GONE);
        final List<Button> btns = new ArrayList<>();
        for (int i = 0; i < opts.size(); i++) {
            final GameWord w = opts.get(i);
            final Button b = Ui.button(this, w.meaning == null ? w.word : w.meaning,
                    0xFFF3EFF8, INK, 20);
            b.setOnClickListener(v -> answerFlash(b, w, btns));
            btns.add(b);
            box.addView(b);
        }
        c.addView(box);
        area.removeAllViews();
        area.addView(c);
        say(flashWord.word);
        later(() -> {
            big.setText("？");
            big.setTextColor(CORAL);
            hint.setText("刚才那个词是什么意思？");
            box.setVisibility(View.VISIBLE);
        }, 1500);
    }

    private void answerFlash(Button b, GameWord chosen, List<Button> btns) {
        if (answered) return;
        answered = true;
        boolean ok = chosen.word.equalsIgnoreCase(flashWord.word);
        if (ok) Fx.get(this).ok(); else Fx.get(this).no();
        Ui.round(b, ok ? GREEN : CORAL, 14);
        b.setTextColor(WHITE);
        if (ok) correct++;
        else {
            for (Button x : btns) {
                if (x != b && String.valueOf(x.getText()).equals(flashWord.meaning)) {
                    Ui.round(x, GREEN, 14);
                    x.setTextColor(WHITE);
                    break;
                }
            }
        }
        setStatus(ok ? "✅ 记性真好！" + flashWord.word + " = " + flashWord.meaning
                : "❌ 正确答案：" + flashWord.word + " = " + flashWord.meaning);
        say(flashWord.word);
        later(() -> { round++; nextFlash(); }, 1500);
    }

    /* ---------------- 9. 单词炸弹：限时拆弹 ---------------- */
    private GameWord bombWord;
    private int bombLeft = 8;

    private void setupBomb() { correct = 0; round = 1; total = AppStore.rounds(this); nextBomb(); }

    private void nextBomb() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> four = pickDistinct(4);
        if (four.size() < 4) { finishGame(correct, round - 1); return; }
        bombWord = four.get(0);
        List<GameWord> opts = new ArrayList<>(four);
        Collections.shuffle(opts, RND);
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        final TextView timer = Ui.text(this, "💣 8", 34, CORAL);
        timer.setTypeface(null, Typeface.BOLD);
        c.addView(timer);
        c.addView(Ui.text(this, "限时选出正确的英文，把炸弹拆掉！", 15, MUTED));
        TextView zh = Ui.text(this, bombWord.meaning, 30, INK);
        zh.setTypeface(null, Typeface.BOLD);
        c.addView(zh);

        final List<Button> btns = new ArrayList<>();
        int cols = tablet() ? 2 : 1;
        for (int i = 0; i < opts.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, opts.size()); j++) {
                final GameWord w = opts.get(j);
                final Button b = Ui.button(this, w.word, 0xFFF3EFF8, INK, 20);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 62), 1);
                p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                b.setLayoutParams(p);
                b.setOnClickListener(v -> answerBomb(b, w, btns));
                btns.add(b);
                row.addView(b);
            }
            c.addView(row);
        }
        area.removeAllViews();
        area.addView(c);
        startBomb(timer);
    }

    private void startBomb(final TextView timer) {
        stopBomb();
        bombLeft = 8;
        bombTick = new Runnable() {
            @Override public void run() {
                bombLeft--;
                if (bombLeft <= 0) {
                    timer.setText("💥 爆炸！");
                    timer.setTextColor(CORAL);
                    stopBomb();
                    if (!answered) {
                        answered = true;
                        setStatus("⏰ 时间到！正确答案：" + bombWord.word + " = " + bombWord.meaning);
                        say(bombWord.word);
                        later(() -> { round++; nextBomb(); }, 1600);
                    }
                    return;
                }
                timer.setText("💣 " + bombLeft);
                timer.setTextColor(bombLeft <= 3 ? CORAL : INK);
                handler.postDelayed(this, 1000);
            }
        };
        handler.postDelayed(bombTick, 1000);
    }

    private void stopBomb() { if (bombTick != null) { handler.removeCallbacks(bombTick); bombTick = null; } }

    private void answerBomb(Button b, GameWord chosen, List<Button> btns) {
        if (answered) return;
        answered = true;
        stopBomb();
        boolean ok = chosen.word.equalsIgnoreCase(bombWord.word);
        Ui.round(b, ok ? GREEN : CORAL, 14);
        b.setTextColor(WHITE);
        if (ok) { correct++; Fx.get(this).ok(); } else Fx.get(this).no();
        if (!ok) {
            for (Button x : btns) {
                if (String.valueOf(x.getText()).equalsIgnoreCase(bombWord.word)) {
                    Ui.round(x, GREEN, 14);
                    x.setTextColor(WHITE);
                    break;
                }
            }
        }
        setStatus(ok ? "✅ 拆弹成功！" + bombWord.word + " = " + bombWord.meaning
                : "❌ 正确答案：" + bombWord.word + " = " + bombWord.meaning);
        say(bombWord.word);
        later(() -> { round++; nextBomb(); }, 1500);
    }

    /* ---------------- 10. 听写小达人：填空式拼写 ---------------- */
    private GameWord dictWord;
    private String dictAnswer, dictMask;
    private final java.util.Map<String, String> lastMask = new java.util.HashMap<>();

    private void setupDictation() { correct = 0; round = 1; total = AppStore.rounds(this); nextDictation(); }

    /**
     * 挖空样式：首字母永远给出，其余随机留空。
     * 同一个词再次出现时会换一批空位（用 lastMask 记着上一次的样式），
     * 这样每次记的都是不同的位置，比整词抄写更能加深记忆。
     */
    private String makeMask(String answer) {
        int n = answer.length();
        int hide;
        if (n <= 3) hide = 1;
        else if (n <= 5) hide = 2;
        else if (n <= 7) hide = 3;
        else hide = Math.max(3, Math.round(n * 0.45f));
        hide = Math.min(hide, Math.max(1, n - 1));

        String prev = lastMask.get(answer.toLowerCase(Locale.US));
        String mask = null;
        for (int attempt = 0; attempt < 12; attempt++) {
            StringBuilder b = new StringBuilder(answer);
            List<Integer> pos = new ArrayList<>();
            for (int i = 1; i < n; i++) pos.add(i);
            Collections.shuffle(pos, RND);
            for (int i = 0; i < hide && i < pos.size(); i++) b.setCharAt(pos.get(i), '_');
            mask = b.toString();
            if (!mask.equals(prev)) break;
        }
        lastMask.put(answer.toLowerCase(Locale.US), mask);
        return mask;
    }

    private String missing(String answer, String mask) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < answer.length(); i++) if (mask.charAt(i) == '_') b.append(answer.charAt(i));
        return b.toString();
    }

    private String spaced(String mask) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < mask.length(); i++) {
            if (i > 0) b.append(' ');
            b.append(mask.charAt(i) == '_' ? '_' : mask.charAt(i));
        }
        return b.toString();
    }

    private void nextDictation() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> picked = pickWords(1);
        if (picked.isEmpty()) { finishGame(correct, round - 1); return; }
        dictWord = picked.get(0);
        String cleaned = dictWord.word.replaceAll("[^A-Za-z]", "");
        if (cleaned.isEmpty()) cleaned = "word";
        dictAnswer = cleaned;
        dictMask = makeMask(dictAnswer);
        final String need = missing(dictAnswer, dictMask);
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "✍️ 听发音，把空着的字母填出来", 14, MUTED));
        c.addView(Ui.text(this, "“" + (dictWord.meaning == null ? "" : dictWord.meaning) + "”",
                22, INK));

        TextView puzzle = Ui.text(this, spaced(dictMask), 32, INK);
        puzzle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        puzzle.setLetterSpacing(0.08f);
        puzzle.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 8));
        c.addView(puzzle);
        c.addView(Ui.text(this, "共 " + dictAnswer.length() + " 个字母 · 要填 "
                + need.length() + " 个空（首字母已经给你了）", 13, MUTED));

        final EditText in = new EditText(this);
        in.setHint("依次填出空着的 " + need.length() + " 个字母");
        in.setSingleLine(true);
        in.setTextSize(22);
        in.setGravity(Gravity.CENTER);
        Ui.round(in, 0xFFF7F3FA, 12);
        in.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        c.addView(in, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 58)));

        Button re = Ui.button(this, "🔊 再听一遍", 0xFFE4F9F7, INK, 16);
        re.setOnClickListener(v -> say(dictWord.word));
        c.addView(re);

        final TextView feed = Ui.text(this, "", 15, MUTED);
        c.addView(feed);

        Button check = Ui.button(this, "检查 ✅", CORAL, WHITE, 17);
        check.setOnClickListener(v -> {
            if (answered) return;
            String got = in.getText().toString().trim().replaceAll("\\s+", "");
            if (got.isEmpty()) { feed.setText("先填几个字母吧～"); return; }
            answered = true;
            // 只填空着的字母 或 干脆把整词写全，两种都算对
            boolean ok = got.length() == dictAnswer.length()
                    ? got.equalsIgnoreCase(dictAnswer)
                    : got.equalsIgnoreCase(need);
            if (ok) correct++;
            if (ok) Fx.get(this).ok(); else Fx.get(this).no();
            feed.setTextColor(ok ? GREEN : CORAL);
            feed.setText(ok ? "✅ 填对啦！完整拼写：" + dictAnswer
                    : "❌ 正确的是：" + dictAnswer + "\n空着的字母是 " + need);
            say(dictAnswer);
            later(() -> { round++; nextDictation(); }, 1900);
        });
        c.addView(check);

        area.removeAllViews();
        area.addView(c);
        sayLater(dictWord.word, 450);
    }

    /* ---------------- 11. 拆词小工匠：拆开零件再拼回来 ---------------- */

    /** 这一轮可拆的词排成的队列：带词缀的先来，其余按字母分块的随后，一轮内不重复。 */
    private final List<GameWord> splitQueue = new ArrayList<>();
    private int splitAt = 0, splitSkipped = 0;
    private boolean splitFromBackup = false;
    private String lastSplitWord = "";

    private void setupSplit() {
        correct = 0; round = 1; total = AppStore.rounds(this);
        buildSplitQueue();
        nextSplit();
    }

    /**
     * 把当前训练词库里**所有**拆得动的词都排进队列。
     *
     * 旧版只挑「带词缀 / 复合词」的那几个（hasAffix 命中就直接 return），
     * 所以哪怕导入了上百个词，屏幕上也永远只有那几个带 -er / -ing 的词，
     * 看着就像「我选的词没同步进来」。现在带词缀的排前面，其余按字母分块的全部跟上。
     */
    private void buildSplitQueue() {
        splitQueue.clear();
        splitSkipped = 0;
        splitFromBackup = false;
        lastSplitWord = "";
        List<GameWord> affix = new ArrayList<>(), chunk = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (GameWord w : pool) {
            if (w == null || w.word == null) continue;
            String en = w.word.trim();
            if (en.isEmpty() || !seen.add(en.toLowerCase())) continue;
            // 只有单个英文单词能拆：短语（stand up）、带标点的（Good morning!）和
            // 不到 4 个字母的（cat / bag / pen）拆出来是乱码块，交给「字母拼拼乐」
            if (!en.matches("[A-Za-z]+") || en.length() < 4) { splitSkipped++; continue; }
            List<WordBreak.Part> ps = WordBreak.parts(en);   // 只拆一次，省一半开销
            if (ps.size() < 2) { splitSkipped++; continue; }
            boolean meaningful = false;
            for (WordBreak.Part part : ps)
                if (part.note != null && !part.note.isEmpty()) { meaningful = true; break; }
            if (meaningful) affix.add(w); else chunk.add(w);
        }
        Collections.shuffle(affix, RND);
        Collections.shuffle(chunk, RND);
        splitQueue.addAll(affix);
        splitQueue.addAll(chunk);
        splitAt = 0;
        if (splitQueue.isEmpty()) {
            // 整批词都太短：退到教材词兜底，并在界面上把原因写清楚
            List<GameWord> backup = new ArrayList<>();
            Set<String> picked = new HashSet<>();
            for (GameWord w : WordRepo.get(this).allTextbook()) {
                String en = w.word == null ? "" : w.word.trim();
                if (en.matches("[A-Za-z]+") && en.length() >= 4
                        && WordBreak.parts(en).size() >= 2 && picked.add(en.toLowerCase()))
                    backup.add(w);
            }
            Collections.shuffle(backup, RND);
            splitQueue.addAll(backup);
            splitSkipped = pool.size();
            splitFromBackup = true;
        }
    }

    /** 队列里的下一个词；一圈用完就重新洗牌，避免总是同几个词打头。 */
    private GameWord nextInSplitQueue() {
        if (splitQueue.isEmpty()) return null;
        if (splitAt >= splitQueue.size()) {
            Collections.shuffle(splitQueue, RND);
            splitAt = 0;
            if (splitQueue.size() > 1
                    && splitQueue.get(0).word.equalsIgnoreCase(lastSplitWord)) {
                Collections.swap(splitQueue, 0, 1);
            }
        }
        GameWord pick = splitQueue.get(splitAt++);
        lastSplitWord = pick.word == null ? "" : pick.word;
        return pick;
    }

    private void nextSplit() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        GameWord target = nextInSplitQueue();
        if (target == null) {
            setStatus("这批词里没有拆得动的词（至少 4 个字母才拆得开）· 去词库换一批试试");
            finishGame(correct, round - 1);
            return;
        }

        final String word = target.word;
        final List<WordBreak.Part> parts = WordBreak.parts(word);
        if (parts.size() < 2) { finishGame(correct, round - 1); return; }

        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题 · 本批可拆 "
                + splitQueue.size() + " 词");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "✂️ 按顺序点零件，把这个单词拼出来", 13, MUTED));
        if (!WordBreak.hasAffix(word)) {
            c.addView(Ui.text(this, "（这个词没有前缀后缀，按字母分块拼，重点记拼写顺序）", 11, MUTED));
        }
        if (splitFromBackup) {
            c.addView(Ui.text(this, "（你选的这批词都拆不动：太短或是短语，先用教材里的长词带你练；"
                    + "想练自己的词就往词库多选几个长一点的）", 11, CORAL));
        } else if (splitSkipped > 0) {
            c.addView(Ui.text(this, "（本批词里有 " + splitSkipped
                    + " 个太短或带空格标点、拆不动，已自动跳过；这类短词去「字母拼拼乐」练）", 11, MUTED));
        }

        TextView big = Ui.text(this, word, 32, INK);
        big.setTypeface(null, Typeface.BOLD);
        big.setGravity(Gravity.CENTER);
        c.addView(big);

        TextView slot = Ui.text(this, "", 25, PURPLE);
        slot.setGravity(Gravity.CENTER);
        c.addView(slot);

        final int[] placed = {0};
        final int[] wrong = {0};

        final Runnable refresh = () -> {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sb.append("  +  ");
                sb.append(i < placed[0] ? parts.get(i).text : "▢");
            }
            slot.setText(sb.toString());
        };
        refresh.run();

        TextView feed = Ui.text(this, "", 15, MUTED);
        feed.setGravity(Gravity.CENTER);
        c.addView(feed);

        // 零件打乱后铺开
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) order.add(i);
        Collections.shuffle(order, RND);

        LinearLayout grid = Ui.row(this);
        grid.setGravity(Gravity.CENTER);
        final List<Button> chips = new ArrayList<>();
        for (int idx : order) {
            WordBreak.Part p = parts.get(idx);
            String label = p.note == null || p.note.isEmpty() ? p.text : p.text + "\n" + p.note;
            Button b = Ui.button(this, label, 0xFFF2EDFF, INK, 18);
            Ui.round(b, 0xFFF2EDFF, 14);
            b.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            b.setOnClickListener(v -> {
                if (answered || placed[0] >= parts.size()) return;
                if (idx == placed[0]) {
                    placed[0]++;
                    b.setEnabled(false);
                    b.setTextColor(GREEN);
                    b.setAlpha(0.55f);
                    refresh.run();
                    if (placed[0] == parts.size()) {
                        answered = true;
                        boolean perfect = wrong[0] == 0;
                        if (wrong[0] < 3) correct++;
                        Fx.get(this).ok();
                        String note = WordBreak.notes(word);
                        feed.setTextColor(perfect ? GREEN : AMBER);
                        feed.setText((perfect ? "✅ 一次就对！" : "✅ 拼好啦！") + "\n"
                                + WordBreak.formula(word)
                                + (note.isEmpty() ? "" : "\n" + note)
                                + (target.meaning == null || target.meaning.isEmpty()
                                   ? "" : "\n意思是：" + target.meaning));
                        say(word);
                        later(() -> { round++; nextSplit(); }, perfect ? 2300 : 2700);
                    } else {
                        feed.setTextColor(MUTED);
                        feed.setText("👍 对，接着找下一个零件");
                    }
                } else {
                    wrong[0]++;
                    Fx.get(this).no();
                    feed.setTextColor(CORAL);
                    feed.setText("❌ 这个还不是下一步（错 " + wrong[0] + " 次）· 先看已经拼到哪了");
                }
            });
            chips.add(b);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            grid.addView(b, lp);
        }
        c.addView(grid);

        Button tip = Ui.button(this, "💡 告诉我第一个零件是哪个", 0xFFE4F9F7, INK, 14);
        tip.setOnClickListener(v -> {
            if (placed[0] >= parts.size()) return;
            feed.setTextColor(INK);
            feed.setText("第一个是 “" + parts.get(placed[0]).text + "”");
        });
        c.addView(tip);

        if (splitQueue.size() > 1) {
            Button skip = Ui.button(this, "⏭ 这个词不熟，换一个（不算错）", 0xFFF7F3FA, MUTED, 13);
            skip.setOnClickListener(v -> {
                if (answered) return;
                answered = true;
                round++;                       // 跳过也算一题，避免无限刷
                nextSplit();
            });
            c.addView(skip);
        }

        area.removeAllViews();
        area.addView(c);
    }

    /* ---------------- 12. 单词连连看：连线消除（最多拐两个弯） ---------------- */
    private String[] gridKey, gridText;
    private boolean[] gridEn;
    private int gridRows = 4, gridCols = 4, gridCellW, gridCellH;
    private int linkLeft, linkWrong, selR = -1, selC = -1, wrongIdx = -1;
    private final List<Button> linkBtns = new ArrayList<>();
    private final java.util.Map<String, GameWord> linkWords = new java.util.HashMap<>();
    private LinkView linkOverlay;
    private TextView linkCounter;
    private boolean linkLock = false;

    private void setupMatch() {
        gridRows = 4;
        gridCols = tablet() ? 6 : 4;
        int pairs = gridRows * gridCols / 2;
        List<GameWord> ws = pickDistinct(pairs);
        if (ws.size() < 2) {
            ws = new ArrayList<>();
            for (GameWord w : WordRepo.get(this).builtin())
                if (w.meaning != null && !w.meaning.isEmpty()) {
                    ws.add(w);
                    if (ws.size() >= pairs) break;
                }
        }
        pairs = ws.size();
        total = pairs;
        correct = 0; round = 1; linkLeft = pairs; linkWrong = 0;
        selR = selC = -1; wrongIdx = -1; linkLock = false;

        linkWords.clear();
        List<String> keys = new ArrayList<>(), texts = new ArrayList<>();
        List<Boolean> ens = new ArrayList<>();
        for (GameWord w : ws) {
            String k = w.word.toLowerCase(Locale.US);
            linkWords.put(k, w);
            keys.add(k); texts.add(w.word); ens.add(true);
            keys.add(k); texts.add(shortMeaning(w)); ens.add(false);
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) order.add(i);
        Collections.shuffle(order, RND);

        int cells = gridRows * gridCols;
        gridKey = new String[cells];
        gridText = new String[cells];
        gridEn = new boolean[cells];
        for (int i = 0; i < cells; i++) {
            gridText[i] = "";
            if (i < order.size()) {
                int k = order.get(i);
                gridKey[i] = keys.get(k);
                gridText[i] = texts.get(k);
                gridEn[i] = ens.get(k);
            }
        }
        setStatus("训练词库：" + sourceName() + " · 连完 " + total + " 对就通关");
        drawLinkBoard();
    }

    private void drawLinkBoard() {
        area.removeAllViews();
        linkBtns.clear();
        LinearLayout card = qcard();
        card.addView(Ui.text(this, "🧩 点两张牌：英文和它的中文是一对", 16, INK));
        card.addView(Ui.text(this, "连线最多拐两个弯，不能穿过别的牌；卡住会自动帮你重排", 11, MUTED));

        int screenDp = getResources().getConfiguration().screenWidthDp;
        int contentDp = screenDp - 2 * pad() - 34;
        if (contentDp < 200) contentDp = 200;
        gridCellW = Math.max(46, contentDp / gridCols);
        gridCellH = Math.max(50, Math.round(gridCellW * 0.92f));

        FrameLayout board = new FrameLayout(this);
        LinearLayout grid = Ui.col(this);
        for (int r = 0; r < gridRows; r++) {
            LinearLayout row = Ui.row(this);
            for (int c = 0; c < gridCols; c++) {
                final int rr = r, cc = c;
                Button b = new Button(this);
                b.setAllCaps(false);
                b.setPadding(0, 0, 0, 0);
                b.setOnClickListener(v -> tapLink(rr, cc));
                row.addView(b, new LinearLayout.LayoutParams(
                        Ui.dp(this, gridCellW), Ui.dp(this, gridCellH)));
                linkBtns.add(b);
            }
            grid.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, gridCellH)));
        }
        int bw = Ui.dp(this, gridCellW * gridCols), bh = Ui.dp(this, gridCellH * gridRows);
        board.addView(grid, new FrameLayout.LayoutParams(bw, bh));
        linkOverlay = new LinkView(this);
        board.addView(linkOverlay, new FrameLayout.LayoutParams(bw, bh));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(bw, bh);
        bp.gravity = Gravity.CENTER_HORIZONTAL;
        bp.topMargin = Ui.dp(this, 6);
        card.addView(board, bp);

        linkCounter = Ui.text(this, "", 12, MUTED);
        card.addView(linkCounter);

        Button mix = Ui.button(this, "🔀 重排剩下的牌", 0xFFF2EDFF, INK, 13);
        mix.setOnClickListener(v -> {
            if (linkLock || linkLeft <= 0) return;
            reshuffle();
            paintCells();
            setStatus("已经重新排过啦，再来找一对");
        });
        card.addView(mix);

        area.addView(card);
        paintCells();
    }

    /** 刷新每张牌的文字、配色、选中/点错状态。 */
    private void paintCells() {
        for (int i = 0; i < linkBtns.size() && i < gridKey.length; i++) {
            Button b = linkBtns.get(i);
            boolean used = gridKey[i] == null;
            boolean sel = selR >= 0 && i == selR * gridCols + selC;
            if (used) {
                b.setText("");
                b.setEnabled(false);
                b.setBackgroundColor(0x00000000);
                continue;
            }
            b.setEnabled(!linkLock);
            b.setText(gridText[i]);
            boolean en = gridEn[i];
            String t = gridText[i] == null ? "" : gridText[i];
            // 按格子宽度自动缩字号：dictionary / surprised 这类长词也不会被切掉
            fitLinkText(b, t, en ? 15 : 13, Ui.dp(this, gridCellW - 8));
            b.setTextColor(sel ? WHITE : (en ? INK : CORAL));
            int bg = i == wrongIdx ? CORAL : (sel ? PURPLE : (en ? 0xFFF1EBF8 : 0xFFFFF3DC));
            Ui.round(b, bg, 12);
        }
        if (linkCounter != null) {
            linkCounter.setText("已连 " + Math.max(0, total - linkLeft) + "/" + total
                    + " 对 · 点错 " + linkWrong + " 次");
        }
    }

    /** 把牌上的字缩到放得下为止（最小 8sp），长单词不会被截断。 */
    private void fitLinkText(Button b, String t, float baseSp, int maxPx) {
        b.setTextSize(baseSp);
        for (int i = 0; i < 22; i++) {
            float px = b.getPaint().measureText(t);
            if (px <= maxPx) break;
            float now = b.getPaint().getTextSize();
            if (now <= Ui.dp(this, 8)) break;
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, now * 0.92f);
        }
    }

    private void tapLink(int r, int c) {
        if (linkLock) return;
        int idx = r * gridCols + c;
        if (idx < 0 || idx >= gridKey.length || gridKey[idx] == null) return;

        if (selR == r && selC == c) {
            selR = selC = -1;
            paintCells();
            setStatus("已取消选择");
            return;
        }
        if (selR < 0) {
            selR = r; selC = c;
            paintCells();
            // 只读英文牌：点中文牌就报英文，等于把答案念出来了
            if (gridEn[idx]) {
                GameWord gw = linkWords.get(gridKey[idx]);
                if (gw != null) say(gw.word);
            }
            setStatus("选中 “" + gridText[idx] + "”，再点它的另一半");
            return;
        }

        int firstIdx = selR * gridCols + selC;
        int r1 = selR, c1 = selC;
        selR = selC = -1;

        boolean sameKey = gridKey[firstIdx] != null && gridKey[firstIdx].equals(gridKey[idx]);
        boolean sameKind = gridEn[firstIdx] == gridEn[idx];
        if (!sameKey || sameKind) {
            linkWrong++;
            wrongIdx = idx;
            Fx.get(this).no();
            setStatus("❌ 这两个不是一对（点错 " + linkWrong + " 次）");
            paintCells();
            clearWrongLater();
            return;
        }

        List<int[]> path = findPath(r1, c1, r, c);
        if (path == null) {
            wrongIdx = idx;
            Fx.get(this).no();
            setStatus("这两个是一对，但中间被挡住了 —— 先连别的，或点「🔀 重排」");
            paintCells();
            clearWrongLater();
            return;
        }

        linkOverlay.show(path, Ui.dp(this, gridCellW), Ui.dp(this, gridCellH));
        GameWord w = linkWords.get(gridKey[firstIdx]);
        gridKey[firstIdx] = null;
        gridKey[idx] = null;
        correct++;
        linkLeft--;
        Fx.get(this).ok();
        if (w != null) say(w.word);
        setStatus("✅ 连上了：" + (w == null ? "" : w.word + " = " + shortMeaning(w))
                + " · 还剩 " + linkLeft + " 对");
        linkLock = true;
        paintCells();

        later(() -> {
            linkLock = false;
            if (linkLeft <= 0) { finishGame(total, total); return; }
            if (!hasMove()) {
                reshuffle();
                setStatus("没有能连的了，已经帮你重排一遍");
            }
            paintCells();
        }, 520);
    }

    private void clearWrongLater() {
        handler.postDelayed(() -> {
            wrongIdx = -1;
            paintCells();
        }, 420);
    }

    /** 某个格子是不是空的（越界也算不空，避免连线绕出棋盘）。 */
    private boolean emptyCell(int r, int c) {
        if (r < 0 || c < 0 || r >= gridRows || c >= gridCols) return false;
        return gridKey[r * gridCols + c] == null;
    }

    /** 两点同行或同列，且中间全是空位（端点本身不看）。 */
    private boolean clearBetween(int r1, int c1, int r2, int c2) {
        if (r1 == r2) {
            int a = Math.min(c1, c2), b = Math.max(c1, c2);
            for (int c = a + 1; c < b; c++) if (!emptyCell(r1, c)) return false;
            return true;
        }
        if (c1 == c2) {
            int a = Math.min(r1, r2), b = Math.max(r1, r2);
            for (int r = a + 1; r < b; r++) if (!emptyCell(r, c1)) return false;
            return true;
        }
        return false;
    }

    /** 找一条最多拐两个弯的折线，返回 {行, 列} 序列；连不上返回 null。 */
    private List<int[]> findPath(int r1, int c1, int r2, int c2) {
        if (r1 == r2 && c1 == c2) return null;

        // 0 个弯
        if ((r1 == r2 || c1 == c2) && clearBetween(r1, c1, r2, c2))
            return pathOf(new int[]{r1, c1}, new int[]{r2, c2});

        // 1 个弯
        if (emptyCell(r1, c2) && clearBetween(r1, c1, r1, c2) && clearBetween(r1, c2, r2, c2))
            return pathOf(new int[]{r1, c1}, new int[]{r1, c2}, new int[]{r2, c2});
        if (emptyCell(r2, c1) && clearBetween(r1, c1, r2, c1) && clearBetween(r2, c1, r2, c2))
            return pathOf(new int[]{r1, c1}, new int[]{r2, c1}, new int[]{r2, c2});

        // 2 个弯：先走到一个空点 P，再从 P 走一个拐到终点
        for (int pr = 0; pr < gridRows; pr++) {
            for (int pc = 0; pc < gridCols; pc++) {
                if (!emptyCell(pr, pc)) continue;
                if (!clearBetween(r1, c1, pr, pc)) continue;
                for (int qr = 0; qr < gridRows; qr++) {
                    for (int qc = 0; qc < gridCols; qc++) {
                        if (!emptyCell(qr, qc)) continue;
                        if (!clearBetween(pr, pc, qr, qc)) continue;
                        if (!clearBetween(qr, qc, r2, c2)) continue;
                        return pathOf(new int[]{r1, c1}, new int[]{pr, pc},
                                new int[]{qr, qc}, new int[]{r2, c2});
                    }
                }
            }
        }
        return null;
    }

    /** 去掉重复点和共线的中间点，线才好看。 */
    private List<int[]> pathOf(int[]... pts) {
        List<int[]> out = new ArrayList<>();
        for (int[] p : pts) {
            if (!out.isEmpty()) {
                int[] last = out.get(out.size() - 1);
                if (last[0] == p[0] && last[1] == p[1]) continue;
            }
            out.add(p);
        }
        for (int i = out.size() - 2; i >= 1; i--) {
            int[] a = out.get(i - 1), b = out.get(i), c = out.get(i + 1);
            if ((a[0] == b[0] && b[0] == c[0]) || (a[1] == b[1] && b[1] == c[1]))
                out.remove(i);
        }
        return out;
    }

    /** 剩下的牌里还有没有能连的一对。 */
    private boolean hasMove() {
        for (int i = 0; i < gridKey.length; i++) {
            if (gridKey[i] == null) continue;
            for (int j = i + 1; j < gridKey.length; j++) {
                if (gridKey[j] == null) continue;
                if (!gridKey[i].equals(gridKey[j])) continue;
                if (gridEn[i] == gridEn[j]) continue;
                if (findPath(i / gridCols, i % gridCols, j / gridCols, j % gridCols) != null)
                    return true;
            }
        }
        return false;
    }

    /** 把剩下的牌在原位置里重新洗一遍。 */
    private void reshuffle() {
        List<int[]> pos = new ArrayList<>();
        List<String> keys = new ArrayList<>(), texts = new ArrayList<>();
        List<Boolean> ens = new ArrayList<>();
        for (int i = 0; i < gridKey.length; i++) {
            if (gridKey[i] == null) continue;
            pos.add(new int[]{i / gridCols, i % gridCols});
            keys.add(gridKey[i]);
            texts.add(gridText[i]);
            ens.add(gridEn[i]);
        }
        if (pos.isEmpty()) return;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) order.add(i);
        Collections.shuffle(order, RND);
        for (int i = 0; i < pos.size(); i++) {
            int k = order.get(i);
            int idx = pos.get(i)[0] * gridCols + pos.get(i)[1];
            gridKey[idx] = keys.get(k);
            gridText[idx] = texts.get(k);
            gridEn[idx] = ens.get(k);
        }
        selR = selC = -1;
    }

    /* ---------------- 14. 单词射击场：打中写着正确答案的气球 ---------------- */
    private ShootView shootView;
    private boolean shootZh2En = true;
    private GameWord shootTarget;

    private void setupShoot() {
        correct = 0; round = 1; total = AppStore.rounds(this);
        nextShoot();
    }

    private void nextShoot() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        shootZh2En = RND.nextBoolean();          // 英译汉 / 汉译英 混合出题
        List<GameWord> three = pickDistinct(3);
        if (three.size() < 2) { finishGame(correct, round - 1); return; }

        final GameWord target = three.get(0);
        shootTarget = target;
        final String[] labels = new String[three.size()];
        final String[] keys = new String[three.size()];
        for (int i = 0; i < three.size(); i++) {
            GameWord w = three.get(i);
            keys[i] = w.word;
            labels[i] = shootZh2En ? shortMeaning(w) : w.word;
        }

        setStatus("第 " + round + "/" + total + " 回合 · " + (shootZh2En ? "英译汉" : "汉译英")
                + " · 打中写着「" + (shootZh2En ? shortMeaning(target) : target.word) + "」的气球");

        LinearLayout card = qcard();
        TextView big = Ui.text(this, shootZh2En ? target.word : shortMeaning(target), 30, CORAL);
        big.setTypeface(null, Typeface.BOLD);
        big.setGravity(Gravity.CENTER);
        big.setOnClickListener(v -> say(target.word));
        card.addView(big);

        TextView tip = Ui.text(this, shootZh2En
                ? "🔊 点单词听读音 · 打中写着它中文意思的那只气球"
                : "打中写着它英文单词的那只气球（点上面先听一遍）", 13, MUTED);
        tip.setGravity(Gravity.CENTER);
        tip.setOnClickListener(v -> say(target.word));
        card.addView(tip);

        shootView = new ShootView(this);
        card.addView(shootView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, tablet() ? 430 : 360)));

        area.removeAllViews();
        area.addView(card);

        shootView.setListener(this::onShootResult);
        shootView.post(() -> shootView.setTargets(
                ShootView.build(labels, keys, 0, round)));
    }

    /** 子弹打中后：判对错、报答案、下一回合。 */
    private void onShootResult(boolean ok, String key) {
        if (answered) return;
        answered = true;
        GameWord target = shootTarget;
        if (target == null) return;
        String ans = target.word + (target.meaning == null || target.meaning.isEmpty()
                ? "" : " = " + shortMeaning(target));
        if (ok) {
            correct++;
            Fx.get(this).ok();
            setStatus("✅ 命中！" + ans);
            say(target.word);
            later(() -> { round++; nextShoot(); }, 1500);
        } else {
            Fx.get(this).no();
            setStatus("❌ 打错了 “" + key + "” · 正确答案是 " + ans);
            say(target.word);
            later(() -> { round++; nextShoot(); }, 2100);
        }
    }

    /* ---------------- 13. 字母泡泡：打乱的字母按顺序点出来 ---------------- */
    private GameWord bubbleWord;
    private String bubbleAnswer = "";
    private int bubblePos = 0, bubbleWrong = 0;
    private FrameLayout bubbleStage;
    private TextView bubbleSlots;
    private boolean bubbleAlive = false;

    private void setupBubble() { correct = 0; round = 1; total = AppStore.rounds(this); nextBubble(); }

    /** 找一个 3~9 个字母的词，太长泡泡铺不下。 */
    private GameWord pickBubbleWord() {
        List<GameWord> src = new ArrayList<>(pool);
        Collections.shuffle(src, RND);
        for (GameWord w : src) {
            String s = w.word == null ? "" : w.word.replaceAll("[^A-Za-z]", "");
            if (s.length() >= 3 && s.length() <= 9) return w;
        }
        for (GameWord w : WordRepo.get(this).builtin()) {
            String s = w.word == null ? "" : w.word.replaceAll("[^A-Za-z]", "");
            if (s.length() >= 3 && s.length() <= 9) return w;
        }
        return null;
    }

    private void nextBubble() {
        if (round > total) { finishGame(correct, total); return; }
        bubbleAlive = false;
        GameWord w = pickBubbleWord();
        if (w == null) { finishGame(correct, round - 1); return; }
        bubbleWord = w;
        bubbleAnswer = w.word.replaceAll("[^A-Za-z]", "").toLowerCase(Locale.US);
        bubblePos = 0; bubbleWrong = 0;
        setStatus("第 " + round + "/" + total + " 回合 · 共有 " + bubbleAnswer.length() + " 个字母");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "🫧 泡泡里是打乱的字母，按顺序点出这个单词", 13, MUTED));
        TextView zh = Ui.text(this, "“" + (w.meaning == null || w.meaning.isEmpty() ? w.word : w.meaning) + "”",
                24, INK);
        zh.setTypeface(null, Typeface.BOLD);
        c.addView(zh);
        bubbleSlots = Ui.text(this, bubbleSlotText(), 28, PURPLE);
        bubbleSlots.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        bubbleSlots.setLetterSpacing(0.10f);
        c.addView(bubbleSlots);

        bubbleStage = new FrameLayout(this);
        bubbleStage.setClipChildren(true);
        c.addView(bubbleStage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 300)));

        Button hint = Ui.button(this, "💡 下一个字母是哪个？", 0xFFE4F9F7, INK, 14);
        hint.setOnClickListener(v -> hintBubble());
        c.addView(hint);

        area.removeAllViews();
        area.addView(c);
        bubbleAlive = true;
        bubbleStage.post(this::buildBubbles);
    }

    private String bubbleSlotText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bubbleAnswer.length(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(i < bubblePos ? Character.toUpperCase(bubbleAnswer.charAt(i)) : '_');
        }
        return sb.toString();
    }

    private int bubbleColor() {
        int[] palette = {0xFFFFE1E8, 0xFFE1F5FE, 0xFFE8F5E9, 0xFFFFF3DC, 0xFFEDE7F6};
        return palette[RND.nextInt(palette.length)];
    }

    private void buildBubbles() {
        if (!bubbleAlive || bubbleStage == null) return;
        final int h = bubbleStage.getHeight();
        final int w = bubbleStage.getWidth();
        if (h <= 0 || w <= 0) {                       // 还没量好尺寸，等下一次布局
            bubbleStage.postDelayed(this::buildBubbles, 60);
            return;
        }
        bubbleStage.removeAllViews();
        List<Character> letters = new ArrayList<>();
        for (char ch : bubbleAnswer.toCharArray()) letters.add(ch);
        Collections.shuffle(letters, RND);
        int size = Ui.dp(this, 52);
        for (char ch : letters) {
            final TextView b = new TextView(this);
            b.setText(String.valueOf(Character.toUpperCase(ch)));
            b.setTextSize(21);
            b.setTypeface(null, Typeface.BOLD);
            b.setGravity(Gravity.CENTER);
            b.setTextColor(INK);
            Ui.round(b, bubbleColor(), 26);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(size, size);
            b.setLayoutParams(p);
            bubbleStage.addView(b);
            b.setX(RND.nextInt(Math.max(1, w - size)));
            final char cc = ch;
            b.setOnClickListener(v -> tapBubble(b, cc, h, w));
            floatBubble(b, h, w);
        }
    }

    /** 一直在往上飘，飘出顶就回到下面重新来。 */
    private void floatBubble(final TextView b, final int h, final int w) {
        if (!bubbleAlive || b.getParent() == null) return;
        int size = Ui.dp(this, 52);
        b.setTranslationY(0f);
        b.setY(h + Ui.dp(this, 6) + RND.nextInt(Ui.dp(this, 40)));
        if (w > size) b.setX(RND.nextInt(w - size));
        long dur = 3600 + RND.nextInt(2600);
        b.animate().translationY(-(h + Ui.dp(this, 36) + size)).setDuration(dur)
                .setInterpolator(new android.view.animation.LinearInterpolator())
                .withEndAction(() -> floatBubble(b, h, w)).start();
    }

    private void tapBubble(TextView b, char c, int h, int w) {
        if (!bubbleAlive || bubblePos >= bubbleAnswer.length()) return;
        if (Character.toLowerCase(c) == bubbleAnswer.charAt(bubblePos)) {
            bubblePos++;
            Fx.get(this).ok();
            popBubble(b);
            if (bubbleSlots != null) bubbleSlots.setText(bubbleSlotText());
            if (bubblePos >= bubbleAnswer.length()) {
                correct++;
                bubbleAlive = false;
                setStatus("✅ 拼对啦！" + bubbleWord.word + " = "
                        + (bubbleWord.meaning == null ? "" : bubbleWord.meaning));
                say(bubbleWord.word);
                later(() -> { round++; nextBubble(); }, 1500);
            } else {
                setStatus("👍 对！下一个是第 " + (bubblePos + 1) + " 个字母");
            }
        } else {
            bubbleWrong++;
            Fx.get(this).no();
            Ui.round(b, CORAL, 26);
            b.setTextColor(WHITE);
            setStatus("❌ 这个不是第 " + (bubblePos + 1) + " 个字母（点错 " + bubbleWrong + " 次）");
            b.postDelayed(() -> { Ui.round(b, bubbleColor(), 26); b.setTextColor(INK); }, 260);
        }
    }

    private void popBubble(TextView b) {
        b.setEnabled(false);
        b.animate().cancel();
        b.animate().scaleX(1.9f).scaleY(1.9f).alpha(0f).setDuration(240)
                .withEndAction(() -> {
                    if (b.getParent() instanceof ViewGroup) ((ViewGroup) b.getParent()).removeView(b);
                }).start();
    }

    /** 提示：把下一个要点的泡泡闪一下黄色，不打断飘动。 */
    private void hintBubble() {
        if (bubbleStage == null || bubblePos >= bubbleAnswer.length()) return;
        char need = bubbleAnswer.charAt(bubblePos);
        String want = String.valueOf(Character.toUpperCase(need));
        for (int i = 0; i < bubbleStage.getChildCount(); i++) {
            View v = bubbleStage.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            if (!want.equalsIgnoreCase(t.getText().toString())) continue;
            Ui.round(t, AMBER, 26);
            t.postDelayed(() -> { Ui.round(t, bubbleColor(), 26); }, 520);
        }
        setStatus("💡 下一个字母是 “" + want + "”，找找黄色的泡泡");
    }

    @Override protected void onDestroy() {
        bubbleAlive = false;
        clearDelayed();
        stopWhackTick();
        stopBomb();
        if (speakTick != null) { handler.removeCallbacks(speakTick); speakTick = null; }
        Speaker.get(this).stop();
        super.onDestroy();
    }
}
