package com.wordfun.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** 学习进度保存在手机本地。 */
public final class AppStore {
    private static final String P = "wordfun_store";
    private AppStore() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(P, Context.MODE_PRIVATE);
    }

    public static int getInt(Context c, String key, int def) { return sp(c).getInt(key, def); }
    public static void setInt(Context c, String key, int v) { sp(c).edit().putInt(key, v).apply(); }
    public static String get(Context c, String key, String def) { return sp(c).getString(key, def); }
    public static void set(Context c, String key, String v) { sp(c).edit().putString(key, v).apply(); }

    /** 0 = 美式发音，1 = 英式发音 */
    public static int accent(Context c) { return getInt(c, "accent", 0); }
    public static void setAccent(Context c, int a) { setInt(c, "accent", a); }

    /** 当前游戏训练词库来源 */
    public static String trainSource(Context c) { return get(c, "trainSource", "builtin"); }
    public static void setTrainSource(Context c, String s) { set(c, "trainSource", s); }

    /** 每局玩几个词（题目数），可选 5 / 8 / 10 / 15 / 20 */
    public static int rounds(Context c) { return getInt(c, "rounds", 6); }
    public static void setRounds(Context c, int n) { setInt(c, "rounds", n); }

    public static int stars(Context c) { return getInt(c, "stars", 0); }
    public static int games(Context c) { return getInt(c, "games", 0); }
    public static int correct(Context c) { return getInt(c, "correct", 0); }
    public static int wordIndex(Context c) { return getInt(c, "wordIndex", 0); }

    public static void addStars(Context c, int n) {
        setInt(c, "stars", stars(c) + n);
        setInt(c, "games", games(c) + 1);
    }
    public static void addCorrect(Context c, int n) { setInt(c, "correct", correct(c) + n); }

    @SuppressWarnings("unchecked")
    public static Set<String> stringSet(Context c, String key) {
        return new HashSet<>(sp(c).getStringSet(key, new HashSet<String>()));
    }
    public static void setStringSet(Context c, String key, Set<String> v) {
        sp(c).edit().putStringSet(key, new HashSet<>(v)).apply();
    }

    public static Set<String> learned(Context c) {
        return new HashSet<>(sp(c).getStringSet("learned", new HashSet<String>()));
    }
    public static void markLearned(Context c, String word) {
        Set<String> s = learned(c);
        if (s.add(word)) sp(c).edit().putStringSet("learned", s).apply();
    }
    public static void reset(Context c) { sp(c).edit().clear().apply(); }
}
