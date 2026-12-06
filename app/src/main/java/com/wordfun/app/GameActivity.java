package com.wordfun.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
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
 * 十款小游戏。词库统一来自「导入的词 / 教材词 / 内置词」，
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
        TextView title = Ui.text(this, name, 19, INK);
        title.setTypeface(null, Typeface.BOLD);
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
        if ("jingtong".equals(s)) return "小学 人教精通版";
        if ("primary".equals(s)) return "小学 PEP";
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
                b.setTextSize(13);
                b.setAllCaps(false);
                Ui.round(b, flipMatched[i] ? GREEN : (flipOpen[i] ? PURPLE : 0xFFF1EBF8), 12);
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
        Ui.round(b, PURPLE, 12);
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
        c.addView(Ui.text(this, w.emoji == null ? "📚" : w.emoji, 46, INK));
        c.addView(Ui.text(this, "“" + (w.meaning == null ? w.word : w.meaning) + "” 的英文怎么拼？", 14, MUTED));
        final TextView slots = Ui.text(this, "", 23, INK);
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
        c.addView(Ui.text(this, "🔍", 40, INK));
        TextView q = Ui.text(this, gq.q, 17, INK);
        q.setTypeface(null, Typeface.BOLD);
        q.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12));
        c.addView(q);
        final List<Button> bs = new ArrayList<>();
        for (int i = 0; i < gq.options.length; i++) {
            final int idx = i;
            Button b = Ui.button(this, gq.options[i], 0xFFF3EFF8, INK, 15);
            b.setOnClickListener(v -> answerGrammar(idx, bs));
            bs.add(b); c.addView(b);
        }
        // 答完后在这里显示完整句子，边看边听
        grammarFullLine = Ui.text(this, "", 15, INK);
        grammarFullLine.setPadding(Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 6));
        c.addView(grammarFullLine);
        area.removeAllViews(); area.addView(c);
    }

    private String fullSentence(WordData.GrammarQ q) {
        String s = q.q.replace("___", " " + q.options[q.answer] + " ");
        return s.replaceAll("\\s+", " ").trim();
    }

    private void answerGrammar(int i, List<Button> bs) {
        if (answered) return;
        answered = true;
        boolean ok = i == gq.answer;
        if (ok) correct++;
        Ui.round(bs.get(i), ok ? GREEN : CORAL, 14);
        bs.get(i).setTextColor(WHITE);
        if (!ok) { Ui.round(bs.get(gq.answer), GREEN, 14); bs.get(gq.answer).setTextColor(WHITE); }

        String full = fullSentence(gq);
        setStatus((ok ? "✅ 答对啦！" : "❌ 正确答案：" + gq.options[gq.answer]) + "  " + gq.tip);
        if (grammarFullLine != null) {
            grammarFullLine.setText("🔈 完整句子：" + full);
            grammarFullLine.setTextColor(ok ? GREEN : INK);
        }
        // 公布答案时把整句从头读一遍，加深一遍记忆
        sayLater(full, 450);
        later(() -> { round++; nextGrammar(); }, 3900);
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
        c.addView(Ui.text(this, "🌏 看英文，选中文意思", 13, MUTED));
        TextView en = Ui.text(this, e2cWord.word, 28, INK);
        en.setTypeface(null, Typeface.BOLD);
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
        c.addView(Ui.text(this, "🈶 看中文，选英文单词", 13, MUTED));
        TextView zh = Ui.text(this, c2eWord.meaning, 24, INK);
        zh.setTypeface(null, Typeface.BOLD);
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

    private void setupWhack() { correct = 0; round = 1; total = Math.max(6, AppStore.rounds(this)); lives = 3; nextWhack(); }

    private void nextWhack() {
        if (round > total || lives <= 0) { finishGame(correct, total); return; }
        whackLocked = false; up = -1;
        List<GameWord> three = pickWords(3);
        if (three.isEmpty()) { finishGame(correct, round - 1); return; }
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
                    Ui.round(holes.get(up), AMBER, 12);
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
        final TextView hint = Ui.text(this, "⚡ 记住这个词，1.5 秒后就消失", 12, MUTED);
        final TextView big = Ui.text(this, flashWord.word, 34, INK);
        big.setTypeface(null, Typeface.BOLD);
        c.addView(hint);
        c.addView(big);

        final LinearLayout box = Ui.col(this);
        box.setVisibility(View.GONE);
        final List<Button> btns = new ArrayList<>();
        for (int i = 0; i < opts.size(); i++) {
            final GameWord w = opts.get(i);
            final Button b = Ui.button(this, w.meaning == null ? w.word : w.meaning,
                    0xFFF3EFF8, INK, 15);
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
        final TextView timer = Ui.text(this, "💣 8", 26, CORAL);
        timer.setTypeface(null, Typeface.BOLD);
        c.addView(timer);
        c.addView(Ui.text(this, "限时选出正确的英文，把炸弹拆掉！", 12, MUTED));
        TextView zh = Ui.text(this, bombWord.meaning, 24, INK);
        zh.setTypeface(null, Typeface.BOLD);
        c.addView(zh);

        final List<Button> btns = new ArrayList<>();
        int cols = tablet() ? 2 : 1;
        for (int i = 0; i < opts.size(); i += cols) {
            LinearLayout row = Ui.row(this);
            for (int j = i; j < Math.min(i + cols, opts.size()); j++) {
                final GameWord w = opts.get(j);
                final Button b = Ui.button(this, w.word, 0xFFF3EFF8, INK, 16);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1);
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
        if (ok) correct++;
        else {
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

    /* ---------------- 10. 听写小达人：听发音写单词 ---------------- */
    private GameWord dictWord;

    private void setupDictation() { correct = 0; round = 1; total = AppStore.rounds(this); nextDictation(); }

    private void nextDictation() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        List<GameWord> picked = pickWords(1);
        if (picked.isEmpty()) { finishGame(correct, round - 1); return; }
        dictWord = picked.get(0);
        String cleaned = dictWord.word.replaceAll("[^A-Za-z]", "");
        if (cleaned.isEmpty()) cleaned = "word";
        final String answer = cleaned;
        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "✍️ 听发音，把单词写出来", 13, MUTED));
        c.addView(Ui.text(this, "“" + (dictWord.meaning == null ? "" : dictWord.meaning) + "”",
                20, INK));
        c.addView(Ui.text(this, "首字母 " + answer.substring(0, 1).toUpperCase(Locale.US)
                + " · 共 " + answer.length() + " 个字母", 12, MUTED));

        final EditText in = new EditText(this);
        in.setHint("在这里输入单词");
        in.setSingleLine(true);
        in.setTextSize(18);
        Ui.round(in, 0xFFF7F3FA, 12);
        in.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        c.addView(in, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));

        Button re = Ui.button(this, "🔊 再听一遍", 0xFFE4F9F7, INK, 14);
        re.setOnClickListener(v -> say(dictWord.word));
        c.addView(re);

        final TextView feed = Ui.text(this, "", 13, MUTED);
        c.addView(feed);

        Button check = Ui.button(this, "检查 ✅", CORAL, WHITE, 14);
        check.setOnClickListener(v -> {
            if (answered) return;
            String got = in.getText().toString().trim();
            if (got.isEmpty()) { feed.setText("先写一点吧～"); return; }
            answered = true;
            boolean ok = got.equalsIgnoreCase(answer);
            if (ok) correct++;
            feed.setText(ok ? "✅ 拼写正确！" + answer : "❌ 正确拼写：" + answer);
            feed.setTextColor(ok ? GREEN : CORAL);
            say(answer);
            later(() -> { round++; nextDictation(); }, 1700);
        });
        c.addView(check);

        area.removeAllViews();
        area.addView(c);
        sayLater(answer, 500);
    }

    /* ---------------- 11. 拆词小工匠：拆开零件再拼回来 ---------------- */

    private void setupSplit() { correct = 0; round = 1; total = AppStore.rounds(this); nextSplit(); }

    /** 随机找一个拆得出 2 块以上的词，优先能拆出词缀 / 复合词的。 */
    private GameWord pickSplittable() {
        List<GameWord> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, RND);
        GameWord fallback = null;
        int tried = 0;
        for (GameWord w : shuffled) {
            if (++tried > 90) break;
            if (w.word == null || w.word.length() < 4) continue;
            if (WordBreak.parts(w.word).size() < 2) continue;
            if (WordBreak.hasAffix(w.word)) return w;
            if (fallback == null) fallback = w;
        }
        return fallback;
    }

    private void nextSplit() {
        if (round > total) { finishGame(correct, total); return; }
        answered = false;
        GameWord target = pickSplittable();
        if (target == null) { finishGame(correct, round - 1); return; }

        final String word = target.word;
        final List<WordBreak.Part> parts = WordBreak.parts(word);
        if (parts.size() < 2) { finishGame(correct, round - 1); return; }

        setStatus("第 " + round + "/" + total + " 题 · 答对 " + correct + " 题");

        LinearLayout c = qcard();
        c.addView(Ui.text(this, "✂️ 按顺序点零件，把这个单词拼出来", 13, MUTED));

        TextView big = Ui.text(this, word, 26, INK);
        big.setTypeface(null, Typeface.BOLD);
        big.setGravity(Gravity.CENTER);
        c.addView(big);

        TextView slot = Ui.text(this, "", 19, PURPLE);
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

        TextView feed = Ui.text(this, "", 13, MUTED);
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
            Button b = Ui.button(this, label, 0xFFF2EDFF, INK, 15);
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

        area.removeAllViews();
        area.addView(c);
    }

    @Override protected void onDestroy() {
        clearDelayed();
        stopWhackTick();
        stopBomb();
        if (speakTick != null) { handler.removeCallbacks(speakTick); speakTick = null; }
        Speaker.get(this).stop();
        super.onDestroy();
    }
}
