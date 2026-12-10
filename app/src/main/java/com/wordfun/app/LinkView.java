package com.wordfun.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * 连连看的连线层：消除时把「起点 → 拐弯 → 终点」的折线画出来，然后淡出。
 * 盖在棋盘上方，不拦触摸（setClickable(false)），只负责画线。
 */
public class LinkView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final List<float[]> pts = new ArrayList<>();
    private float alpha = 0f;
    private ValueAnimator anim;
    private final float density;

    public LinkView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(6f * density);
        line.setColor(0xFF7C6BF5);
    }

    /** grid：每个点是 {行, 列}，按连线顺序给出。 */
    public void show(List<int[]> grid, float cellW, float cellH) {
        pts.clear();
        for (int[] g : grid) {
            pts.add(new float[]{g[1] * cellW + cellW / 2f, g[0] * cellH + cellH / 2f});
        }
        alpha = 1f;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(1f, 0f);
        anim.setStartDelay(200);
        anim.setDuration(460);
        anim.addUpdateListener(a -> {
            alpha = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
        invalidate();
    }

    public void clear() {
        pts.clear();
        alpha = 0f;
        if (anim != null) { anim.cancel(); anim = null; }
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (pts.size() < 2 || alpha <= 0.01f) return;
        path.reset();
        path.moveTo(pts.get(0)[0], pts.get(0)[1]);
        for (int i = 1; i < pts.size(); i++) path.lineTo(pts.get(i)[0], pts.get(i)[1]);

        // 外发光
        line.setStrokeWidth(14f * density);
        line.setColor(0xFF7C6BF5);
        line.setAlpha((int) (60 * alpha));
        c.drawPath(path, line);

        // 线身
        line.setStrokeWidth(5f * density);
        line.setColor(0xFF6D5BEF);
        line.setAlpha((int) (235 * alpha));
        c.drawPath(path, line);

        // 拐点小圆点
        line.setStyle(Paint.Style.FILL);
        line.setColor(0xFFFFD166);
        line.setAlpha((int) (255 * alpha));
        for (int i = 1; i < pts.size() - 1; i++) {
            c.drawCircle(pts.get(i)[0], pts.get(i)[1], 5.5f * density, line);
        }
        line.setStyle(Paint.Style.STROKE);
        line.setAlpha(255);
    }
}
