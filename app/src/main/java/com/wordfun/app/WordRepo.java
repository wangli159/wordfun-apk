package com.wordfun.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 词库仓库：人教精通版 8 册 + PEP 小学/初中/高中 20 册 + 内置趣味词 + 用户导入词。 */
public final class WordRepo {

    public static final class Book {
        public String id, title, stage;
        public int count;
        public final List<String> unitTitles = new ArrayList<>();
        public final Map<String, List<GameWord>> units = new LinkedHashMap<>();
    }

    private static WordRepo instance;
    private final List<Book> books = new ArrayList<>();
    private final List<GameWord> allTextbook = new ArrayList<>();
    private final List<GameWord> builtin = new ArrayList<>();
    private final Map<String, String> meaningIndex = new HashMap<>();
    private List<GameWord> custom = new ArrayList<>();
    /** 用户自己上传的训练句子，{英文句子, 中文}，用于语法挖空与整句朗读。 */
    private final List<String[]> sentences = new ArrayList<>();
    private final Context ctx;

    private WordRepo(Context c) { this.ctx = c.getApplicationContext(); load(); }

    public static synchronized WordRepo get(Context c) {
        if (instance == null) instance = new WordRepo(c);
        return instance;
    }

    private String asset(String name) {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(ctx.getAssets().open("textbooks/" + name), "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    private void load() {
        // 内置趣味词（带剧场脚本）
        for (WordData.Word w : WordData.WORDS) {
            GameWord g = new GameWord(w.word, w.meaning, w.phonetic);
            g.skit = w.skit; g.emoji = w.emoji; g.bookTitle = "趣味词库";
            builtin.add(g);
            meaningIndex.put(w.word.toLowerCase(), w.meaning);
        }

        try {
            JSONObject idx = new JSONObject(asset("index.json"));
            JSONArray arr = idx.optJSONArray("books");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject bo = arr.getJSONObject(i);
                    Book b = new Book();
                    b.id = bo.optString("id");
                    b.title = bo.optString("title");
                    b.stage = bo.optString("stage");
                    b.count = bo.optInt("words");
                    books.add(b);

                    JSONObject data = new JSONObject(asset(b.id + ".json"));
                    JSONArray units = data.optJSONArray("units");
                    if (units == null) continue;
                    for (int u = 0; u < units.length(); u++) {
                        JSONObject uo = units.getJSONObject(u);
                        String utitle = uo.optString("title", "Unit " + (u + 1));
                        b.unitTitles.add(utitle);
                        List<GameWord> list = new ArrayList<>();
                        JSONArray ws = uo.optJSONArray("words");
                        if (ws != null) {
                            for (int k = 0; k < ws.length(); k++) {
                                JSONObject wo = ws.getJSONObject(k);
                                String en = wo.optString("en").trim();
                                if (en.isEmpty()) continue;
                                String zh = shorten(wo.optString("zh"));
                                GameWord g = new GameWord(en, zh, wo.optString("phonetic"));
                                g.bookId = b.id; g.bookTitle = b.title; g.unit = utitle;
                                g.emoji = emojiFor(en, b.stage);
                                list.add(g);
                                allTextbook.add(g);
                                meaningIndex.putIfAbsent(en.toLowerCase(), zh);
                            }
                        }
                        b.units.put(utitle, list);
                    }
                }
            }
        } catch (Exception ignored) {}

        loadCustom();
        loadSentences();
    }

    private String shorten(String zh) {
        if (zh == null) return "";
        int i = zh.indexOf('；');
        if (i > 0) zh = zh.substring(0, i);
        i = zh.indexOf(';');
        if (i > 0) zh = zh.substring(0, i);
        return zh.trim();
    }

    private String emojiFor(String en, String stage) {
        String s = en.toLowerCase();
        if (s.contains("apple") || s.contains("banana")) return "🍎";
        if (s.contains("cat") || s.contains("dog") || s.contains("animal")) return "🐱";
        if (s.contains("book") || s.contains("pencil") || s.contains("pen")) return "📖";
        if (s.contains("run") || s.contains("jump") || s.contains("play")) return "🏃";
        if (s.contains("happy") || s.contains("like") || s.contains("love")) return "😄";
        if (s.contains("sun") || s.contains("rain") || s.contains("tree")) return "🌈";
        return "primary".equals(stage) ? "🧸" : "📚";
    }

    public List<Book> books() { return books; }
    public List<GameWord> builtin() { return builtin; }
    public List<GameWord> allTextbook() { return allTextbook; }
    public List<GameWord> custom() { return custom; }
    public List<String[]> customSentences() { return sentences; }

    public List<GameWord> wordsFor(String source) {
        List<GameWord> out = new ArrayList<>();
        if (source == null) source = "all";
        switch (source) {
            case "custom": out.addAll(custom); break;
            case "builtin": out.addAll(builtin); break;
            case "jingtong":
                for (GameWord w : allTextbook)
                    if (w.bookId != null && w.bookId.startsWith("jt-")) out.add(w);
                break;
            case "primary":
            case "junior":
            case "senior":
                for (GameWord w : allTextbook) if (source.equals(stageOf(w.bookId))) out.add(w);
                break;
            case "all":
                out.addAll(builtin); out.addAll(allTextbook); out.addAll(custom); break;
            default:
                for (GameWord w : allTextbook) if (source.equals(w.bookId)) out.add(w);
        }
        return dedupe(out);
    }

    private String stageOf(String bookId) {
        if (bookId == null) return "";
        if (bookId.contains("primary")) return "primary";
        if (bookId.contains("junior")) return "junior";
        if (bookId.contains("senior")) return "senior";
        return "";
    }

    private List<GameWord> dedupe(List<GameWord> in) {
        Map<String, GameWord> m = new LinkedHashMap<>();
        for (GameWord w : in) if (w != null && w.word != null) {
            m.putIfAbsent(w.word.toLowerCase(), w);
        }
        return new ArrayList<>(m.values());
    }

    public String lookup(String en) {
        if (en == null) return "";
        String v = meaningIndex.get(en.toLowerCase().trim());
        return v == null ? "" : v;
    }

    private void loadCustom() {
        custom = new ArrayList<>();
        try {
            String raw = AppStore.get(ctx, "custom_words", "[]");
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                GameWord g = new GameWord(o.optString("word"), o.optString("meaning"),
                        o.optString("phonetic"));
                g.custom = true;
                g.emoji = "✏️";
                custom.add(g);
            }
        } catch (Exception ignored) {}
    }

    public void saveCustom() {
        JSONArray a = new JSONArray();
        for (GameWord g : custom) {
            JSONObject o = new JSONObject();
            try {
                o.put("word", g.word); o.put("meaning", g.meaning);
                o.put("phonetic", g.phonetic == null ? "" : g.phonetic);
            } catch (Exception ignored) {}
            a.put(o);
        }
        AppStore.set(ctx, "custom_words", a.toString());
    }

    public int addCustom(List<String> words) {
        int added = 0;
        for (String raw : words) {
            String w = raw.trim().replaceAll("^[-•\\d.\\s]+", "").trim();
            if (w.isEmpty() || !w.matches("[A-Za-z][A-Za-z' -]{0,39}")) continue;
            String key = w.toLowerCase();
            boolean exists = false;
            for (GameWord g : custom) if (g.word.equalsIgnoreCase(w)) { exists = true; break; }
            if (exists) continue;
            GameWord g = new GameWord(w, lookup(w), "");
            g.custom = true; g.emoji = "✏️"; g.bookTitle = "我的词库";
            custom.add(g); added++;
        }
        if (added > 0) {
            saveCustom();
            AppStore.setTrainSource(ctx, "custom");   // 导入即生效：所有小游戏和训练都用这批词
        }
        return added;
    }

    /** 导入「单词 + 中文意思」对，供英译汉 / 汉译英针对性训练使用。 */
    public int addCustomPairs(List<String[]> pairs) {
        int added = 0;
        for (String[] pair : pairs) {
            if (pair == null || pair.length == 0) continue;
            String w = pair[0] == null ? "" : pair[0].trim()
                    .replaceAll("^[-•\\d.\\s]+", "").trim();
            if (w.isEmpty() || !w.matches("[A-Za-z][A-Za-z' -]{0,39}")) continue;
            String meaning = pair.length > 1 && pair[1] != null ? pair[1].trim() : "";
            if (meaning.isEmpty()) meaning = lookup(w);
            boolean exists = false;
            for (GameWord g : custom) if (g.word.equalsIgnoreCase(w)) {
                if (meaning.isEmpty() && g.meaning != null && !g.meaning.isEmpty()) {
                    // 保留已有释义
                } else {
                    g.meaning = meaning;
                }
                exists = true; break;
            }
            if (exists) continue;
            GameWord g = new GameWord(w, meaning, "");
            g.custom = true; g.emoji = "✏️"; g.bookTitle = "我的词库";
            custom.add(g); added++;
        }
        if (added > 0) {
            saveCustom();
            AppStore.setTrainSource(ctx, "custom");
        }
        return added;
    }

    public void removeCustom(int index) {
        if (index >= 0 && index < custom.size()) { custom.remove(index); saveCustom(); }
    }

    public void setMeaning(int index, String meaning) {
        if (index >= 0 && index < custom.size()) {
            custom.get(index).meaning = meaning;
            saveCustom();
        }
    }

    /* ---------------- 用户上传的训练句子 ---------------- */

    private void loadSentences() {
        sentences.clear();
        try {
            JSONArray a = new JSONArray(AppStore.get(ctx, "custom_sentences", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String en = o.optString("en").trim();
                if (en.isEmpty()) continue;
                sentences.add(new String[]{en, o.optString("zh")});
            }
        } catch (Exception ignored) {}
    }

    public void saveSentences() {
        JSONArray a = new JSONArray();
        for (String[] s : sentences) {
            JSONObject o = new JSONObject();
            try {
                o.put("en", s[0]);
                o.put("zh", s.length > 1 && s[1] != null ? s[1] : "");
            } catch (Exception ignored) {}
            a.put(o);
        }
        AppStore.set(ctx, "custom_sentences", a.toString());
    }

    /** 追加训练句子（按英文原文去重），返回实际新增条数。 */
    public int addSentences(List<String[]> in) {
        int added = 0;
        for (String[] s : in) {
            if (s == null || s.length == 0 || s[0] == null) continue;
            String en = s[0].trim().replaceAll("\\s+", " ");
            if (en.length() < 3) continue;
            boolean dup = false;
            for (String[] old : sentences) if (old[0].equalsIgnoreCase(en)) { dup = true; break; }
            if (dup) continue;
            sentences.add(new String[]{en, s.length > 1 && s[1] != null ? s[1].trim() : ""});
            added++;
        }
        if (added > 0) saveSentences();
        return added;
    }

    public void removeSentence(int index) {
        if (index >= 0 && index < sentences.size()) { sentences.remove(index); saveSentences(); }
    }

    public void clearSentences() { sentences.clear(); saveSentences(); }

    /** 清空用户词库（连带把训练词库回退到教材全量，避免留下空词库）。 */
    public void clearCustom() {
        custom.clear();
        saveCustom();
        if ("custom".equals(AppStore.trainSource(ctx))) AppStore.setTrainSource(ctx, "all");
    }

    public void reload() { load(); }
}
