package app.tempo.tracker;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.util.Random;

/**
 * The buddy on the timer screen, drawn live instead of played from fixed clips so it never jumps
 * between scenes. Everything it does (mood, face, bounce, wandering, looking at the progress dot,
 * moving its mouth with the voice) eases towards a target, so changes always blend.
 */
final class LiveBuddy extends View implements Voiced {
  private static final int GREEN = 0xff4fae5c, GREEN_MID = 0xff49a756, GREEN_LOW = 0xff44a051,
      INK = 0xff1b1f1a;
  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path path = new Path();
  private final RectF box = new RectF();
  private final Random random = new Random();
  private final boolean motion;
  private Mascot.Mood mood;
  private Runnable onTap;

  // eased face and body parameters
  private float dot = 1, arc = 0, smile = .5f, open = 0, hopEnergy = .2f, joy = 0, zz = 0, droop = 0,
      speak = 0, breath = 3.5f, wander = 1, sq = 0;
  // physics
  private float x, vx, tx, y, vy;
  private long last = SystemClock.uptimeMillis(), nextHop, nextWander, nextBlink, blinkUntil, speakUntil;
  private float t, progress, lookX, lookY, size, cx, cy, bw, tapX0, tapX1, tapY0, tapY1;
  private float impulse; // extra joy from taps and events, fades away

  LiveBuddy(Context c, Mascot.Mood mood, boolean motion) {
    super(c);
    this.mood = mood;
    this.motion = motion;
    line.setStyle(Paint.Style.STROKE);
    line.setStrokeCap(Paint.Cap.ROUND);
    line.setStrokeJoin(Paint.Join.ROUND);
    setWillNotDraw(false);
  }

  void setOnBuddyTap(Runnable r) {
    onTap = r;
  }

  void setMood(Mascot.Mood m) {
    if (m == mood) return;
    // A change of mood is celebrated with a little bounce, never a cut.
    if (m == Mascot.Mood.CHEER || m == Mascot.Mood.PROUD) jump(.1f);
    mood = m;
  }

  /** Timer progress 0..1, so the buddy can look at the dot travelling around the ring. */
  void setProgress(float p) {
    progress = p;
  }

  void react() {
    impulse = 1;
    jump(.16f);
  }

  void talk(long ms) {
    speakUntil = Math.max(speakUntil, SystemClock.uptimeMillis() + ms);
  }

  @Override
  public void speak(long ms) {
    speakUntil = SystemClock.uptimeMillis() + ms + 150;
  }

  @Override
  public void hush() {
    speakUntil = 0;
  }

  private void jump(float height) {
    if (size <= 0) return;
    float g = 6 * size;
    vy = -(float) Math.sqrt(2 * g * height * size);
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    Mascot.LIVE.add(this);
    last = SystemClock.uptimeMillis();
  }

  @Override
  protected void onDetachedFromWindow() {
    Mascot.LIVE.remove(this);
    super.onDetachedFromWindow();
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    boolean on = e.getX() >= tapX0 && e.getX() <= tapX1 && e.getY() >= tapY0 && e.getY() <= tapY1;
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return on;
    if (e.getActionMasked() == MotionEvent.ACTION_UP && on) {
      react();
      if (onTap != null) onTap.run();
    }
    return on;
  }

  private static float ease(float cur, float target, float dt, float rate) {
    return cur + (target - cur) * Math.min(1, dt * rate);
  }

  private void step(float dt, long now) {
    t += dt;
    boolean cheer = mood == Mascot.Mood.CHEER, proud = mood == Mascot.Mood.PROUD,
        sleepy = mood == Mascot.Mood.SLEEPY, rest = mood == Mascot.Mood.WAVE;
    float tDot = cheer || proud || sleepy ? 0 : 1;
    float tArc = cheer ? -1 : proud || sleepy ? 1 : 0;
    float tSmile = cheer ? .6f : proud ? .75f : sleepy ? .05f : rest ? .45f : .55f;
    float tOpen = cheer ? .55f : 0;
    float tHop = cheer ? 1 : proud ? .4f : sleepy || rest ? 0 : .22f;
    float tJoy = cheer ? 1 : proud ? .8f : 0;
    float tBreath = cheer ? 1.4f : sleepy ? 7f : rest ? 5f : 3.2f;
    dot = ease(dot, tDot, dt, 7);
    arc = ease(arc, tArc, dt, 7);
    smile = ease(smile, tSmile, dt, 6);
    open = ease(open, tOpen + .1f * impulse, dt, 8);
    hopEnergy = ease(hopEnergy, tHop, dt, 4);
    joy = ease(joy, Math.max(tJoy, impulse), dt, 5);
    zz = ease(zz, sleepy ? 1 : 0, dt, 3);
    droop = ease(droop, sleepy ? 1 : 0, dt, 2.5f);
    breath = ease(breath, tBreath, dt, 2);
    wander = ease(wander, sleepy ? 0 : cheer ? .8f : 1, dt, 3);
    speak = ease(speak, now < speakUntil ? 1 : 0, dt, 12);
    impulse = Math.max(0, impulse - dt * .7f);
    sq = ease(sq, 0, dt, 9);

    // wandering along the top of the ring
    if (now >= nextWander) {
      float range = size * .15f * wander;
      tx = (random.nextFloat() * 2 - 1) * range;
      nextWander = now + 2200 + random.nextInt(3200);
    }
    float k = 11;
    vx += (k * (tx - x) - 2 * (float) Math.sqrt(k) * vx) * dt;
    x += vx * dt;
    // hopping: small happy hops, big cheers, and little steps while walking
    float g = 6 * size;
    vy += g * dt;
    y += vy * dt;
    if (y >= 0) {
      if (vy > size * .5f) sq = Math.min(1, vy / (size * 1.6f));
      y = 0;
      vy = 0;
      if (now >= nextHop && hopEnergy > .12f) {
        jump(.04f + .1f * hopEnergy);
        nextHop = now + (long) ((2200 - 1700 * hopEnergy) * (.7f + random.nextFloat() * .6f));
      }
    }
    // blinking and glancing at the progress dot
    if (now >= nextBlink) {
      blinkUntil = now + 130;
      nextBlink = now + 1800 + random.nextInt(3400);
    }
    double a = Math.toRadians(-90 + 360 * progress);
    float dotX = cx + (float) Math.cos(a) * size * .4475f, dotY = cy + (float) Math.sin(a) * size * .4475f;
    float headX = cx + x, headY = cy - size * .3f;
    float dx = dotX - headX, dy = dotY - headY, len = Math.max(1, (float) Math.hypot(dx, dy));
    // now and then it looks at the digits instead of the dot
    boolean glanceDown = ((int) (t / 3.1f)) % 4 == 3;
    float lx = glanceDown ? 0 : dx / len, ly = glanceDown ? 1 : dy / len;
    if (sleepy) {
      lx = 0;
      ly = 0;
    }
    lookX = ease(lookX, lx, dt, 5);
    lookY = ease(lookY, ly, dt, 5);
  }

  @Override
  protected void onDraw(Canvas c) {
    int w = getWidth(), h = getHeight();
    size = Math.min(w, h);
    if (size <= 0) return;
    cx = w / 2f;
    cy = h / 2f;
    bw = size * .115f;
    long now = SystemClock.uptimeMillis();
    float dt = Math.min(.05f, Math.max(0, (now - last) / 1000f));
    last = now;
    if (motion) step(dt, now);
    float B = bw;
    float feetX = cx + x, feetY = cy - size * .215f + y;
    float lean = Math.max(-9, Math.min(9, vx / size * 22)) + (float) Math.sin(t * 1.3) * 1.5f * (1 - droop);
    float breathe = (float) (.5 + .5 * Math.sin(t * 2 * Math.PI / Math.max(.8, breath)));
    float rise = B * (.05f + .05f * (1 - droop)) * breathe;
    float stretch = Math.max(0, -vy) / (size * 3f);
    float sx = 1 + sq * .12f - stretch * .5f, sy = 1 - sq * .14f + stretch;
    float tiltTop = (float) Math.sin(t * 1.1) * 2.5f * (1 - droop) - droop * 9;

    c.save();
    c.translate(feetX, feetY);
    c.rotate(lean);
    c.scale(sx, sy);
    float ph = B * .6f;
    pill(c, 0, -ph / 2, B, ph, 0, GREEN_LOW);
    pill(c, 0, -ph / 2 - B * .36f - rise * .5f, B, ph, -tiltTop * .4f, GREEN_MID);
    float topY = -ph / 2 - B * .72f - rise;
    pill(c, 0, topY, B, ph, tiltTop, GREEN);
    // face, attached to the top pill
    c.save();
    c.translate(0, topY);
    c.rotate(tiltTop);
    face(c, B, now);
    c.restore();
    sparkles(c, B);
    zeds(c, B);
    c.restore();
    // area that reacts to taps
    tapX0 = feetX - B * .7f;
    tapX1 = feetX + B * .7f;
    tapY0 = feetY - B * 1.5f;
    tapY1 = feetY;
    if (motion) postInvalidateOnAnimation();
  }

  private void pill(Canvas c, float px, float py, float w, float h, float deg, int color) {
    c.save();
    c.translate(px, py);
    c.rotate(deg);
    fill.setColor(color);
    box.set(-w / 2, -h / 2, w / 2, h / 2);
    c.drawRoundRect(box, h / 2, h / 2, fill);
    c.restore();
  }

  private void face(Canvas c, float B, long now) {
    float ex = B * .27f, ey = -B * .03f;
    float lookDx = lookX * B * .045f, lookDy = lookY * B * .03f;
    line.setColor(INK);
    line.setStrokeWidth(B * .075f);
    boolean blink = now < blinkUntil;
    // open eyes (a small vertical dash) fade into closed or happy arcs
    float dotAlpha = Math.max(0, dot);
    if (dotAlpha > .02f) {
      line.setAlpha((int) (255 * dotAlpha));
      float len = B * .105f * (blink ? .15f : 1) * (1 - .35f * speak * 0);
      for (int s = -1; s <= 1; s += 2) {
        float px = s * ex + lookDx, py = ey + lookDy;
        c.drawLine(px, py - len / 2, px, py + len / 2, line);
      }
    }
    float arcAlpha = 1 - dotAlpha;
    if (arcAlpha > .02f) {
      line.setAlpha((int) (255 * arcAlpha));
      line.setStrokeWidth(B * .065f);
      float depth = arc * B * .075f;
      for (int s = -1; s <= 1; s += 2) {
        float px = s * ex + lookDx * .4f, py = ey + B * .02f;
        path.reset();
        path.moveTo(px - B * .1f, py);
        path.quadTo(px, py + depth * 2, px + B * .1f, py);
        c.drawPath(path, line);
      }
    }
    line.setAlpha(255);
    // mouth: a smile that can open as it talks
    float mouthY = B * .17f, mw = B * (.2f + .05f * smile);
    float talk = speak * (.35f + .65f * (.5f + .5f * (float) Math.sin(t * 15 + Math.sin(t * 3.7) * 2)));
    float upper = B * (.04f + .13f * smile), od = B * (.2f * open + .24f * talk);
    line.setStrokeWidth(B * .065f);
    path.reset();
    path.moveTo(-mw, mouthY);
    path.quadTo(0, mouthY + upper * 2, mw, mouthY);
    if (od > B * .012f) {
      path.quadTo(0, mouthY + upper * 2 + od * 2, -mw, mouthY);
      path.close();
      fill.setColor(INK);
      c.drawPath(path, fill);
    }
    c.drawPath(path, line);
  }

  private void sparkles(Canvas c, float B) {
    if (joy < .03f) return;
    float[][] spots = {{-.85f, -1.3f}, {.9f, -1.45f}, {.8f, -.55f}, {-.8f, -.5f}};
    int[] colors = {0xffe94f9a, 0xfff4c23d, 0xff3a8ee6, 0xfff4c23d};
    for (int i = 0; i < spots.length; i++) {
      float tw = .5f + .5f * (float) Math.sin(t * 3.2 + i * 1.7);
      float r = B * .14f * joy * (.6f + .4f * tw);
      fill.setColor(colors[i]);
      float px = spots[i][0] * B, py = spots[i][1] * B;
      path.reset();
      for (int k = 0; k < 8; k++) {
        double ang = Math.toRadians(k * 45 + t * 40);
        float rr = k % 2 == 0 ? r : r * .3f;
        float qx = px + (float) Math.cos(ang) * rr, qy = py + (float) Math.sin(ang) * rr;
        if (k == 0) path.moveTo(qx, qy);
        else path.lineTo(qx, qy);
      }
      path.close();
      c.drawPath(path, fill);
    }
  }

  private void zeds(Canvas c, float B) {
    if (zz < .03f) return;
    line.setColor(0xff70766a);
    line.setStrokeWidth(B * .05f);
    for (int i = 0; i < 2; i++) {
      float ph = ((t / 3.2f + i * .5f) % 1f);
      float a = (float) Math.sin(Math.PI * ph) * zz;
      float zx = B * (.55f + .45f * ph), zy = -B * (1.25f + .6f * ph), r = B * (.07f + .06f * ph);
      line.setAlpha((int) (255 * a));
      path.reset();
      path.moveTo(zx - r, zy - r);
      path.lineTo(zx + r, zy - r);
      path.lineTo(zx - r, zy + r);
      path.lineTo(zx + r, zy + r);
      c.drawPath(path, line);
    }
    line.setAlpha(255);
  }
}
