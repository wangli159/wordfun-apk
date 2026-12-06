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
 * 全局发音器：统一管理 TextToSpeech，并且"会说话"——
 * 没声音的时候能说清楚为什么没声音（缺语音包 / 引擎没起来 / 媒体音量为 0）。
 */
public final class Speaker {

    private static Speaker instance;

    private final Context ctx;
    private TextToSpeech tts;
    private boolean ready = false;
    private boolean engineFail = false;
    private int accent = 0;              // 0 美式 en-US，1 英式 en-GB
    private String pending = null;       // 引擎还没就绪时先记住要读的词
    private String status = "正在初始化语音引擎…";

    private Speaker(Context c) {
        this.ctx = c.getApplicationContext();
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
                    status = "语音引擎初始化失败，请到系统设置里检查「文字转语音」";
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
            status = "本机没有可用的语音引擎";
        }
    }

    /** 切换美式 / 英式，并重新校验语言可用性。 */
    public void setAccent(int a) {
        accent = a;
        if (ready) applyLang();
    }

    private void applyLang() {
        if (!ready || tts == null) return;
        Locale want = accent == 1 ? Locale.UK : Locale.US;
        int r = tts.setLanguage(want);
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            // 英式不可用就退美式，美式也不行再退 generic English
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

        if (ok) {
            status = (accent == 1 ? "英式发音 en-GB" : "美式发音 en-US") + " · 语音就绪";
            if (volumeZero()) status = "语音就绪，但媒体音量为 0，请调大音量";
        } else {
            status = "手机缺少英语语音包，所以没有声音";
        }
    }

    private boolean volumeZero() {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public void say(String text) {
        if (text == null || text.trim().isEmpty()) return;
        if (!ready) {
            pending = text;      // 引擎还没起来，等就绪后再读
            return;
        }
        speak(text);
    }

    private void speak(String text) {
        if (tts == null) return;
        int r = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wordfun-" + System.nanoTime());
        if (r == TextToSpeech.ERROR) {
            status = "朗读失败：系统语音引擎拒绝了这次请求，多半是缺英语语音包";
        }
    }

    public void stop() { if (tts != null) tts.stop(); }

    public void shutdown() {
        try {
            if (tts != null) { tts.stop(); tts.shutdown(); }
        } catch (Throwable ignored) {}
        tts = null;
        ready = false;
        synchronized (Speaker.class) { instance = null; }
    }

    /** 供界面显示当前状态。 */
    public String status() {
        if (volumeZero() && ready) return "语音就绪，但媒体音量为 0，请调大音量";
        return status;
    }

    public boolean isReady() { return ready; }
    public boolean engineFailed() { return engineFail; }

    /** 打开系统的「文字转语音」设置页，让用户装英文语音包。 */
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
