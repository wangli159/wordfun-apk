package com.wordfun.app;

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import java.util.Locale;

/**
 * 全局发音器。三级策略，保证一定有声音：
 *
 * 1. 内置离线语音包（{@link VoicePack}）—— APK 自带音频，不依赖手机系统，
 *    只要词在包里就一定能读，这是主力通道。
 * 2. 系统 TTS —— 只用于「用户自己新导入、包里还没有的词」。
 * 3. 全都不行时，把原因写到状态行里，不再无声无息。
 */
public final class Speaker {

    private static Speaker instance;

    private final Context ctx;
    private final VoicePack voice;
    private TextToSpeech tts;
    private boolean ready = false;       // 系统 TTS 是否就绪
    private boolean engineFail = false;
    private int accent = 0;              // 0 美式 en-US，1 英式 en-GB
    private String pending = null;
    private String ttsStatus = "正在初始化系统语音引擎…";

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

    /** 朗读一段文字：先试内置音频，再退系统 TTS。 */
    public void say(String text) {
        if (text == null || text.trim().isEmpty()) return;
        if (voice.play(text, accent)) return;  // 内置音频命中
        if (!ready) {
            pending = text;                    // 系统引擎还没起来，等就绪再读
            return;
        }
        speak(text);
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
        voice.stop();
        if (tts != null) tts.stop();
    }

    public void shutdown() {
        try {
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
