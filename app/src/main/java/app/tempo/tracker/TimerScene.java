package app.tempo.tracker;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

/**
 * The buddy's little home under the dial: a soft sky, grass, a tent and a pair of dumbbells. A
 * flower blooms in the grass for every slice of the timer that passes, so the garden fills up as
 * you work. The buddy itself is drawn on top by {@link LiveBuddy}, using the same measurements.
 */
final class TimerScene extends View {
  private static float dens() {
    return android.content.res.Resources.getSystem().getDisplayMetrics().density;
  }

  /** The grass line sits a fixed distance above the bottom, so a taller card just adds sky. */
  static float groundY(float h) {
    return h - Math.min(h * .28f, 20 * dens());
  }

  /** How far below the grass line the feet and props stand. */
  static float footOff(float h) {
    return Math.min(h * .1f, 7 * dens());
  }

  static float unit(float h) {
    return Math.min(h, 62 * dens());
  }

  static float tentX(float w) {
    return w * .15f;
  }

  static float dumbX(float w) {
    return w * .84f;
  }

  private static final int FLOWERS = 8;
  private static final float[] SPOT = {.31f, .40f, .49f, .57f, .66f, .73f, .93f, .06f};
  private static final int[] BLOOM = {0xffe94f9a, 0xfff4c23d, 0xffffffff, 0xff6aa8f0};
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path path = new Path();
  private final RectF box = new RectF();
  private final long[] bornAt = new long[FLOWERS];
  private final boolean[] up = new boolean[FLOWERS];
  private float progress;
  private int tone = 0xff3f9a4e;
  private final float[] blades = new float[24];

  TimerScene(Context c) {
    super(c);
    Random r = new Random(5);
    for (int i = 0; i < blades.length; i++) blades[i] = r.nextFloat();
  }

  /** Timer progress 0..1 and the current phase colour. */
  void set(float progress, int tone) {
    this.tone = tone;
    long now = SystemClock.uptimeMillis();
    for (int i = 0; i < FLOWERS; i++) {
      boolean shows = progress >= (i + 1) / (float) (FLOWERS + 1);
      if (shows && !up[i]) bornAt[i] = now;
      up[i] = shows;
    }
    this.progress = progress;
    invalidate();
  }

  private static int mix(int a, int b, float t) {
    int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
    int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
    int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
    return Color.rgb(r, g, bl);
  }

  @Override
  protected void onDraw(Canvas c) {
    float w = getWidth(), h = getHeight();
    if (w <= 0 || h <= 0) return;
    float g = groundY(h), radius = h * .2f;
    // sky card, a pale wash of the phase colour
    p.setStyle(Paint.Style.FILL);
    p.setShader(new LinearGradient(0, 0, 0, h, mix(0xffffffff, tone, .1f) & 0x00ffffff | 0x99000000,
        mix(0xffffffff, 0xffb9dfa8, .45f) & 0x00ffffff | 0x99000000, Shader.TileMode.CLAMP));
    box.set(0, 0, w, h);
    c.drawRoundRect(box, radius, radius, p);
    p.setShader(null);
    c.save();
    path.reset();
    path.addRoundRect(box, radius, radius, Path.Direction.CW);
    c.clipPath(path);
    // soft far hills and a pale sun
    p.setColor(0x1f4fae5c);
    box.set(-w * .1f, g - h * .42f, w * .55f, g + h * .5f);
    c.drawOval(box, p);
    box.set(w * .35f, g - h * .34f, w * 1.1f, g + h * .5f);
    c.drawOval(box, p);
    // The sun crosses the sky from morning to evening; at night a moon and a few stars take over.
    java.util.Calendar cal = java.util.Calendar.getInstance();
    float hour = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60f;
    boolean day = hour >= 6 && hour < 18;
    float f = day ? (hour - 6) / 12f : ((hour >= 18 ? hour - 18 : hour + 6) / 12f);
    float sunX = w * (.22f + .56f * f), sunY = h * (.34f - .2f * (float) Math.sin(Math.PI * f));
    if (day) {
      p.setColor(0x55f6d36a);
      c.drawCircle(sunX, sunY, h * .13f, p);
    } else {
      p.setColor(0x14101a40);
      c.drawRect(0, 0, w, g, p);
      p.setColor(0x66f4c23d);
      for (int i = 0; i < 7; i++) c.drawCircle(w * (.1f + .13f * i + .03f * (i % 2)), h * (.12f + .1f * ((i * 3) % 4)), h * .012f, p);
      p.setColor(0xaaf3ecc0);
      c.drawCircle(sunX, sunY, h * .12f, p);
      p.setColor(0xffdfe9d4);
      c.drawCircle(sunX + h * .06f, sunY - h * .03f, h * .1f, p);
    }
    // grass floor
    p.setColor(0x80a5d492);
    c.drawRect(0, g, w, h, p);
    p.setColor(0x66679f55);
    c.drawRect(0, g, w, g + h * .035f, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeWidth(h * .02f);
    p.setColor(0x66679f55);
    for (int i = 0; i < blades.length; i++) {
      float bx = (i + blades[i]) / blades.length * w, by = g + h * (.03f + .15f * blades[(i * 7) % blades.length]);
      float lean = (blades[(i * 3) % blades.length] - .5f) * h * .08f;
      c.drawLine(bx, by, bx + lean, by - h * .07f, p);
    }
    p.setStyle(Paint.Style.FILL);
    tent(c, tentX(w), g, unit(h));
    dumbbells(c, dumbX(w), g, unit(h));
    c.restore();
    if (SystemClock.uptimeMillis() - lastBloom() < 600) postInvalidateOnAnimation();
  }

  private long lastBloom() {
    long m = 0;
    for (long b : bornAt) m = Math.max(m, b);
    return m;
  }

  private void tent(Canvas c, float x, float g, float h) {
    float tw = h * .66f, th = h * .52f;
    // shadow
    p.setColor(0x22000000);
    box.set(x - tw * .55f, g - h * .03f, x + tw * .55f, g + h * .05f);
    c.drawOval(box, p);
    path.reset();
    path.moveTo(x - tw / 2, g);
    path.lineTo(x, g - th);
    path.lineTo(x + tw / 2, g);
    path.close();
    p.setColor(0xfff0cf9d);
    c.drawPath(path, p);
    path.reset();
    path.moveTo(x, g - th);
    path.lineTo(x + tw / 2, g);
    path.lineTo(x + tw * .12f, g);
    path.close();
    p.setColor(0xffdcb078);
    c.drawPath(path, p);
    // door
    path.reset();
    path.moveTo(x - tw * .17f, g);
    path.lineTo(x, g - th * .62f);
    path.lineTo(x + tw * .17f, g);
    path.close();
    p.setColor(0xff6b4a2f);
    c.drawPath(path, p);
    // pole and a little green flag
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(h * .018f);
    p.setColor(0xff6b4a2f);
    c.drawLine(x, g - th, x, g - th - h * .12f, p);
    p.setStyle(Paint.Style.FILL);
    path.reset();
    path.moveTo(x, g - th - h * .12f);
    path.lineTo(x + h * .13f, g - th - h * .085f);
    path.lineTo(x, g - th - h * .05f);
    path.close();
    p.setColor(0xff4fae5c);
    c.drawPath(path, p);
  }

  private void dumbbells(Canvas c, float x, float g, float h) {
    float bar = h * .5f, plate = h * .14f, th = h * .055f;
    // one standing flat on the floor, one leaning behind it
    for (int k = 0; k < 2; k++) {
      float cx = x + (k == 0 ? 0 : -h * .3f), cy = g + h * (k == 0 ? .1f : .05f);
      float s = k == 0 ? 1f : .78f;
      p.setColor(0x22000000);
      box.set(cx - bar * s * .55f, cy - th * .5f, cx + bar * s * .55f, cy + th * 1.3f);
      c.drawOval(box, p);
      p.setColor(0xff6d7468);
      box.set(cx - bar * s / 2, cy - th * .4f, cx + bar * s / 2, cy + th * .4f);
      c.drawRoundRect(box, th, th, p);
      p.setColor(k == 0 ? 0xff3f6f4a : 0xff4a5a50);
      for (int side = -1; side <= 1; side += 2) {
        float px = cx + side * bar * s * .46f;
        box.set(px - plate * s * .35f, cy - plate * s * .85f, px + plate * s * .35f, cy + plate * s * .85f);
        c.drawRoundRect(box, plate * .25f, plate * .25f, p);
      }
    }
  }

  private void flowers(Canvas c, float w, float g, float h) {
    long now = SystemClock.uptimeMillis();
    for (int i = 0; i < FLOWERS; i++) {
      if (!up[i]) continue;
      float age = Math.min(1, (now - bornAt[i]) / 450f);
      float s = age < 1 ? (float) (1 + 2.2 * Math.pow(age - 1, 3) + 1.2 * Math.pow(age - 1, 2)) : 1;
      float fx = SPOT[i] * w, fy = g + h * (.12f + .06f * ((i * 5) % 3)), stem = h * .12f * s;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(h * .02f);
      p.setColor(0xff4f8f45);
      c.drawLine(fx, fy, fx, fy - stem, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(BLOOM[i % BLOOM.length]);
      float r = h * .05f * s;
      for (int k = 0; k < 5; k++) {
        double a = Math.toRadians(k * 72 - 90);
        c.drawCircle(fx + (float) Math.cos(a) * r, fy - stem + (float) Math.sin(a) * r, r * .8f, p);
      }
      p.setColor(0xfff4c23d);
      c.drawCircle(fx, fy - stem, r * .7f, p);
    }
  }
}
