package app.tempo.tracker;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;
import java.util.Locale;

/**
 * Large countdown dial. A thick ring fills clockwise as time passes and is a full circle when the
 * time is up. The centre shows the remaining time in the largest sensible unit (hours with one
 * decimal, then whole minutes, then seconds), the unit, and the exact clock.
 */
final class TimerRing extends View {
  private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG),
      arc = new Paint(Paint.ANTI_ALIAS_FLAG),
      disc = new Paint(Paint.ANTI_ALIAS_FLAG),
      big = new Paint(Paint.ANTI_ALIAS_FLAG),
      small = new Paint(Paint.ANTI_ALIAS_FLAG),
      dot = new Paint(Paint.ANTI_ALIAS_FLAG),
      glow = new Paint(Paint.ANTI_ALIAS_FLAG),
      fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path starPath = new Path();
  private final RectF box = new RectF();
  private float progress;
  private String value = "", unit = "", detail = "";
  private int color = 0xff3f9a4e;

  TimerRing(Context c) {
    super(c);
    track.setStyle(Paint.Style.STROKE);
    track.setColor(0x1f1e211c);
    arc.setStyle(Paint.Style.STROKE);
    arc.setStrokeCap(Paint.Cap.ROUND);
    disc.setColor(0x59ffffff);
    big.setColor(0xff1e211c);
    big.setTextAlign(Paint.Align.CENTER);
    big.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
    small.setTextAlign(Paint.Align.CENTER);
    small.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    dot.setColor(0xffffffff);
  }

  /** Called with the progress and phase colour whenever the dial updates. */
  java.util.function.BiConsumer<Float, Integer> onSet;

  private final long[] starAt = new long[3];
  private long popAt, flashAt;

  private boolean secondsLeft() {
    return unit.startsWith("second") && value.matches("\\d+") && Integer.parseInt(value) <= 10;
  }

  void set(float progress, String value, String unit, String detail, int color) {
    progress = Math.max(0, Math.min(1, progress));
    if (onSet != null) onSet.accept(progress, color);
    if (Math.abs(progress - this.progress) < .0005f
        && value.equals(this.value)
        && unit.equals(this.unit)
        && detail.equals(this.detail)
        && color == this.color) return;
    // little events: digits pop when the number changes, stars light up at 25 / 50 / 75 %
    long now = SystemClock.uptimeMillis();
    if (!this.value.isEmpty() && !value.equals(this.value)) {
      popAt = now;
      if (unit.startsWith("second") && value.matches("\\d+") && Integer.parseInt(value) <= 10) flashAt = now;
    }
    for (int k = 0; k < 3; k++) {
      float m = .25f * (k + 1);
      if (this.progress < m && progress >= m && progress - this.progress < .2f) {
        starAt[k] = now;
        performHapticFeedback(HapticFeedbackConstants.CONFIRM);
      }
    }
    this.progress = progress;
    this.value = value;
    this.unit = unit;
    this.detail = detail;
    this.color = color;
    setContentDescription(value + " " + unit + " left, " + detail);
    invalidate();
  }

  /** {value, unit} for the remaining time in the largest sensible unit. */
  static String[] split(long millis) {
    long sec = (long) Math.ceil(Math.max(0, millis) / 1000.0);
    if (sec > 3600) {
      double hours = Math.ceil(sec / 360.0) / 10.0;
      return new String[] {String.format(Locale.getDefault(), "%.1f", hours), "hours"};
    }
    if (sec > 60) return new String[] {"" + (long) Math.ceil(sec / 60.0), "minutes"};
    return new String[] {"" + sec, sec == 1 ? "second" : "seconds"};
  }

  /** Count-up version: floors so the number only grows when a full unit has passed. */
  static String[] splitUp(long millis) {
    long sec = Math.max(0, millis) / 1000;
    if (sec >= 3600)
      return new String[] {
        String.format(Locale.getDefault(), "%.1f", Math.floor(sec / 360.0) / 10.0), "hours"
      };
    if (sec >= 60) {
      long m = sec / 60;
      return new String[] {"" + m, m == 1 ? "minute" : "minutes"};
    }
    return new String[] {"" + sec, sec == 1 ? "second" : "seconds"};
  }

  static String clock(long sec) {
    sec = Math.max(0, sec);
    return sec >= 3600
        ? String.format(Locale.US, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60)
        : String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
  }

  @Override
  protected void onDraw(Canvas c) {
    float size = Math.min(getWidth(), getHeight());
    if (size <= 0) return;
    long now = SystemClock.uptimeMillis();
    float flash = Math.max(0, 1 - (now - flashAt) / 380f);
    float pop = Math.max(0, 1 - (now - popAt) / 300f);
    float cx = getWidth() / 2f, cy = getHeight() / 2f, stroke = size * .085f * (1 + .16f * flash);
    float r = size / 2 - size * .085f / 2 - size * .01f;
    box.set(cx - r, cy - r, cx + r, cy + r);
    c.drawCircle(cx, cy, r - stroke / 2, disc);
    // fine tick marks just inside the ring
    float tickOut = r - size * .085f / 2 - size * .012f;
    Paint tick = small;
    tick.setStyle(Paint.Style.STROKE);
    tick.setStrokeCap(Paint.Cap.ROUND);
    tick.setColor(0x331e211c);
    for (int i = 0; i < 60; i++) {
      double a = Math.toRadians(i * 6 - 90);
      float len = i % 5 == 0 ? size * .026f : size * .012f;
      tick.setStrokeWidth(i % 5 == 0 ? size * .007f : size * .005f);
      c.drawLine(cx + (float) Math.cos(a) * tickOut, cy + (float) Math.sin(a) * tickOut,
          cx + (float) Math.cos(a) * (tickOut - len), cy + (float) Math.sin(a) * (tickOut - len), tick);
    }
    tick.setStyle(Paint.Style.FILL);
    track.setStrokeWidth(stroke);
    c.drawCircle(cx, cy, r, track);
    arc.setStrokeWidth(stroke);
    arc.setColor(color);
    if (progress >= .999f) c.drawCircle(cx, cy, r, styled(arc));
    else if (progress > 0) {
      c.drawArc(box, -90, 360 * progress, false, arc);
      double a = Math.toRadians(-90 + 360 * progress);
      float hx = cx + (float) Math.cos(a) * r, hy = cy + (float) Math.sin(a) * r;
      // soft glow around the travelling head
      glow.setShader(new RadialGradient(hx, hy, stroke * 1.7f, (color & 0x00ffffff) | 0x66000000,
          color & 0x00ffffff, Shader.TileMode.CLAMP));
      c.drawCircle(hx, hy, stroke * 1.7f, glow);
      c.drawCircle(hx, hy, stroke * .22f, dot);
    }
    // milestone stars at 25 / 50 / 75 %
    for (int k = 0; k < 3; k++) {
      double a = Math.toRadians(-90 + 90 * (k + 1));
      float sx = cx + (float) Math.cos(a) * r, sy = cy + (float) Math.sin(a) * r;
      boolean reached = progress >= .25f * (k + 1) - .0005f;
      float bump = Math.max(0, 1 - (now - starAt[k]) / 550f);
      float badge = stroke * (.34f + .22f * bump);
      fillP.setColor(reached ? 0xfffdfdf1 : 0x66ffffff);
      c.drawCircle(sx, sy, badge, fillP);
      fillP.setColor(reached ? 0xfff4b400 : 0x551e211c);
      starPath.reset();
      for (int i = 0; i < 10; i++) {
        double ang = Math.toRadians(-90 + i * 36);
        float rr = i % 2 == 0 ? badge * .78f : badge * .34f;
        float qx = sx + (float) Math.cos(ang) * rr, qy = sy + (float) Math.sin(ang) * rr;
        if (i == 0) starPath.moveTo(qx, qy);
        else starPath.lineTo(qx, qy);
      }
      starPath.close();
      c.drawPath(starPath, fillP);
    }
    // value, sized to fit inside the ring; it pops a little every time it changes
    c.save();
    c.scale(1 + .06f * pop, 1 + .06f * pop, cx, cy);
    float inner = (r - stroke) * 2 * .82f;
    big.setTextSize(size * .34f);
    float w = big.measureText(value);
    if (w > inner) big.setTextSize(big.getTextSize() * inner / w);
    Paint.FontMetrics fm = big.getFontMetrics();
    float valueY = cy - (fm.ascent + fm.descent) / 2 - size * .04f;
    c.drawText(value, cx, valueY, big);
    small.setTextSize(size * .068f);
    small.setColor(color);
    small.setLetterSpacing(.12f);
    c.drawText(unit.toUpperCase(Locale.getDefault()), cx, valueY + size * .1f, small);
    // Short hints ("then set 2") stay; the 00:15 / 00:45 clock is not shown.
    if (!detail.isEmpty() && detail.indexOf(':') < 0) {
      small.setTextSize(size * .056f);
      small.setColor(0xb31e211c);
      small.setLetterSpacing(.02f);
      c.drawText(detail, cx, valueY + size * .18f, small);
    }
    c.restore();
    if (pop > 0 || flash > 0 || now - starAt[0] < 600 || now - starAt[1] < 600 || now - starAt[2] < 600)
      postInvalidateOnAnimation();
  }

  private static Paint styled(Paint p) {
    p.setStyle(Paint.Style.STROKE);
    return p;
  }
}
