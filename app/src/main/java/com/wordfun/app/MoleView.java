package com.wordfun.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * 卡通地鼠（全部用 Canvas 画出来，不依赖 emoji 字体和图片资源，
 * 所以任何手机 / 平板上都一定看得见）。
 *
 * 结构：土堆 → 洞口 → 地鼠从洞口里升起来（只露洞口以上部分）→ 洞口前缘压住地鼠底部。
 * 动画：冒头（弹性）、待机摇摆、眨眼、被敲中（变绿弹飞）、敲错（变红发抖）、锤子挥下。
 */
public class MoleView extends View {

    /** 正常 / 敲中 / 敲错 */
    public static final int NORMAL = 0, RIGHT = 1, WRONG = 2;

    private static final int FUR = 0xFF9C6B4E;
    private static final int BELLY = 0xFFFFE9C9;
    private static final int TEXT = 0xFF4A2F1E;
    private static final int HOLE = 0xFF4B3B63;
    private static final int HOLE_IN = 0xFF2E2440;
    private static final int SOIL = 0xFFEADDC8;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bodyR = new RectF(), bellyR = new RectF(), noseR = new RectF();
    private final RectF holeR = new RectF(), rimR = new RectF(), handleR = new RectF();
    private final RectF headR = new RectF();
    private final Path rimPath = new Path();
    private String label = "";
    private float rise = 0f;      // 0 = 藏洞里，1 = 完全冒出来
    private float phase = 0f;     // 待机摇摆 / 眨眼相位
    private float hammer = 0f;    // 锤子挥动进度 0..1
    private float pulse = 0f;     // 揭晓英文时的弹字进度 0..1
    private int state = NORMAL;
    private boolean blink = false;
    private boolean showing = false;

    private ValueAnimator riseAnim, hammerAnim, badAnim, revealAnim;
    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (!showing) return;
            phase += 0.055f;
            long t = System.currentTimeMillis() % 3600L;
            blink = t > 1700 && t < 1830;
            invalidate();
            postOnAnimation(this);
        }
    };

    public MoleView(Context c) {
        super(c);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setColor(TEXT);
    }

    public void setLabel(String s) { label = s == null ? "" : s.trim(); invalidate(); }

    /** 敲中 / 敲错后揭晓英文：把肚皮上的中文换成英文单词，并弹一下。 */
    public void reveal(String en) {
        if (en == null || en.trim().isEmpty()) return;
        label = en.trim();
        cancel(revealAnim);
        revealAnim = ValueAnimator.ofFloat(1f, 0f);
        revealAnim.setDuration(460);
        revealAnim.addUpdateListener(a -> { pulse = (Float) a.getAnimatedValue(); invalidate(); });
        revealAnim.start();
        postAnimationLoop();
    }

    public boolean isUp() { return rise > 0.05f; }

    /** 从洞里冒出来。delay 让几只地鼠错开节奏。 */
    public void popUp(long delay) {
        state = NORMAL;
        showing = true;
        cancel(riseAnim);
        if (delay > 0) postDelayed(this::startPop, delay); else startPop();
    }

    private void startPop() {
        if (!isAttachedToWindow()) return;
        showing = true;
        cancel(riseAnim);
        riseAnim = ValueAnimator.ofFloat(rise, 1f);
        riseAnim.setDuration(250);
        riseAnim.setInterpolator(new OvershootInterpolator(2.6f));
        riseAnim.addUpdateListener(a -> { rise = (Float) a.getAnimatedValue(); invalidate(); });
        riseAnim.start();
        postAnimationLoop();
    }

    private void postAnimationLoop() {
        removeCallbacks(loop);
        postOnAnimation(loop);
    }

    /** 缩回洞里。 */
    public void sink() {
        showing = true;
        cancel(riseAnim);
        riseAnim = ValueAnimator.ofFloat(rise, 0f);
        riseAnim.setDuration(170);
        riseAnim.setInterpolator(new AccelerateInterpolator());
        riseAnim.addUpdateListener(a -> {
            rise = (Float) a.getAnimatedValue();
            if (a.getAnimatedFraction() >= 1f) showing = false;
            invalidate();
        });
        riseAnim.start();
        postAnimationLoop();
    }

    /** 敲中：变绿 + 挥锤，地鼠留在洞里把揭晓的英文显示清楚。 */
    public void hitOk() {
        showing = true;
        state = RIGHT;
        cancel(riseAnim);
        swingHammer();
        postAnimationLoop();
    }

    /** 敲错：变红 + 左右发抖 + 挥锤。 */
    public void hitBad() {
        showing = true;
        state = WRONG;
        swingHammer();
        cancel(badAnim);
        badAnim = ValueAnimator.ofFloat(0f, 1f);
        badAnim.setDuration(520);
        badAnim.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            float amp = Math.max(0f, 1f - f) * dp(9);
            setTranslationX((float) Math.sin(f * Math.PI * 9) * amp);
            if (f >= 1f) { setTranslationX(0f); state = NORMAL; }
            invalidate();
        });
        badAnim.start();
        postAnimationLoop();
    }

    private void swingHammer() {
        cancel(hammerAnim);
        hammerAnim = ValueAnimator.ofFloat(0f, 1f);
        hammerAnim.setDuration(360);
        hammerAnim.addUpdateListener(a -> { hammer = (Float) a.getAnimatedValue(); invalidate(); });
        hammerAnim.start();
    }

    private void cancel(ValueAnimator a) { if (a != null && a.isRunning()) a.cancel(); }

    private float dp(float v) {
        return android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postAnimationLoop();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(loop);
        cancel(riseAnim); cancel(hammerAnim); cancel(badAnim); cancel(revealAnim);
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w / 2f;
        float holeCy = h * 0.79f;         // 洞口中心线
        float holeRy = h * 0.105f;
        // 洞口宽度跟着地鼠走，平板上一格很宽时洞口不会大得离谱
        float bw0 = Math.min(w * 0.72f, h * 0.60f);
        float holeRx = Math.min(w * 0.47f, Math.min(bw0, h * 0.70f * 0.95f) * 0.80f);

        // 1. 土堆
        p.setStyle(Paint.Style.FILL);
        p.setColor(SOIL);
        canvas.drawOval(cx - holeRx * 1.12f, holeCy - holeRy * 0.20f,
                cx + holeRx * 1.12f, holeCy + holeRy * 1.80f, p);

        // 2. 洞口（外圈 + 内圈加深）
        p.setColor(HOLE);
        canvas.drawOval(cx - holeRx, holeCy - holeRy, cx + holeRx, holeCy + holeRy, p);
        p.setColor(HOLE_IN);
        canvas.drawOval(cx - holeRx * 0.86f, holeCy - holeRy * 0.30f,
                cx + holeRx * 0.86f, holeCy + holeRy * 0.82f, p);

        // 3. 地鼠（只画洞口中心线以上，形成“从洞里钻出来”的效果）
        if (rise > 0.01f) {
            float bh = h * 0.70f;
            float bw = Math.min(bw0, bh * 0.95f);
            float bottom = holeCy + (1f - rise) * (bh * 1.14f);
            float top = bottom - bh;

            int fur = state == RIGHT ? 0xFF43C77A : state == WRONG ? 0xFFE2685F : FUR;
            int belly = state == RIGHT ? 0xFFD8F7E5 : state == WRONG ? 0xFFFFDCDC : BELLY;

            canvas.save();
            canvas.clipRect(0f, 0f, w, holeCy + holeRy * 0.45f);
            // 待机时轻轻摇摆
            float tilt = (float) Math.sin(phase) * 2.6f;
            canvas.rotate(tilt, cx, top + bh * 0.60f);

            // 耳朵
            p.setColor(shade(fur, 0.80f));
            canvas.drawCircle(cx - bw * 0.335f, top + bh * 0.115f, bw * 0.145f, p);
            canvas.drawCircle(cx + bw * 0.335f, top + bh * 0.115f, bw * 0.145f, p);
            p.setColor(0xFFECA9A9);
            canvas.drawCircle(cx - bw * 0.335f, top + bh * 0.115f, bw * 0.072f, p);
            canvas.drawCircle(cx + bw * 0.335f, top + bh * 0.115f, bw * 0.072f, p);

            // 身体
            p.setColor(fur);
            bodyR.set(cx - bw / 2f, top, cx + bw / 2f, bottom);
            canvas.drawRoundRect(bodyR, bw * 0.45f, bw * 0.45f, p);

            // 肚皮（写字的地方）
            p.setColor(belly);
            bellyR.set(cx - bw * 0.40f, top + bh * 0.405f,
                    cx + bw * 0.40f, bottom - bh * 0.045f);
            canvas.drawRoundRect(bellyR, bw * 0.30f, bw * 0.30f, p);

            // 眼睛
            float eyeY = top + bh * 0.245f, ex = bw * 0.215f, er = bw * 0.105f;
            p.setColor(0xFFFFFFFF);
            canvas.drawCircle(cx - ex, eyeY, er, p);
            canvas.drawCircle(cx + ex, eyeY, er, p);
            if (blink) {
                p.setColor(0xFF3A2A1E);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(er * 0.55f);
                canvas.drawLine(cx - ex - er * 0.6f, eyeY, cx - ex + er * 0.6f, eyeY, p);
                canvas.drawLine(cx + ex - er * 0.6f, eyeY, cx + ex + er * 0.6f, eyeY, p);
                p.setStyle(Paint.Style.FILL);
                p.setStrokeWidth(1f);
            } else {
                p.setColor(0xFF2E2318);
                canvas.drawCircle(cx - ex, eyeY + er * 0.10f, er * 0.54f, p);
                canvas.drawCircle(cx + ex, eyeY + er * 0.10f, er * 0.54f, p);
                p.setColor(0xFFFFFFFF);
                canvas.drawCircle(cx - ex + er * 0.22f, eyeY - er * 0.16f, er * 0.17f, p);
                canvas.drawCircle(cx + ex + er * 0.22f, eyeY - er * 0.16f, er * 0.17f, p);
            }

            // 鼻子
            p.setColor(0xFFE58E8E);
            noseR.set(cx - bw * 0.058f, top + bh * 0.335f,
                    cx + bw * 0.058f, top + bh * 0.395f);
            canvas.drawOval(noseR, p);

            // 单词
            drawWord(canvas, cx, top, bw, bh);

            canvas.restore();
        }

        // 4. 洞口下半部（盖住地鼠下半身，让它像真的站在洞里）+ 洞口前缘
        p.setStyle(Paint.Style.FILL);
        rimR.set(cx - holeRx, holeCy - holeRy, cx + holeRx, holeCy + holeRy);
        if (rise > 0.01f) {
            rimPath.reset();
            rimPath.addArc(rimR, 0f, 180f);
            rimPath.close();
            p.setColor(HOLE_IN);
            canvas.drawPath(rimPath, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, h * 0.013f));
        p.setColor(0xFF3A2D50);
        rimPath.reset();
        rimPath.addArc(rimR, 8f, 164f);
        canvas.drawPath(rimPath, p);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(1f);

        // 5. 锤子
        drawHammer(canvas, w, h);
    }

    private void drawWord(Canvas c, float cx, float top, float bw, float bh) {
        if (label.isEmpty()) return;
        boolean cn = isCjk(label);
        float maxW = bw * (cn ? 0.62f : 0.58f);
        float start = bh * (cn ? 0.245f : 0.215f);
        float minSingle = bh * (cn ? 0.135f : 0.170f);   // 单行缩到这个字号还放不下，才拆两行

        // 先算「一行写完要多大」
        float s1 = start;
        tp.setTextSize(s1);
        for (int k = 0; k < 30 && tp.measureText(label) > maxW && s1 > bh * 0.06f; k++) {
            s1 *= 0.93f;
            tp.setTextSize(s1);
        }
        String[] lines;
        float size;
        if (tp.measureText(label) <= maxW && s1 >= minSingle) {
            lines = new String[]{label};
            size = s1;
        } else {
            size = start;
            lines = new String[]{label};
            for (int k = 0; k < 30; k++) {
                tp.setTextSize(size);
                lines = split(label, maxW);
                float widest = 0f;
                for (String L : lines) widest = Math.max(widest, tp.measureText(L));
                if (widest <= maxW || size <= bh * 0.080f) break;
                size *= 0.93f;
            }
            if (lines.length == 1) size = Math.min(size, s1);
        }

        tp.setTextSize(size);
        tp.setColor(state == RIGHT ? 0xFF13603A : state == WRONG ? 0xFF7A1D18 : TEXT);
        float lh = size * 1.10f;
        float cy = top + bh * 0.705f;
        float y = cy - (lines.length - 1) * lh / 2f + size * 0.35f;
        c.save();
        if (pulse > 0.01f) {            // 揭晓英文时弹一下，让变化看得出来
            float s = 1f + 0.22f * pulse;
            c.scale(s, s, cx, cy);
        }
        for (String L : lines) {
            c.drawText(L, cx, y, tp);
            y += lh;
        }
        c.restore();
    }

    private static boolean isCjk(String s) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x4E00 && ch <= 0x9FFF) return true;
        }
        return false;
    }

    /** 太长就拆两行：两行宽度尽量接近，且每行至少两个字母。 */
    private String[] split(String s, float maxW) {
        if (tp.measureText(s) <= maxW) return new String[]{s};
        int n = s.length(), best = -1;
        int side = isCjk(s) ? 1 : 2;   // 中文一个字就能断，英文至少留两个字母
        float bestScore = Float.MAX_VALUE;
        for (int i = side; i <= n - side; i++) {
            float wa = tp.measureText(s.substring(0, i));
            float wb = tp.measureText(s.substring(i));
            if (wa <= maxW && wb <= maxW) {
                float score = Math.abs(wa - wb);
                if (score < bestScore) { bestScore = score; best = i; }
            }
        }
        if (best > 0) return new String[]{s.substring(0, best), s.substring(best)};
        return new String[]{s};
    }

    private void drawHammer(Canvas c, float w, float h) {
        if (hammer <= 0f) return;
        float t = hammer;
        float cx = w * 0.80f;
        float cy = h * 0.06f + t * h * 0.26f;
        c.save();
        c.rotate(-55f + t * 70f, cx, cy);
        p.setColor(0xFF8B5A2B);
        handleR.set(cx - w * 0.038f, cy, cx + w * 0.038f, cy + h * 0.44f);
        c.drawRoundRect(handleR, w * 0.032f, w * 0.032f, p);
        p.setColor(0xFF6E7A8A);
        headR.set(cx - w * 0.20f, cy - h * 0.085f, cx + w * 0.20f, cy + h * 0.040f);
        c.drawRoundRect(headR, h * 0.040f, h * 0.040f, p);
        p.setColor(0xFF9FABBB);
        c.drawRoundRect(cx - w * 0.20f, cy - h * 0.085f, cx + w * 0.20f, cy - h * 0.040f,
                h * 0.035f, h * 0.035f, p);
        if (t > 0.75f) {  // 砸中后的冲击星
            p.setColor(0xFFFFD166);
            float r = (t - 0.75f) / 0.25f;
            for (int i = 0; i < 5; i++) {
                double a = Math.PI * 2 * i / 5.0 - Math.PI / 2;
                float rx = cx + (float) Math.cos(a) * w * (0.24f + r * 0.10f);
                float ry = cy + (float) Math.sin(a) * w * (0.24f + r * 0.10f);
                c.drawCircle(rx, ry, Math.max(1f, w * 0.028f * (1f - r * 0.5f)), p);
            }
        }
        c.restore();
    }

    private static int shade(int color, float f) {
        int r = Math.min(255, (int) (((color >> 16) & 0xFF) * f));
        int g = Math.min(255, (int) (((color >> 8) & 0xFF) * f));
        int b = Math.min(255, (int) ((color & 0xFF) * f));
        int a = (color >>> 24);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
