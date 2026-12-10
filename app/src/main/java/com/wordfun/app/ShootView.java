package com.wordfun.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 单词射击场。
 *
 * 气球靶子在靶场上左右飘，炮台一直瞄着你点的地方；
 * 打中写着正确答案的那只 → 追上子弹、气球炸开、撒出星星；打错 → 气球变红乱抖。
 *
 * 全部 Canvas 自绘：不依赖图片、也不依赖 emoji 字体，任何手机 / 平板都一定画得出来。
 */
public class ShootView extends View implements Runnable {

    public interface Listener {
        /** 子弹打中之后回调：correct 表示打的是不是正确那只。 */
        void onShot(boolean correct, String key);
    }

    /** 一只气球靶子。 */
    public static final class Target {
        public final String key;       // 判对错用的词
        public final String label;     // 画在气球上的字
        public final boolean correct;
        final int color;

        float x, y, vx, phase;
        boolean alive = true;
        float flash;                   // >0：打错后的红闪

        public Target(String key, String label, boolean correct, int color) {
            this.key = key;
            this.label = label;
            this.correct = correct;
            this.color = color;
        }
    }

    private static final int[] PALETTE = {
            0xFFFF8A65, 0xFF60A5FA, 0xFFF472B6, 0xFF34D399, 0xFFFFD166, 0xFFA78BFA
    };

    private static final Random RND = new Random();

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF oval = new RectF();

    private final List<Target> targets = new ArrayList<>();
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Particle> parts = new ArrayList<>();
    private final List<Cloud> clouds = new ArrayList<>();

    private Listener listener;
    private Shader sky;
    private boolean running = false;
    private long last;

    private float aim;          // 炮管当前角度（弧度，0 = 朝上）
    private float aimTarget;
    private float cross;        // 准星透明度
    private float tapX, tapY;
    private boolean missFlash;
    private float missLife;

    private boolean locked = false;
    private Target pending;

    private final float density;

    public ShootView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setClickable(true);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 4; i++) clouds.add(new Cloud());
    }

    private float dp(float v) { return v * density; }

    public void setListener(Listener l) { listener = l; }

    /** 换一批靶子（一个新回合）。 */
    public void setTargets(List<Target> in) {
        targets.clear();
        bullets.clear();
        parts.clear();
        missFlash = false;
        missLife = 0f;
        cross = 0f;
        locked = false;
        pending = null;
        if (in != null) {
            for (Target t : in) {
                t.vx = (RND.nextBoolean() ? 1 : -1) * dp(16 + RND.nextInt(22));
                t.phase = RND.nextFloat() * 6.28f;
                targets.add(t);
            }
        }
        layoutTargets();
        invalidate();
    }

    /** 三个气球各占一条高度带，横向错开排好，保证都在画面里。 */
    private void layoutTargets() {
        float h = getHeight(), w = getWidth();
        if (h <= 0 || w <= 0 || targets.isEmpty()) return;
        float[] lanes = {0.17f, 0.44f, 0.71f};
        float r = radius();
        for (int i = 0; i < targets.size(); i++) {
            Target t = targets.get(i);
            t.y = h * lanes[Math.min(i, lanes.length - 1)];
            float base = w * (0.22f + 0.28f * i);
            float jitter = (RND.nextFloat() - 0.5f) * dp(40);
            t.x = Math.max(r, Math.min(w - r, base + jitter));
        }
    }

    private float radius() {
        return Math.min(dp(46), getWidth() * 0.155f);
    }

    /* ------------------------------------------------------------------ */

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        last = System.nanoTime();
        postOnAnimation(this);
    }

    @Override protected void onDetachedFromWindow() {
        running = false;
        removeCallbacks(this);
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        sky = new LinearGradient(0, 0, 0, h * 0.75f,
                0xFFBFE5FF, 0xFFF2FBFF, Shader.TileMode.CLAMP);
        layoutTargets();
        if (targets.isEmpty()) return;
        for (Cloud c : clouds) c.reset(w, h);
    }

    @Override public void run() {
        if (!running) return;
        long now = System.nanoTime();
        float dt = (now - last) / 1e9f;
        last = now;
        if (dt > 0.05f) dt = 0.05f;

        step(dt);
        invalidate();
        postOnAnimation(this);
    }

    private void step(float dt) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = radius();

        for (Target t : targets) {
            if (!t.alive) continue;
            t.x += t.vx * dt;
            t.phase += dt * 1.7f;
            if (t.x < r) { t.x = r; t.vx = Math.abs(t.vx); }
            if (t.x > w - r) { t.x = w - r; t.vx = -Math.abs(t.vx); }
            if (t.flash > 0f) t.flash = Math.max(0f, t.flash - dt * 2.2f);
        }

        // 炮管慢慢转向目标
        aim += angleDiff(aimTarget, aim) * Math.min(1f, dt * 12f);

        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.t += dt / b.dur;
            if (b.t >= 1f) {
                explode(b.x1, b.y1, b.ok);
                bullets.remove(i);
                if (pending != null && pending == b.target) {
                    Target t = pending;
                    pending = null;
                    if (t.correct) t.alive = false;
                    else t.flash = 1f;
                    if (listener != null) listener.onShot(t.correct, t.key);
                }
            }
        }

        for (int i = parts.size() - 1; i >= 0; i--) {
            Particle q = parts.get(i);
            q.life -= dt;
            if (q.life <= 0f) { parts.remove(i); continue; }
            q.x += q.vx * dt;
            q.y += q.vy * dt;
            q.vy += dp(320) * dt;
        }

        for (Cloud c : clouds) c.step(dt, w, h);

        if (cross > 0f) cross = Math.max(0f, cross - dt * 3.4f);
        if (missLife > 0f) missLife = Math.max(0f, missLife - dt * 1.8f);
    }

    /** 角度差，归一化到 -PI..PI，转炮管不会绕远路。 */
    private float angleDiff(float to, float from) {
        float d = (to - from) % (float) (Math.PI * 2);
        if (d > Math.PI) d -= (float) (Math.PI * 2);
        if (d < -Math.PI) d += (float) (Math.PI * 2);
        return d;
    }

    /* ------------------------------------------------------------------ */

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        // 天空
        p.setStyle(Paint.Style.FILL);
        p.setShader(sky);
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        drawSun(c, w, h);
        for (Cloud cl : clouds) cl.draw(c, p, this);

        // 地面
        p.setColor(0xFF9BD770);
        c.drawRect(0, h * 0.88f, w, h, p);
        p.setColor(0xFF7FC45A);
        c.drawRect(0, h * 0.88f, w, h * 0.90f, p);

        for (Target t : targets) if (t.alive) drawBalloon(c, t);

        drawTurret(c, w, h);

        for (Bullet b : bullets) {
            float x = b.x0 + (b.x1 - b.x0) * b.t;
            float y = b.y0 + (b.y1 - b.y0) * b.t;
            p.setColor(0x33FFD166);
            c.drawCircle(x, y, dp(7), p);
            p.setColor(0xFFFFE066);
            c.drawCircle(x, y, dp(3.4f), p);
        }

        for (Particle q : parts) {
            p.setColor(q.color);
            p.setAlpha((int) (255 * Math.max(0f, Math.min(1f, q.life / q.max))));
            c.drawCircle(q.x, q.y, q.size, p);
            p.setAlpha(255);
        }

        if (cross > 0.01f) drawCross(c, tapX, tapY, cross, missFlash);

        if (missLife > 0.01f) {
            tp.setTextSize(dp(14));
            tp.setColor(0xFFE2574C);
            tp.setAlpha((int) (255 * missLife));
            c.drawText("脱靶！再瞄准一点", tapX, Math.max(dp(20), tapY - dp(22)), tp);
            tp.setAlpha(255);
        }
    }

    private void drawSun(Canvas c, float w, float h) {
        p.setColor(0x55FFE082);
        c.drawCircle(w * 0.86f, h * 0.12f, dp(30), p);
        p.setColor(0xFFFFE082);
        c.drawCircle(w * 0.86f, h * 0.12f, dp(20), p);
    }

    private void drawBalloon(Canvas c, Target t) {
        float r = radius();
        float cx = t.x;
        float cy = t.y + (float) Math.sin(t.phase) * dp(4);
        if (t.flash > 0f) {
            cx += (float) Math.sin(t.flash * 40f) * dp(4) * t.flash;
        }
        float rr = r;

        // 气球本体
        int base = t.flash > 0f ? mix(t.color, 0xFFE2574C, t.flash) : t.color;
        p.setColor(base);
        oval.set(cx - rr, cy - rr * 0.95f, cx + rr, cy + rr * 0.95f);
        c.drawOval(oval, p);

        // 高光
        p.setColor(0x55FFFFFF);
        oval.set(cx - rr * 0.60f, cy - rr * 0.72f, cx - rr * 0.02f, cy - rr * 0.10f);
        c.drawOval(oval, p);

        // 结 + 线
        p.setColor(darken(base, 0.82f));
        path.reset();
        path.moveTo(cx - dp(6), cy + rr * 0.93f);
        path.lineTo(cx + dp(6), cy + rr * 0.93f);
        path.lineTo(cx, cy + rr * 0.93f + dp(9));
        path.close();
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1.6f));
        p.setColor(0x66333A4A);
        path.reset();
        path.moveTo(cx, cy + rr * 0.93f + dp(9));
        path.quadTo(cx + dp(14), cy + rr * 0.93f + dp(34), cx - dp(6), cy + rr * 0.93f + dp(56));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);

        // 气球上的字（自适应字号，实在放不下拆两行）
        String s = t.label == null ? "" : t.label;
        if (s.isEmpty()) return;
        float maxW = rr * 1.42f;
        float size = rr * 0.34f;
        String[] lines = new String[]{s};
        for (int k = 0; k < 26; k++) {
            tp.setTextSize(size);
            lines = wrap(s, maxW, size);
            float widest = 0f;
            for (String L : lines) widest = Math.max(widest, tp.measureText(L));
            if (widest <= maxW || size <= rr * 0.16f) break;
            size *= 0.92f;
        }
        tp.setTextSize(size);
        tp.setColor(t.flash > 0.35f ? 0xFFFFFFFF : 0xFF2F2A41);
        float lh = size * 1.14f;
        float top = cy - (lines.length - 1) * lh / 2f + size * 0.36f;
        if (s.length() > 2) top -= rr * 0.03f;
        for (String L : lines) {
            c.drawText(L, cx, top, tp);
            top += lh;
        }
    }

    private void drawTurret(Canvas c, float w, float h) {
        float bx = w / 2f, by = h - dp(6);
        p.setColor(0xFF4B5563);
        c.drawCircle(bx, by, dp(24), p);
        p.setColor(0xFF374151);
        c.drawCircle(bx, by, dp(16), p);

        c.save();
        c.rotate((float) Math.toDegrees(aim), bx, by);
        p.setColor(0xFF6B7280);
        oval.set(bx - dp(7), by - dp(52), bx + dp(7), by);
        c.drawRoundRect(oval, dp(7), dp(7), p);
        p.setColor(0xFF9CA3AF);
        oval.set(bx - dp(4.5f), by - dp(52), bx + dp(1), by - dp(4));
        c.drawRoundRect(oval, dp(4), dp(4), p);
        c.restore();

        p.setColor(0xFF111827);
        c.drawCircle(bx, by, dp(6), p);
    }

    private void drawCross(Canvas c, float x, float y, float a, boolean miss) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2.4f));
        p.setColor(miss ? 0xFFE2574C : 0xFFFF6B6B);
        p.setAlpha((int) (255 * a));
        c.drawCircle(x, y, dp(22) + (1f - a) * dp(8), p);
        c.drawLine(x - dp(34), y, x - dp(10), y, p);
        c.drawLine(x + dp(10), y, x + dp(34), y, p);
        c.drawLine(x, y - dp(34), x, y - dp(10), p);
        c.drawLine(x, y + dp(10), x, y + dp(34), p);
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
    }

    /* ------------------------------------------------------------------ */

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            tapX = e.getX();
            tapY = e.getY();
            cross = 1f;
            if (!locked) shoot(tapX, tapY);
            return true;
        }
        return super.onTouchEvent(e);
    }

    private void shoot(float x, float y) {
        Target hit = null;
        float best = Float.MAX_VALUE;
        float r = radius();
        for (Target t : targets) {
            if (!t.alive) continue;
            float cy = t.y + (float) Math.sin(t.phase) * dp(4);
            float d = (float) Math.hypot(t.x - x, cy - y);
            if (d < r * 1.02f && d < best) { best = d; hit = t; }
        }
        if (hit == null) {                 // 打空：不扣分，提示一下
            missFlash = true;
            missLife = 1f;
            cross = 1f;
            return;
        }
        missFlash = false;
        locked = true;
        pending = hit;

        float bx = getWidth() / 2f, by = getHeight() - dp(6);
        float cy = hit.y + (float) Math.sin(hit.phase) * dp(4);
        aimTarget = (float) Math.atan2(hit.x - bx, by - cy);   // 0 = 朝正上
        Bullet b = new Bullet();
        b.x0 = bx + (float) Math.sin(aimTarget) * dp(54);
        b.y0 = by - (float) Math.cos(aimTarget) * dp(54);
        b.x1 = hit.x;
        b.y1 = cy;
        b.dur = 0.18f;
        b.ok = hit.correct;
        b.target = hit;
        bullets.add(b);
    }

    private void explode(float x, float y, boolean ok) {
        int n = ok ? 18 : 8;
        for (int i = 0; i < n; i++) {
            Particle q = new Particle();
            q.x = x;
            q.y = y;
            float a = (float) (RND.nextFloat() * Math.PI * 2);
            float sp = dp(60 + RND.nextInt(ok ? 150 : 70));
            q.vx = (float) Math.cos(a) * sp;
            q.vy = (float) Math.sin(a) * sp - dp(40);
            q.max = q.life = 0.45f + RND.nextFloat() * 0.35f;
            q.size = dp(2.5f + RND.nextFloat() * 3f);
            q.color = ok ? (new int[]{0xFFFFD166, 0xFFFF8A65, 0xFFFFF3B0, 0xFF34D399})[i % 4]
                    : 0xFFB0B7C3;
            parts.add(q);
        }
    }

    private String[] wrap(String s, float maxW, float size) {
        tp.setTextSize(size);
        if (tp.measureText(s) <= maxW) return new String[]{s};
        int best = -1;
        float bestScore = Float.MAX_VALUE;
        for (int i = 1; i < s.length(); i++) {
            String a = s.substring(0, i), b = s.substring(i);
            float wa = tp.measureText(a), wb = tp.measureText(b);
            if (wa <= maxW && wb <= maxW) {
                float sc = Math.abs(wa - wb);
                if (sc < bestScore) { bestScore = sc; best = i; }
            }
        }
        if (best > 0) return new String[]{s.substring(0, best), s.substring(best)};
        return new String[]{s};
    }

    private static int mix(int a, int b, float f) {
        f = Math.max(0f, Math.min(1f, f));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * f) << 16)
                | ((int) (ag + (bg - ag) * f) << 8) | (int) (ab + (bb - ab) * f);
    }

    private static int darken(int c, float f) {
        int r = (int) (((c >> 16) & 0xFF) * f);
        int g = (int) (((c >> 8) & 0xFF) * f);
        int b = (int) ((c & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** 把布局里的三项标签做成气球靶子。 */
    public static List<Target> build(String[] labels, String[] keys, int correct, int colorSeed) {
        List<Target> out = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            int col = PALETTE[(i + colorSeed) % PALETTE.length];
            out.add(new Target(keys[i], labels[i], i == correct, col));
        }
        return out;
    }

    private static final class Bullet {
        float x0, y0, x1, y1, t, dur;
        boolean ok;
        Target target;
    }

    private static final class Particle {
        float x, y, vx, vy, life, max, size;
        int color;
    }

    private static final class Cloud {
        float x, y, s, v;

        void reset(float w, float h) {
            x = RND.nextFloat() * w;
            y = h * (0.08f + RND.nextFloat() * 0.28f);
            s = 0.7f + RND.nextFloat() * 1.1f;
            v = 8f + RND.nextFloat() * 10f;
        }

        void step(float dt, float w, float h) {
            x += v * dt;
            if (x > w + 60 * s) { x = -60 * s; y = h * (0.08f + RND.nextFloat() * 0.28f); }
        }

        void draw(Canvas c, Paint p, ShootView v) {
            p.setColor(0xCCFFFFFF);
            float r = v.dp(24) * s;
            c.drawCircle(x, y, r, p);
            c.drawCircle(x + r * 0.9f, y + r * 0.15f, r * 0.72f, p);
            c.drawCircle(x - r * 0.85f, y + r * 0.2f, r * 0.6f, p);
            p.setColor(0xFFF3F8FF);
            c.drawCircle(x + r * 0.1f, y + r * 0.55f, r * 0.55f, p);
        }
    }
}
