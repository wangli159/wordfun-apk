package com.wordfun.app;

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 全局发音器。四级策略，保证一定有声音：
 *
 * 1. 整句 / 单词的内置离线音频（{@link VoicePack}）—— APK 自带，不依赖手机系统。
 * 2. 整句没录过时，把句子拆成「常用骨架（it is an）+ 单词」逐段拼着念，
 *    这样语法题里运行时生成的句子、孩子自己导入的句子也都有声音。
 * 3. 系统 TTS —— 只用于拼不出来的部分。
 * 4. 全都不行时把原因写到状态行里，不再无声无息。
 */
public final class Speaker {

    private static Speaker instance;

    /** 常用句子骨架（与 voice4.zip 里合成的短语一一对应，匹配时长的优先）。 */
    private static final String[] FRAMES = {
            "nice to meet you", "how old are you", "would you like", "you are welcome",
            "what about you", "good afternoon", "good evening", "thank you", "excuse me",
            "good morning", "good night", "see you", "come here", "go there", "very good",
            "let us", "i like", "i have", "i can", "i want", "my name is", "how are you",
            "what color", "what time", "a lot of", "i would like", "here you are",
            "i am sorry", "how much", "look at the", "listen to the", "it is not",
            "i am not", "do not", "does not", "did not",
            "it is a", "it is an", "it is the", "this is a", "this is an", "this is the",
            "there is a", "there is an", "there are", "i am a", "i am an", "he is a",
            "she is a", "they are", "we are", "you are", "do you", "can you", "is it",
            "are they", "what is", "where is", "how many", "how old", "in the", "on the",
            "at the", "to the", "of the", "can i", "may i", "i don't", "i can't",
            "i'm fine"
    };

    private final Context ctx;
    private final VoicePack voice;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextToSpeech tts;
    private boolean ready = false;       // 系统 TTS 是否就绪
    private boolean engineFail = false;
    private int accent = 0;              // 0 美式 en-US，1 英式 en-GB
    private String pending = null;
    private String ttsStatus = "正在初始化系统语音引擎…";

    /** 逐段拼接朗读用的状态。 */
    private List<String[]> chain;
    private int chainAt;
    private Runnable chainTask;

    private Speaker(Context c) {
        this.ctx = c.getApplicationContext();
        this.voice = VoicePack.get(ctx);
        init();
    }

    public static synchronized Speaker get(Context c) {
        if (instance == null) instance = new Speaker(c);
        return instance;
    }

    private void init() {
        try {
            tts = new TextToSpeech(ctx, state -> {
                if (state != TextToSpeech.SUCCESS) {
                    ready = false;
                    engineFail = true;
                    ttsStatus = "系统语音引擎不可用";
                    return;
                }
                ready = true;
                engineFail = false;
                try {
                    tts.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build());
                } catch (Throwable ignored) {}
                applyLang();
                if (pending != null) {
                    String p = pending;
                    pending = null;
                    speak(p);
                }
            });
        } catch (Throwable t) {
            engineFail = true;
            ttsStatus = "本机没有可用的语音引擎";
        }
    }

    public void setAccent(int a) {
        accent = a;
        if (ready) applyLang();
    }

    private void applyLang() {
        if (!ready || tts == null) return;
        Locale want = accent == 1 ? Locale.UK : Locale.US;
        int r = tts.setLanguage(want);
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            Locale alt = accent == 1 ? Locale.US : Locale.ENGLISH;
            r = tts.setLanguage(alt);
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                r = tts.setLanguage(Locale.ENGLISH);
            }
        }
        boolean ok = (r == TextToSpeech.LANG_AVAILABLE
                || r == TextToSpeech.LANG_COUNTRY_AVAILABLE
                || r == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE);
        tts.setSpeechRate(0.92f);
        tts.setPitch(1.0f);
        ttsStatus = ok ? "系统语音可用" : "手机缺英语语音库";
    }

    private boolean volumeZero() {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 朗读一段文字：整句音频 → 短语+单词拼接 → 系统 TTS。 */
    public void say(String text) {
        if (text == null || text.trim().isEmpty()) return;
        stopChain();
        if (voice.play(text, accent)) return;          // 整句/单词有内置音频
        List<String[]> parts = assemble(text);
        if (parts != null && !parts.isEmpty()) {       // 拆成骨架和单词，逐段念
            startChain(parts);
            return;
        }
        if (!ready) {
            pending = text;                            // 系统引擎还没起来，等就绪再读
            return;
        }
        speak(text);
    }

    /** 这句话能否用内置语音念出来（整句或拼接都算）。 */
    public boolean canSpeak(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        if (voice.has(text, accent) || voice.has(text, accent == 1 ? 0 : 1)) return true;
        return assemble(text) != null;
    }

    /**
     * 把句子拆成「短语 / 单词」序列，每段都必须在语音包里命中，否则返回 null。
     * 返回的每个元素是 {文本, 后面的停顿毫秒}。
     */
    private List<String[]> assemble(String text) {
        String t = text.trim().replaceAll("\\s+", " ");
        if (t.isEmpty() || t.length() > 220) return null;
        String[] toks = t.split(" ");
        List<String[]> out = new ArrayList<>();
        int i = 0;
        while (i < toks.length) {
            String hit = null;
            int used = 0;
            for (int len = Math.min(3, toks.length - i); len >= 1 && hit == null; len--) {
                StringBuilder sb = new StringBuilder();
                for (int k = 0; k < len; k++) {
                    if (k > 0) sb.append(' ');
                    sb.append(clean(toks[i + k]));
                }
                String piece = sb.toString().trim();
                if (piece.isEmpty()) continue;
                if (voice.has(piece, accent) || voice.has(piece, accent == 1 ? 0 : 1)) {
                    // 多词短语必须在骨架表里，避免把两个词硬拼成奇怪的短语
                    if (len == 1 || isFrame(piece)) { hit = piece; used = len; }
                }
            }
            if (hit == null) return null;
            out.add(new String[]{hit, String.valueOf(pauseOf(toks[i + used - 1]))});
            i += used;
            if (out.size() > 40) return null;          // 太长就不拼了，交给 TTS
        }
        return out;
    }

    private boolean isFrame(String piece) {
        for (String f : FRAMES) if (f.equals(piece)) return true;
        return false;
    }

    /** 去掉标点，语音包里的键是纯单词。 */
    private String clean(String tok) {
        return tok == null ? "" : tok.replaceAll("[^A-Za-z'’]", "").replace('’', '\'').toLowerCase(Locale.ROOT);
    }

    /** 句末停久一点，逗号稍停，其他连读。 */
    private int pauseOf(String raw) {
        if (raw == null || raw.isEmpty()) return 90;
        char c = raw.charAt(raw.length() - 1);
        if (c == '.' || c == '!' || c == '?') return 260;
        if (c == ',' || c == ';' || c == ':' || c == '—') return 150;
        return 95;
    }

    private void startChain(List<String[]> parts) {
        chain = parts;
        chainAt = 0;
        stepChain();
    }

    private void stepChain() {
        if (chain == null) return;
        if (chainAt >= chain.size()) { chain = null; return; }
        String[] seg = chain.get(chainAt++);
        int d = voice.playDuration(seg[0], accent);
        if (d < 0) d = 300;
        int gap = 90 + Integer.parseInt(seg[1]);
        chainTask = this::stepChain;
        ui.postDelayed(chainTask, Math.min(20000, d + gap));
    }

    private void stopChain() {
        if (chainTask != null) { ui.removeCallbacks(chainTask); chainTask = null; }
        chain = null;
    }

    /** 只走内置语音包；用于必须标准发音的场景（如单词卡）。 */
    public boolean sayBuiltin(String text) {
        return voice.play(text, accent);
    }

    public boolean hasBuiltin(String text) {
        return voice.has(text, accent);
    }

    private void speak(String text) {
        if (tts == null) return;
        int r = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wordfun-" + System.nanoTime());
        if (r == TextToSpeech.ERROR) ttsStatus = "系统语音引擎拒绝了这次请求";
    }

    public void stop() {
        stopChain();
        voice.stop();
        if (tts != null) tts.stop();
    }

    public void shutdown() {
        try {
            stopChain();
            voice.stop();
            if (tts != null) { tts.stop(); tts.shutdown(); }
        } catch (Throwable ignored) {}
        tts = null;
        ready = false;
        synchronized (Speaker.class) { instance = null; }
    }

    /** 供界面显示：现在到底靠什么发声。 */
    public String status() {
        if (volumeZero()) return "语音就绪，但媒体音量为 0 —— 请按音量键调大";
        if (voice.isReady()) {
            return "内置" + (accent == 1 ? "英式" : "美式")
                    + "离线语音包已就绪 · 不需要手机装任何语音库";
        }
        if (ready) {
            return "正在解压内置语音包…（先用手机系统语音顶着：" + ttsStatus + "）";
        }
        return "正在解压内置语音包…" + ttsStatus;
    }

    /** 能否出声：内置包就绪，或系统 TTS 就绪，二者其一即可。 */
    public boolean isReady() {
        return voice.isReady() || ready;
    }

    public boolean engineFailed() {
        return engineFail && !voice.isReady();
    }

    /** 系统「文字转语音」设置页，仅在需要给自造词找兜底发音时才用得上。 */
    public void openTtsSettings() {
        try {
            Intent i = new Intent("com.android.settings.TTS_SETTINGS");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return;
        } catch (Throwable ignored) {}
        try {
            Intent i = new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return;
        } catch (Throwable ignored) {}
        try {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(ctx, "请手动进入 设置 → 系统 → 语言和输入 → 文字转语音", Toast.LENGTH_LONG).show();
        }
    }
}
