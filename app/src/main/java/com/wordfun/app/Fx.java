package com.wordfun.app;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.media.ToneGenerator;

/**
 * 答题提示音。
 *
 * 答对：叮—咚—叮（上行三音），答错：两下下行低音。
 * 音频文件内置在 assets/fx/*.wav，用 SoundPool 播放，
 * 好处是能和发音同时响、延迟低；万一某个机型加载失败，
 * 自动退到系统 ToneGenerator，保证一定有反馈。
 */
public final class Fx {

    private static Fx instance;

    private SoundPool pool;
    private int okId, noId, winId;
    private ToneGenerator tone;

    private Fx(Context c) {
        try {
            pool = new SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .build();
            okId = load(c, "fx/correct.wav");
            noId = load(c, "fx/wrong.wav");
            winId = load(c, "fx/win.wav");
        } catch (Throwable t) {
            pool = null;
        }
        if (pool == null || okId == 0) {
            try {
                tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 75);
            } catch (Throwable ignored) {
                tone = null;
            }
        }
    }

    public static synchronized Fx get(Context c) {
        if (instance == null) instance = new Fx(c.getApplicationContext());
        return instance;
    }

    private int load(Context c, String name) {
        if (pool == null) return 0;
        try (AssetFileDescriptor afd = c.getAssets().openFd(name)) {
            return pool.load(afd, 1);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 答对。 */
    public void ok() { play(okId, ToneGenerator.TONE_PROP_ACK); }

    /** 答错。 */
    public void no() { play(noId, ToneGenerator.TONE_PROP_NACK); }

    /** 通关 / 满星。 */
    public void win() { play(winId, ToneGenerator.TONE_PROP_ACK); }

    private void play(int id, int fallbackTone) {
        if (pool != null && id != 0) {
            try {
                pool.play(id, 0.95f, 0.95f, 1, 0, 1f);
                return;
            } catch (Throwable ignored) {}
        }
        if (tone != null) {
            try {
                tone.startTone(fallbackTone, 180);
            } catch (Throwable ignored) {}
        }
    }
}
