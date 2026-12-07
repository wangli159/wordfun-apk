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

/** 词库仓库：人教精通版小学 8 册 + 人教版初中/高中 + 托福 + 内置趣味词 + 用户导入词。 */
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
    /** 全量索引：教材 / 内置 / 导入 / 托福，供单词查询用 O(1) 命中。 */
    private final Map<String, GameWord> index = new HashMap<>();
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
        buildIndex();
    }

    /** 把全部词条塞进索引，单词查询和例句查询都走这里。 */
    private void buildIndex() {
        index.clear();
        for (GameWord w : builtin) index.putIfAbsent(key(w.word), w);
        for (GameWord w : allTextbook) index.putIfAbsent(key(w.word), w);
        for (GameWord w : custom) index.put(key(w.word), w);   // 自己的词优先
    }

    private String key(String s) {
        return s == null ? "" : s.trim().toLowerCase().replace('’', '\'');
    }

    /** 精确查一个词（不分大小写，容忍首尾空格）。查不到返回 null。 */
    public GameWord find(String raw) {
        String k = key(raw);
        if (k.isEmpty()) return null;
        GameWord w = index.get(k);
        if (w != null) return w;
        // 用户可能只记得词根，退一步找词形变化（-s / -ed / -ing）
        String[] tails = {"s", "es", "ed", "d", "ing", "er", "est", "ly"};
        for (String t : tails) {
            if (k.length() > t.length() + 2 && k.endsWith(t)) {
                GameWord base = index.get(k.substring(0, k.length() - t.length()));
                if (base != null) return base;
            }
        }
        return null;
    }

    /** 前缀联想：输入 ab 就列出所有以 ab 开头的词，最多 n 个。 */
    public List<GameWord> suggest(String raw, int n) {
        String k = key(raw);
        List<GameWord> out = new ArrayList<>();
        if (k.isEmpty()) return out;
        List<String> keys = new ArrayList<>(index.keySet());
        Collections.sort(keys);
        for (String s : keys) {
            if (s.startsWith(k)) {
                out.add(index.get(s));
                if (out.size() >= n) break;
            }
        }
        // 前缀没有的话，用「包含」兜底，防止用户记错开头
        if (out.isEmpty() && k.length() >= 3) {
            for (String s : keys) {
                if (s.contains(k)) {
                    out.add(index.get(s));
                    if (out.size() >= n) break;
                }
            }
        }
        return out;
    }

    /**
     * 例句：内置词用真人写的句子，其余词按词性套用常用句型。
     * 返回 {英文, 中文}，永远不为 null。
     */
    public String[] example(GameWord w) {
        if (w == null || w.word == null) return new String[]{"", ""};
        String word = w.word.trim();
        for (WordData.Word b : WordData.WORDS) {
            if (b.word.equalsIgnoreCase(word) && b.sentence != null) {
                return new String[]{b.sentence, b.sentenceCn == null ? "" : b.sentenceCn};
            }
        }
        String zh = w.meaning == null ? "" : w.meaning;
        String core = coreMeaning(zh);
        String pos = posOf(zh);
        if (pos.startsWith("v")) {
            return new String[]{"I " + lowerFirst(word) + " every day.",
                    "我每天" + (core.isEmpty() ? "都做这件事" : "都" + core) + "。"};
        }
        if (pos.startsWith("a")) {
            return new String[]{"It looks " + lowerFirst(word) + " today.",
                    "它今天看起来很" + (core.isEmpty() ? "不错" : core) + "。"};
        }
        if (pos.startsWith("ad")) {
            return new String[]{"She does it " + lowerFirst(word) + ".",
                    "她" + (core.isEmpty() ? "这样" : core) + "地做这件事。"};
        }
        String art = "aeiou".indexOf(Character.toLowerCase(word.charAt(0))) >= 0 ? "an " : "a ";
        return new String[]{"This is " + art + lowerFirst(word) + ".",
                "这是" + (core.isEmpty() ? "它" : core) + "。"};
    }

    /** 从「n. 尺子；统治者」里取出「尺子」这种能读的中文核心义。 */
    public String coreMeaning(String zh) {
        if (zh == null) return "";
        String s = zh.trim();
        s = s.replaceAll("^(n|v|vt|vi|adj|adv|a|ad|prep|conj|pron|num|art|int)\\.?\\s*", "");
        s = s.replaceAll("^\\d+\\s*", "");
        int cut = s.length();
        for (String sep : new String[]{"；", ";", "，", ",", "、", "（", "(", " "}) {
            int i = s.indexOf(sep);
            if (i > 0 && i < cut) cut = i;
        }
        s = s.substring(0, cut).trim();
        return s.length() > 12 ? s.substring(0, 12) : s;
    }

    private String posOf(String zh) {
        if (zh == null) return "";
        String s = zh.trim().toLowerCase();
        if (s.startsWith("adj") || s.startsWith("a.")) return "adj";
        if (s.startsWith("adv") || s.startsWith("ad.")) return "adv";
        if (s.startsWith("v")) return "v";
        if (s.startsWith("n")) return "n";
        return "n";
    }

    private String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    /** 这个词在哪一册、哪个单元（查不到返回空串）。 */
    public String where(GameWord w) {
        if (w == null) return "";
        if (w.custom) return "我的词库";
        if (w.bookTitle == null) return "";
        if (w.unit == null || w.unit.isEmpty()) return w.bookTitle;
        return w.bookTitle + " · " + w.unit;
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
            case "toefl":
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
        if (bookId.contains("toefl")) return "toefl";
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
        buildIndex();
    }

    public int addCustom(List<String> words) {
        int added = 0;
        boolean valid = false;
        for (String raw : words) {
            String w = raw.trim().replaceAll("^[-•\\d.\\s]+", "").trim();
            if (w.isEmpty() || !w.matches("[A-Za-z][A-Za-z' -]{0,39}")) continue;
            valid = true;
            String key = w.toLowerCase();
            boolean exists = false;
            for (GameWord g : custom) if (g.word.equalsIgnoreCase(w)) { exists = true; break; }
            if (exists) continue;
            GameWord g = new GameWord(w, lookup(w), "");
            g.custom = true; g.emoji = "✏️"; g.bookTitle = "我的词库";
            custom.add(g); added++;
        }
        if (added > 0) saveCustom();
        // 哪怕这批词全都在词库里了，也把训练词库切到「我的导入词」——
        // 否则会出现「我选了词、游戏还是内置词」的错觉
        if (valid) AppStore.setTrainSource(ctx, "custom");
        return added;
    }

    /** 导入「单词 + 中文意思」对，供英译汉 / 汉译英针对性训练使用。 */
    public int addCustomPairs(List<String[]> pairs) {
        int added = 0;
        boolean valid = false;
        for (String[] pair : pairs) {
            if (pair == null || pair.length == 0) continue;
            String w = pair[0] == null ? "" : pair[0].trim()
                    .replaceAll("^[-•\\d.\\s]+", "").trim();
            if (w.isEmpty() || !w.matches("[A-Za-z][A-Za-z' -]{0,39}")) continue;
            valid = true;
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
        if (added > 0) saveCustom();
        // 同上：这批词即使已经在词库里，也要把训练词库指到「我的导入词」
        if (valid) AppStore.setTrainSource(ctx, "custom");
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
