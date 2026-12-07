package com.wordfun.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.Locale;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 内置离线语音包。
 *
 * APK 的 assets 里带一个 voice.zip，内含教材 5000 多个单词、内置词、示例句和语法完整句的
 * 真人级英文音频。第一次启动时在后台解压到私有目录，之后直接播放本地文件。
 *
 * 这样做的意义：完全不依赖手机系统的 TTS 引擎。国产手机常常只装了中文音库，
 * 一旦系统缺英语语音包，TextToSpeech 就一个字也读不出来 —— 本类就是用来绕开这个坑的。
 */
public final class VoicePack {

    /**
     * 主包（教材词 + 内置词 + 句子）+ 托福补丁包 + 课文句子包 + 短语拼接包，
     * 全部解压到同一目录。voice4 里是「it is an」这类句子骨架和功能词，
     * 让运行时拼出来的句子也能逐段念出来。
     */
    private static final String[] ASSETS = {"voice.zip", "voice2.zip", "voice3.zip", "voice4.zip"};
    private static final String PREFS = "voice_pack";
    private static final int VERSION = 4;

    private static VoicePack instance;

    private final Context ctx;
    private final File dir;
    private MediaPlayer player;
    private volatile boolean ready = false;

    private VoicePack(Context c) {
        ctx = c.getApplicationContext();
        dir = new File(ctx.getFilesDir(), "voice");
        new Thread(this::unpack, "voice-unpack").start();
    }

    public static synchronized VoicePack get(Context c) {
        if (instance == null) instance = new VoicePack(c);
        return instance;
    }

    /* ------------------------------------------------------------ 命名规则 */

    /** 文本归一化：与打包脚本完全一致（去首尾空格 + 转小写）。 */
    private static String key(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }

    /** CRC32 十六进制 + 音色前缀（不含扩展名）。必须在打包端与运行端保持同一套算法。 */
    private static String stem(String text, int accent) {
        CRC32 crc = new CRC32();
        crc.update(key(text).getBytes(Charset.forName("UTF-8")));
        return String.format(Locale.US, "%s_%08x", accent == 1 ? "gb" : "us", crc.getValue());
    }

    /** 兼容两种扩展名：主包是 .ogg（opus），短语包是 .mp3。 */
    private File track(String text, int accent) {
        if (text == null || text.trim().isEmpty()) return null;
        String base = stem(text, accent);
        File f = new File(dir, base + ".ogg");
        if (f.isFile() && f.length() >= 100) return f;
        f = new File(dir, base + ".mp3");
        if (f.isFile() && f.length() >= 100) return f;
        return null;
    }

    /* ------------------------------------------------------------ 解压 */

    private void unpack() {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            String[] have = dir.list();
            if (sp.getInt("version", 0) == VERSION && have != null && have.length > 100) {
                ready = true;
                return;
            }
            deleteTree(dir);
            if (!dir.mkdirs() && !dir.isDirectory()) return;

            int count = 0;
            for (String asset : ASSETS) {
                count += unpackOne(asset);
            }
            if (count == 0) { ready = false; return; }
            sp.edit().putInt("version", VERSION).apply();
            ready = true;
        } catch (Throwable t) {
            ready = false;   // 解压失败就退回系统 TTS，不至于崩溃
        }
    }

    /** 解压一个 asset 压缩包到私有目录，返回写入的音频条数。 */
    private int unpackOne(String assetName) {
        int count = 0;
        try (InputStream raw = ctx.getAssets().open(assetName);
             ZipInputStream zin = new ZipInputStream(raw)) {
            ZipEntry e;
            byte[] buf = new byte[16384];
            int n;
            while ((e = zin.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String name = new File(e.getName()).getName();
                if (!name.endsWith(".ogg") && !name.endsWith(".mp3")) continue;
                File out = new File(dir, name);
                FileOutputStream fo = new FileOutputStream(out);
                try {
                    while ((n = zin.read(buf)) > 0) fo.write(buf, 0, n);
                } finally {
                    fo.close();
                }
                count++;
                zin.closeEntry();
            }
        } catch (Throwable ignored) {
            // 没有这个包（比如旧版没托福包）就跳过
        }
        return count;
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k);
        }
        f.delete();
    }

    /* ------------------------------------------------------------ 播放 */

    public boolean isReady() {
        return ready;
    }

    /** 语音包里是否有这段文本的音频（只看指定音色）。 */
    public boolean has(String text, int accent) {
        if (!ready) return false;
        return track(text, accent) != null;
    }

    /** 播放内置音频：先找当前音色，再退另一个音色；都没有或未解压完返回 false。 */
    public boolean play(String text, int accent) {
        return playDuration(text, accent) >= 0;
    }

    /** 播放并返回这段音频的时长（毫秒），没有音频返回 -1。逐段拼接朗读要用到时长。 */
    public int playDuration(String text, int accent) {
        int d = playOne(text, accent);
        if (d >= 0) return d;
        return playOne(text, accent == 1 ? 0 : 1);
    }

    private int playOne(String text, int accent) {
        if (!ready) return -1;
        File f = track(text, accent);
        if (f == null) return -1;
        try {
            if (player == null) {
                player = new MediaPlayer();
                player.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
            }
            player.reset();
            player.setDataSource(f.getAbsolutePath());
            player.prepare();
            int d = player.getDuration();
            player.start();
            return Math.max(1, d);
        } catch (Throwable t) {
            return -1;
        }
    }

    public void stop() {
        try {
            if (player != null && player.isPlaying()) player.stop();
        } catch (Throwable ignored) {}
    }

    public void release() {
        try {
            if (player != null) { player.release(); }
        } catch (Throwable ignored) {}
        player = null;
    }
}
