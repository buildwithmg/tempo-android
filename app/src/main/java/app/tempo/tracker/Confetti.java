package app.tempo.tracker;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import java.util.Random;

/** A short burst of falling confetti drawn over the screen; it removes itself when it is done. */
final class Confetti extends View {
  private static final int[] COLORS = {
    0xff3f9a4e, 0xfff2b705, 0xffe8590c, 0xffd6336c, 0xff3b82f6, 0xff8b5cf6, 0xff14b8a6
  };
  private final float[] x, y, vx, vy, size, spin, angle;
  private final int[] color;
  private final boolean[] round;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final long born = SystemClock.uptimeMillis();
  private long last = born;
  private final long life;

  Confetti(Context c, int count, int width, int height) {
    super(c);
    Random r = new Random();
    x = new float[count];
    y = new float[count];
    vx = new float[count];
    vy = new float[count];
    size = new float[count];
    spin = new float[count];
    angle = new float[count];
    color = new int[count];
    round = new boolean[count];
    float d = c.getResources().getDisplayMetrics().density;
    life = count > 70 ? 3600 : 2800;
    for (int i = 0; i < count; i++) {
      // Two cannons at the top corners fire inwards, then everything drifts down.
      boolean left = i % 2 == 0;
      x[i] = left ? width * .1f : width * .9f;
      y[i] = height * .12f + r.nextFloat() * height * .05f;
      vx[i] = (left ? 1 : -1) * (120 + r.nextFloat() * 420) * d;
      vy[i] = (-40 + r.nextFloat() * 420) * d;
      size[i] = (5 + r.nextFloat() * 6) * d;
      spin[i] = (r.nextFloat() - .5f) * 14;
      angle[i] = r.nextFloat() * 6.28f;
      color[i] = COLORS[r.nextInt(COLORS.length)];
      round[i] = r.nextInt(4) == 0;
    }
    setClickable(false);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }

  /** Throws confetti over the given container. */
  static void burst(ViewGroup stage, boolean big) {
    int w = stage.getWidth(), h = stage.getHeight();
    if (w == 0 || h == 0) return;
    stage.addView(
        new Confetti(stage.getContext(), big ? 120 : 55, w, h),
        new ViewGroup.LayoutParams(-1, -1));
  }

  @Override
  protected void onDraw(Canvas c) {
    long now = SystemClock.uptimeMillis();
    float dt = Math.min(.05f, (now - last) / 1000f);
    last = now;
    float age = (now - born) / (float) life;
    float d = getResources().getDisplayMetrics().density;
    for (int i = 0; i < x.length; i++) {
      vy[i] += 900 * d * dt;
      vx[i] *= 1 - 1.4f * dt;
      vy[i] = Math.min(vy[i], 420 * d);
      x[i] += vx[i] * dt + (float) Math.sin(now / 260.0 + i) * 18 * d * dt;
      y[i] += vy[i] * dt;
      angle[i] += spin[i] * dt;
      paint.setColor(color[i]);
      paint.setAlpha((int) (255 * Math.min(1, Math.max(0, (1 - age) * 3.2))));
      c.save();
      c.translate(x[i], y[i]);
      c.rotate((float) Math.toDegrees(angle[i]));
      if (round[i]) c.drawCircle(0, 0, size[i] * .5f, paint);
      else c.drawRect(-size[i] * .5f, -size[i] * .3f, size[i] * .5f, size[i] * .3f, paint);
      c.restore();
    }
    if (now - born < life) postInvalidateOnAnimation();
    else if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
  }
}
