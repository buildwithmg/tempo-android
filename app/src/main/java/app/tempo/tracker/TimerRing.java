package app.tempo.tracker;

import android.content.Context;
import android.graphics.*;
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
      dot = new Paint(Paint.ANTI_ALIAS_FLAG);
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

  java.util.function.Consumer<Float> onProgress;

  void set(float progress, String value, String unit, String detail, int color) {
    if (onProgress != null) onProgress.accept(progress);
    progress = Math.max(0, Math.min(1, progress));
    if (Math.abs(progress - this.progress) < .0005f
        && value.equals(this.value)
        && unit.equals(this.unit)
        && detail.equals(this.detail)
        && color == this.color) return;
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
    float cx = getWidth() / 2f, cy = getHeight() / 2f, stroke = size * .085f;
    float r = size / 2 - stroke / 2 - size * .01f;
    box.set(cx - r, cy - r, cx + r, cy + r);
    c.drawCircle(cx, cy, r - stroke / 2, disc);
    track.setStrokeWidth(stroke);
    c.drawCircle(cx, cy, r, track);
    arc.setStrokeWidth(stroke);
    arc.setColor(color);
    if (progress >= .999f) c.drawCircle(cx, cy, r, styled(arc));
    else if (progress > 0) {
      c.drawArc(box, -90, 360 * progress, false, arc);
      double a = Math.toRadians(-90 + 360 * progress);
      c.drawCircle(
          cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, stroke * .22f, dot);
    }
    // value, sized to fit inside the ring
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
  }

  private static Paint styled(Paint p) {
    p.setStyle(Paint.Style.STROKE);
    return p;
  }
}
