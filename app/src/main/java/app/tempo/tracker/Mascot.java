package app.tempo.tracker;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Tempo's green buddy: a soft pentagon with a face that grins wider as the day fills up. */
final class Mascot extends View {
  private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG),
      shade = new Paint(Paint.ANTI_ALIAS_FLAG),
      ground = new Paint(Paint.ANTI_ALIAS_FLAG),
      face = new Paint(Paint.ANTI_ALIAS_FLAG),
      mouth = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path shape = new Path(), lip = new Path();
  private final boolean cheer;
  private float lift;
  private final boolean motion;
  private final long born = android.os.SystemClock.uptimeMillis();
  private ValueAnimator bob;

  Mascot(Context c, boolean cheer, boolean motion) {
    super(c);
    this.cheer = cheer;
    this.motion = motion;
    body.setColor(0xff4ca35a);
    shade.setColor(0xff3f9050);
    ground.setColor(0xffe6e8d3);
    face.setColor(0xff1e211c);
    face.setStyle(Paint.Style.STROKE);
    face.setStrokeCap(Paint.Cap.ROUND);
    face.setStrokeJoin(Paint.Join.ROUND);
    mouth.setColor(0xff1e211c);
    float d = getResources().getDisplayMetrics().density;
    body.setPathEffect(new CornerPathEffect(18 * d));
    shade.setPathEffect(new CornerPathEffect(18 * d));
    if (motion) {
      bob = ValueAnimator.ofFloat(0, 1);
      bob.setDuration(1600);
      bob.setRepeatMode(ValueAnimator.REVERSE);
      bob.setRepeatCount(ValueAnimator.INFINITE);
      bob.addUpdateListener(
          v -> {
            lift = (float) v.getAnimatedValue();
            invalidate();
          });
    }
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    if (bob != null) bob.start();
  }

  @Override
  protected void onDetachedFromWindow() {
    if (bob != null) bob.cancel();
    super.onDetachedFromWindow();
  }

  @Override
  protected void onDraw(Canvas c) {
    float w = getWidth(), h = getHeight();
    float size = Math.min(w, h * .86f), cx = w / 2, hop = size * .05f * lift;
    float r = size * .46f, cy = size * .5f + size * .04f - hop;
    float shadow = 1 - .18f * lift;
    c.drawOval(
        cx - r * .8f * shadow, h - size * .1f, cx + r * .8f * shadow, h - size * .01f, ground);
    shape.reset();
    for (int i = 0; i < 5; i++) {
      double a = Math.toRadians(-90 + 72 * i);
      float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
      if (i == 0) shape.moveTo(x, y);
      else shape.lineTo(x, y);
    }
    shape.close();
    c.save();
    c.translate(size * .02f, size * .03f);
    c.drawPath(shape, shade);
    c.restore();
    c.drawPath(shape, body);
    face.setStrokeWidth(size * .035f);
    long t = motion ? android.os.SystemClock.uptimeMillis() - born : 0;
    // Blink roughly every 3.4 s (with a quick double blink now and then), glance side to side.
    long cycle = t % 3400;
    float blink = cycle < 140 ? Math.abs(cycle - 70) / 70f : 1;
    if (t % 13600 > 3400 * 3 && cycle > 260 && cycle < 400) blink = Math.abs(cycle - 330) / 70f;
    blink = Math.max(.08f, Math.min(1, blink));
    float look = (float) Math.sin(t / 1900.0) * r * .07f;
    // Chatter while the speech bubble appears, then settle into a slow breathing smile.
    float talk =
        t < 2400
            ? (float) (Math.sin(t / 110.0) * .5 + .5)
            : (float) (Math.sin(t / 900.0) * .15 + .3);
    float eyeY = cy - r * .08f, gap = r * .26f;
    c.save();
    c.translate(look, 0);
    if (cheer) {
      float er = r * .1f;
      for (float ex : new float[] {cx - gap, cx + gap}) {
        c.save();
        c.scale(1, blink, ex, eyeY);
        c.drawArc(new RectF(ex - er, eyeY - er, ex + er, eyeY + er), 200, 140, false, face);
        c.restore();
      }
    } else {
      float top = r * .08f * blink, bottom = r * .04f * blink;
      c.drawLine(cx - gap, eyeY - top, cx - gap, eyeY + bottom + .01f, face);
      c.drawLine(cx + gap, eyeY - top, cx + gap, eyeY + bottom + .01f, face);
    }
    float my = eyeY + r * .22f, mw = r * (cheer ? .24f : .2f) * (.92f + .1f * talk);
    float depth = mw * (cheer ? 1.1f + .5f * talk : 1.2f + .3f * talk);
    lip.reset();
    lip.moveTo(cx - mw, my);
    lip.lineTo(cx + mw, my);
    lip.quadTo(cx + mw, my + depth, cx, my + depth);
    lip.quadTo(cx - mw, my + depth, cx - mw, my);
    lip.close();
    mouth.setStyle(cheer ? Paint.Style.FILL : Paint.Style.STROKE);
    mouth.setStrokeWidth(size * .03f);
    mouth.setStrokeJoin(Paint.Join.ROUND);
    c.drawPath(lip, mouth);
    c.restore();
  }
}
