package app.tempo.tracker;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/**
 * Tempo's buddy: a soft green pentagon drawn with layered gradients so it reads as a lit, rounded
 * 3D figure. It breathes, blinks, glances around, waves, hops with squash and stretch, cheers with
 * confetti and reacts when tapped.
 */
final class Mascot extends View {
  enum Mood {
    /** Nothing done yet: friendly wave, eager eyebrows. */
    WAVE,
    /** Some progress: little hops and a big smile. */
    HAPPY,
    /** Everything done: jumping, arms up, confetti. */
    CHEER,
    /** A new workout unlocked: proud bounce with sparkles. */
    PROUD,
    /** Looking ahead or back at a quiet day: drowsy eyes and floating z's. */
    SLEEPY
  }

  private static final int LIGHT = 0xff8fdc86, BASE = 0xff4fae5c, DARK = 0xff2a7a3a,
      DEEP = 0xff1d5c2b, INK = 0xff1b1f1a;
  private static final int[] CONFETTI = {
    0xffe94f9a, 0xff3a8ee6, 0xfff4c23d, 0xff4fae5c, 0xffef6a3a, 0xff8c5ce0
  };

  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG),
      body = new Paint(Paint.ANTI_ALIAS_FLAG),
      line = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path pentagon = new Path(), mouth = new Path(), tmp = new Path();
  private final RectF oval = new RectF();
  private final boolean motion;
  private final long born = SystemClock.uptimeMillis();
  private Mood mood;
  private long reactAt = -10000, talkUntil;
  private float radius;
  private ValueAnimator clock;

  Mascot(Context c, Mood mood, boolean motion) {
    super(c);
    this.mood = mood;
    this.motion = motion;
    line.setStyle(Paint.Style.STROKE);
    line.setStrokeCap(Paint.Cap.ROUND);
    line.setStrokeJoin(Paint.Join.ROUND);
    if (motion) {
      clock = ValueAnimator.ofFloat(0, 1);
      clock.setDuration(1000);
      clock.setRepeatCount(ValueAnimator.INFINITE);
      clock.addUpdateListener(v -> invalidate());
    }
  }

  void setMood(Mood m) {
    mood = m;
    invalidate();
  }

  /** A happy jump with raised brows, used when the buddy is tapped or something is logged. */
  void react() {
    reactAt = SystemClock.uptimeMillis() - born;
    talk(1400);
    invalidate();
  }

  /** Flap the mouth as if speaking for {@code ms}. */
  void talk(long ms) {
    talkUntil = SystemClock.uptimeMillis() - born + ms;
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    if (clock != null) clock.start();
  }

  @Override
  protected void onDetachedFromWindow() {
    if (clock != null) clock.cancel();
    super.onDetachedFromWindow();
  }

  @Override
  protected void onSizeChanged(int w, int h, int ow, int oh) {
    float s = Math.min(w, h * .92f);
    radius = s * .34f;
    float r = radius;
    // Body geometry in local coordinates centred on the body, so shaders stay fixed while moving.
    pentagon.reset();
    for (int i = 0; i < 5; i++) {
      double a = Math.toRadians(-90 + 72 * i);
      float x = (float) Math.cos(a) * r * 1.08f, y = (float) Math.sin(a) * r * 1.02f + r * .06f;
      if (i == 0) pentagon.moveTo(x, y);
      else pentagon.lineTo(x, y);
    }
    pentagon.close();
    body.setPathEffect(new CornerPathEffect(r * .42f));
    body.setShader(
        new RadialGradient(
            -r * .38f, -r * .5f, r * 1.75f, new int[] {LIGHT, BASE, DARK},
            new float[] {0, .45f, 1}, Shader.TileMode.CLAMP));
  }

  private static float ease(float x) {
    x = Math.max(0, Math.min(1, x));
    return x * x * (3 - 2 * x);
  }

  @Override
  protected void onDraw(Canvas c) {
    if (radius <= 0) return;
    float w = getWidth(), h = getHeight(), r = radius;
    long t = motion ? SystemClock.uptimeMillis() - born : 600;
    float ground = h - r * .14f;
    float restY = ground - r * 1.27f;

    // --- Motion: hop with anticipation squash, airborne stretch and landing squash ---
    float hop = 0, sx = 1, sy = 1;
    float breathe = (float) Math.sin(t / 620.0) * .022f;
    sx -= breathe;
    sy += breathe;
    float period = 0, height = 0;
    switch (mood) {
      case HAPPY:
        period = 2200;
        height = r * .22f;
        break;
      case CHEER:
        period = 1000;
        height = r * .5f;
        break;
      case PROUD:
        period = 1600;
        height = r * .3f;
        break;
      default:
        break;
    }
    long since = t - reactAt;
    boolean reacting = motion && since >= 0 && since < 900;
    float phase = -1;
    if (reacting) {
      phase = since / 900f;
      height = r * .62f;
    } else if (period > 0 && motion) phase = (t % (long) period) / period;
    if (phase >= 0) {
      if (phase < .16f) { // anticipation squash
        float q = (float) Math.sin(Math.PI * phase / .16f);
        sx += .12f * q;
        sy -= .12f * q;
      } else if (phase < .7f) { // airborne
        float p = (phase - .16f) / .54f;
        hop = height * 4 * p * (1 - p);
        float v = Math.abs(1 - 2 * p);
        sx -= .07f * v;
        sy += .09f * v;
      } else if (phase < .86f) { // landing squash
        float q = (float) Math.sin(Math.PI * (phase - .7f) / .16f);
        sx += .14f * q;
        sy -= .13f * q;
      }
    }
    float cx = w / 2, cy = restY - hop;

    // --- Ground shadow shrinks as the buddy rises ---
    float lift = Math.min(1, hop / (r * .7f));
    float sw = r * (1.05f - .45f * lift);
    fill.setShader(
        new RadialGradient(cx, ground, sw, new int[] {0x55203020, 0x00203020}, null,
            Shader.TileMode.CLAMP));
    oval.set(cx - sw, ground - sw * .22f, cx + sw, ground + sw * .22f);
    c.drawOval(oval, fill);
    fill.setShader(null);

    // --- Effects behind the body ---
    if (mood == Mood.CHEER || reacting) confetti(c, w, h, t);
    if (mood == Mood.PROUD) sparkles(c, cx, cy, r, t);

    c.save();
    c.translate(cx, cy);
    // squash/stretch pivots at the feet so the buddy stays grounded
    c.scale(sx, sy, 0, r * 1.1f);

    // --- Arms (behind the body) ---
    float leftArm = 28, rightArm = -28; // degrees from hanging straight down, outward positive
    boolean armsUp = mood == Mood.CHEER || reacting;
    if (armsUp) {
      float flap = (float) Math.sin(t / 140.0) * 14;
      leftArm = 150 + flap;
      rightArm = -150 - flap;
    } else if (mood == Mood.WAVE) {
      long cycle = t % 5200;
      if (cycle < 2200) {
        float in = ease(Math.min(cycle, 2200 - cycle) / 300f);
        float wave = (float) Math.sin(cycle / 120.0) * 22;
        rightArm = -28 + (-115 + wave + 28) * in;
      }
    } else if (mood == Mood.PROUD) {
      leftArm = 55;
      rightArm = -55;
    } else if (mood == Mood.SLEEPY) {
      leftArm = 12;
      rightArm = -12;
    } else {
      float swing = (float) Math.sin(t / 700.0) * 8;
      leftArm += swing;
      rightArm += swing;
    }
    arm(c, -r * .86f, r * .1f, leftArm, r);
    arm(c, r * .86f, r * .1f, rightArm, r);

    // --- Feet ---
    foot(c, -r * .36f, r * 1.0f, r);
    foot(c, r * .36f, r * 1.0f, r);

    // --- Body with lighting ---
    c.drawPath(pentagon, body);
    // ambient occlusion toward the bottom edge
    fill.setShader(
        new LinearGradient(0, r * .2f, 0, r * 1.15f, 0x00000000, 0x33102a14,
            Shader.TileMode.CLAMP));
    fill.setPathEffect(body.getPathEffect());
    c.drawPath(pentagon, fill);
    fill.setPathEffect(null);
    // belly
    fill.setShader(
        new RadialGradient(0, r * .3f, r * .62f, new int[] {0x55d8f7c4, 0x00d8f7c4}, null,
            Shader.TileMode.CLAMP));
    oval.set(-r * .6f, -r * .12f, r * .6f, r * .9f);
    c.drawOval(oval, fill);
    // glossy specular highlight
    c.save();
    c.rotate(-32, -r * .45f, -r * .5f);
    fill.setShader(
        new RadialGradient(-r * .45f, -r * .5f, r * .3f, new int[] {0xb0ffffff, 0x00ffffff},
            null, Shader.TileMode.CLAMP));
    oval.set(-r * .75f, -r * .64f, -r * .15f, -r * .36f);
    c.drawOval(oval, fill);
    c.restore();
    // rim light on the right edge
    line.setShader(
        new LinearGradient(r * .4f, 0, r * 1.1f, 0, 0x00ffffff, 0x40ffffff,
            Shader.TileMode.CLAMP));
    line.setStrokeWidth(r * .05f);
    line.setPathEffect(body.getPathEffect());
    c.drawPath(pentagon, line);
    line.setShader(null);
    line.setPathEffect(null);
    fill.setShader(null);

    face(c, r, t, reacting);
    c.restore();

    if (mood == Mood.SLEEPY && motion) zees(c, cx + r * .9f, cy - r * .9f, r, t);
  }

  private void arm(Canvas c, float x, float y, float degrees, float r) {
    c.save();
    c.rotate(degrees, x, y);
    float len = r * .5f, thick = r * .2f;
    fill.setShader(
        new LinearGradient(x - thick, 0, x + thick, 0, BASE, DARK, Shader.TileMode.CLAMP));
    oval.set(x - thick / 2, y, x + thick / 2, y + len);
    c.drawRoundRect(oval, thick / 2, thick / 2, fill);
    fill.setShader(
        new RadialGradient(x - thick * .2f, y + len - thick * .2f, thick * .7f, LIGHT, BASE,
            Shader.TileMode.CLAMP));
    c.drawCircle(x, y + len, thick * .62f, fill);
    fill.setShader(null);
    c.restore();
  }

  private void foot(Canvas c, float x, float y, float r) {
    fill.setShader(
        new RadialGradient(x - r * .06f, y - r * .06f, r * .3f, new int[] {BASE, DARK, DEEP},
            null, Shader.TileMode.CLAMP));
    oval.set(x - r * .24f, y - r * .12f, x + r * .24f, y + r * .13f);
    c.drawOval(oval, fill);
    fill.setShader(null);
  }

  private void face(Canvas c, float r, long t, boolean reacting) {
    // --- Gaze: drift around, look up when reacting ---
    float gx = (float) Math.sin(t / 1900.0) * .8f, gy = (float) Math.sin(t / 2700.0) * .4f;
    if (reacting) {
      gx = 0;
      gy = -.6f;
    }
    if (mood == Mood.SLEEPY) gy = .6f;

    // --- Blink: every ~3.6 s, a double blink every fourth time ---
    long cycle = t % 3600;
    float open = 1;
    if (cycle < 150) open = Math.abs(cycle - 75) / 75f;
    else if ((t / 3600) % 4 == 3 && cycle > 260 && cycle < 410)
      open = Math.abs(cycle - 335) / 75f;
    if (mood == Mood.SLEEPY) open = Math.min(open, .38f + .08f * (float) Math.sin(t / 900.0));
    if (!motion) open = mood == Mood.SLEEPY ? .38f : 1;

    float ex = r * .33f, ey = -r * .12f, rx = r * .22f, ry = r * .27f;
    boolean happyEyes = mood == Mood.CHEER;
    for (int side = -1; side <= 1; side += 2) eye(c, side * ex, ey, rx, ry, gx, gy, open, happyEyes);

    // --- Eyebrows express the mood ---
    line.setColor(INK);
    line.setStrokeWidth(r * .06f);
    float lift = reacting ? r * .12f : mood == Mood.WAVE ? r * .04f : 0;
    float tilt = mood == Mood.SLEEPY ? -8 : mood == Mood.PROUD ? 10 : 0;
    for (int side = -1; side <= 1; side += 2) {
      c.save();
      c.rotate(side * tilt, side * ex, ey - ry - r * .1f);
      oval.set(side * ex - rx * .8f, ey - ry - r * .14f - lift, side * ex + rx * .8f,
          ey - ry + r * .06f - lift);
      c.drawArc(oval, 205, 130, false, line);
      c.restore();
    }

    // --- Blush ---
    fill.setShader(
        new RadialGradient(0, 0, r * .14f, new int[] {0xc8ff7f9e, 0x00ff7f9e}, null,
            Shader.TileMode.CLAMP));
    for (int side = -1; side <= 1; side += 2) {
      c.save();
      c.translate(side * r * .55f, r * .17f);
      oval.set(-r * .15f, -r * .09f, r * .15f, r * .09f);
      c.drawOval(oval, fill);
      c.restore();
    }
    fill.setShader(null);

    // --- Mouth ---
    boolean talking = motion && t < talkUntil;
    float chatter = talking ? (float) (Math.sin(t / 75.0) * .5 + .5) : 0;
    float my = r * .26f;
    if (mood == Mood.SLEEPY && !reacting) {
      line.setStrokeWidth(r * .05f);
      float yawn = motion ? Math.max(0, (float) Math.sin(t / 2600.0)) : 0;
      if (yawn > .6f) {
        fill.setColor(0xff4a1d24);
        oval.set(
            -r * .07f, my - r * .05f, r * .07f, my + r * .05f + r * .1f * (yawn - .6f) * 2.5f);
        c.drawOval(oval, fill);
      } else c.drawLine(-r * .09f, my, r * .09f, my + r * .01f, line);
      return;
    }
    boolean open2 = mood != Mood.WAVE || talking || reacting;
    float mw = r * (open2 ? .26f : .2f);
    if (!open2) {
      line.setStrokeWidth(r * .06f);
      oval.set(-mw, my - r * .16f, mw, my + r * .1f);
      c.drawArc(oval, 20, 140, false, line);
      return;
    }
    float depth = r * (mood == Mood.CHEER || reacting ? .3f : .2f) * (1 + .5f * chatter);
    mouth.reset();
    mouth.moveTo(-mw, my);
    mouth.quadTo(0, my + r * .04f, mw, my);
    mouth.cubicTo(mw * .95f, my + depth * 1.3f, -mw * .95f, my + depth * 1.3f, -mw, my);
    mouth.close();
    fill.setColor(0xff4a1d24);
    c.drawPath(mouth, fill);
    c.save();
    c.clipPath(mouth);
    // tongue
    fill.setColor(0xffef7c8c);
    oval.set(-mw * .6f, my + depth * .55f, mw * .6f, my + depth * 1.6f);
    c.drawOval(oval, fill);
    // top teeth
    fill.setColor(0xfffdfdf6);
    oval.set(-mw * .7f, my - r * .05f, mw * .7f, my + r * .055f);
    c.drawRoundRect(oval, r * .03f, r * .03f, fill);
    c.restore();
    line.setStrokeWidth(r * .035f);
    line.setColor(0xff2a1014);
    c.drawPath(mouth, line);
  }

  private void eye(
      Canvas c, float x, float y, float rx, float ry, float gx, float gy, float open,
      boolean happy) {
    oval.set(x - rx, y - ry, x + rx, y + ry);
    if (happy) {
      // joyful closed eyes: thick upward arcs
      line.setColor(INK);
      line.setStrokeWidth(rx * .38f);
      RectF arc = new RectF(x - rx * .85f, y - ry * .35f, x + rx * .85f, y + ry * .9f);
      c.drawArc(arc, 200, 140, false, line);
      return;
    }
    // sclera with soft shading
    fill.setShader(
        new RadialGradient(x - rx * .3f, y - ry * .4f, ry * 1.4f, 0xffffffff, 0xffd9e3d4,
            Shader.TileMode.CLAMP));
    c.drawOval(oval, fill);
    fill.setShader(null);
    c.save();
    tmp.reset();
    tmp.addOval(oval, Path.Direction.CW);
    c.clipPath(tmp);
    // pupil with a hint of iris colour
    float px = x + gx * rx * .32f, py = y + gy * ry * .25f + ry * .08f, pr = rx * .62f;
    fill.setShader(
        new RadialGradient(px, py + pr * .3f, pr, 0xff3d3524, INK, Shader.TileMode.CLAMP));
    c.drawCircle(px, py, pr, fill);
    fill.setShader(null);
    fill.setColor(0xffffffff);
    c.drawCircle(px - pr * .32f, py - pr * .38f, pr * .3f, fill);
    c.drawCircle(px + pr * .35f, py + pr * .3f, pr * .13f, fill);
    // eyelid closes from the top using the body shader so it matches the skin
    if (open < .98f) {
      float lid = y - ry + 2 * ry * (1 - open);
      c.drawRect(x - rx * 1.2f, y - ry * 1.2f, x + rx * 1.2f, lid, body);
      line.setColor(DEEP);
      line.setStrokeWidth(rx * .14f);
      c.drawLine(x - rx, lid, x + rx, lid, line);
    }
    c.restore();
    // outline
    line.setColor(0x661d5c2b);
    line.setStrokeWidth(rx * .1f);
    c.drawOval(oval, line);
  }

  private void confetti(Canvas c, float w, float h, long t) {
    for (int i = 0; i < 18; i++) {
      long seed = (i + 1) * 2654435761L;
      float speed = 1400 + (seed >>> 8) % 900;
      float p = ((t + (seed >>> 3) % 2000) % (long) speed) / speed;
      float x = ((seed >>> 5) % 1000) / 1000f * w;
      x += (float) Math.sin(p * 6 + i) * w * .04f;
      float y = -h * .05f + p * h * .95f;
      fill.setColor(CONFETTI[i % CONFETTI.length]);
      fill.setAlpha((int) (255 * Math.min(1, (1 - p) * 3)));
      c.save();
      c.rotate(p * 720 + i * 40, x, y);
      if (i % 3 == 0) c.drawCircle(x, y, w * .018f, fill);
      else c.drawRect(x - w * .022f, y - w * .01f, x + w * .022f, y + w * .01f, fill);
      c.restore();
    }
    fill.setAlpha(255);
  }

  private void sparkles(Canvas c, float cx, float cy, float r, long t) {
    fill.setColor(0xfff4c23d);
    for (int i = 0; i < 5; i++) {
      double a = Math.toRadians(i * 72 + t / 40.0);
      float d = r * (1.45f + .1f * (float) Math.sin(t / 300.0 + i));
      float x = cx + (float) Math.cos(a) * d, y = cy + (float) Math.sin(a) * d * .8f;
      float s = r * (.09f + .05f * (float) Math.sin(t / 220.0 + i * 1.7));
      tmp.reset();
      tmp.moveTo(x, y - s * 2);
      tmp.quadTo(x, y, x + s * 2, y);
      tmp.quadTo(x, y, x, y + s * 2);
      tmp.quadTo(x, y, x - s * 2, y);
      tmp.quadTo(x, y, x, y - s * 2);
      c.drawPath(tmp, fill);
    }
  }

  private void zees(Canvas c, float x, float y, float r, long t) {
    fill.setColor(0xff70766a);
    fill.setTypeface(Typeface.create("casual", Typeface.BOLD));
    for (int i = 0; i < 3; i++) {
      float p = ((t + i * 900) % 2700) / 2700f;
      fill.setAlpha((int) (255 * Math.sin(Math.PI * p)));
      fill.setTextSize(r * (.22f + .12f * i));
      c.drawText(
          "z",
          x + r * .25f * i + (float) Math.sin(p * 6) * r * .05f,
          y - p * r * .6f - i * r * .12f,
          fill);
    }
    fill.setAlpha(255);
  }
}
