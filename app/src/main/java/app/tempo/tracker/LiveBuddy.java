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
  // The three pieces each have their own spring: vertical gap and tilt for the middle and top ones.
  private final float[] gap = new float[2], gapV = new float[2], rot = new float[2], rotV = new float[2];
  private View ring;
  /** How far this view reaches above the garden card, so the buddy can hop out of it. */
  int extra;
  private int activity; // 0 stroll, 1 lift at the dumbbells
  private long nextActivity, nextRep;
  private boolean airborne;

  LiveBuddy(Context c, Mascot.Mood mood, boolean motion) {
    super(c);
    this.mood = mood;
    this.motion = motion;
    line.setStyle(Paint.Style.STROKE);
    line.setStrokeCap(Paint.Cap.ROUND);
    line.setStrokeJoin(Paint.Join.ROUND);
    setWillNotDraw(false);
  }

  /** The dial the buddy looks at; its progress dot is found from this view's position. */
  void setRing(View r) {
    ring = r;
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
    airborne = true;
    // the pieces stay behind for a moment when it takes off, then catch up
    gapV[0] -= size * .5f;
    gapV[1] -= size * .8f;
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

    float w = getWidth(), H = size;
    float left = w * .27f, right = w * .74f, mid = w * .5f;
    // where to go depends on the mood: sleep at the tent, rest beside it, show off in the middle,
    // run around when cheering, and trot or lift weights while working
    if (sleepy) tx = TimerScene.tentX(w);
    else if (rest) tx = TimerScene.tentX(w) + w * .17f;
    else if (proud) tx = mid;
    else if (now >= nextWander) {
      if (cheer) tx = left + random.nextFloat() * (w * .8f - left);
      else if (now >= nextActivity) {
        activity = random.nextInt(3) == 0 ? 1 : 0;
        nextActivity = now + 6000 + random.nextInt(5000);
      }
      if (!cheer) tx = activity == 1 ? TimerScene.dumbX(w) - w * .15f : left + random.nextFloat() * (right - left);
      nextWander = now + (cheer ? 1300 + random.nextInt(1200) : 2600 + random.nextInt(2800));
    }
    float k = cheer ? 16 : 9;
    vx += (k * (tx - x) - 2 * (float) Math.sqrt(k) * vx * (cheer ? .8f : 1)) * dt;
    x += vx * dt;
    // gravity, hops and landings
    float g = 6 * H;
    vy += g * dt;
    y += vy * dt;
    if (y >= 0) {
      if (airborne || vy > H * .5f) {
        sq = Math.min(1, Math.max(sq, vy / (H * 1.6f)));
        // pieces squash into each other as it lands, then spring back
        gapV[0] += vy * .25f;
        gapV[1] += vy * .4f;
      }
      airborne = false;
      y = 0;
      vy = 0;
      boolean lifting = activity == 1 && !cheer && !sleepy && !rest && !proud
          && Math.abs(x - tx) < w * .05f;
      if (lifting && now >= nextRep) {
        sq = Math.max(sq, .9f);
        gapV[0] += H * .8f;
        gapV[1] += H * 1.2f;
        nextRep = now + 750;
      } else if (now >= nextHop && hopEnergy > .12f && !lifting) {
        jump(.045f + .22f * hopEnergy * hopEnergy);
        nextHop = now + (long) ((2200 - 1700 * hopEnergy) * (.7f + random.nextFloat() * .6f));
      }
    }
    // piece springs: underdamped, so the top one wobbles a little more than the middle one
    float[] sep = {.3f, .55f};
    for (int i = 0; i < 2; i++) {
      float air = Math.min(1, Math.abs(vy) / (H * 1.3f)) * (y < -1 ? 1 : 0);
      float target = air * sep[i] * bw * 1.1f;
      float kk = 140, dd = 2 * .38f * (float) Math.sqrt(kk);
      gapV[i] += (kk * (target - gap[i]) - dd * gapV[i]) * dt;
      gap[i] = Math.max(-bw * .25f, Math.min(bw * .9f, gap[i] + gapV[i] * dt));
      float rt = Math.max(-14, Math.min(14, vx / H * 12)) * (i == 0 ? .4f : .9f);
      float rk = 120, rd = 2 * .4f * (float) Math.sqrt(rk);
      rotV[i] += (rk * (rt - rot[i]) - rd * rotV[i]) * dt;
      rot[i] += rotV[i] * dt;
    }
    // blinking and glancing at the progress dot
    if (now >= nextBlink) {
      blinkUntil = now + 130;
      nextBlink = now + 1800 + random.nextInt(3400);
    }
    float dotX = x, dotY = -H * 1.5f;
    if (ring != null && ring.getWidth() > 0) {
      int[] me = new int[2], rg = new int[2];
      getLocationInWindow(me);
      ring.getLocationInWindow(rg);
      double a = Math.toRadians(-90 + 360 * progress);
      float rs = Math.min(ring.getWidth(), ring.getHeight()), rr = rs * .4475f;
      dotX = rg[0] - me[0] + ring.getWidth() / 2f + (float) Math.cos(a) * rr;
      dotY = rg[1] - me[1] + ring.getHeight() / 2f + (float) Math.sin(a) * rr;
    }
    float dx = dotX - x, dy = dotY - (gy() - bw * 1.7f), len = Math.max(1, (float) Math.hypot(dx, dy));
    // now and then it looks at the digits instead of the dot
    boolean glanceDown = ((int) (t / 3.1f)) % 4 == 3;
    float lx = glanceDown ? 0 : dx / len, ly = glanceDown ? .6f : dy / len;
    if (sleepy) {
      lx = 0;
      ly = 0;
    }
    lookX = ease(lookX, lx, dt, 5);
    lookY = ease(lookY, ly, dt, 5);
  }

  private float gy() {
    float sh = getHeight() - extra;
    return extra + TimerScene.groundY(sh) + sh * .1f;
  }

  @Override
  protected void onDraw(Canvas c) {
    int w = getWidth(), h = getHeight();
    size = h - extra;
    if (w <= 0 || size <= 0) return;
    bw = getResources().getDisplayMetrics().density * 16.7f;
    if (x == 0 && tx == 0) {
      x = tx = w * .5f;
    }
    long now = SystemClock.uptimeMillis();
    float dt = Math.min(.05f, Math.max(0, (now - last) / 1000f));
    last = now;
    if (motion) step(dt, now);
    float B = bw;
    float feetX = x, feetY = gy() + y;
    float lean = Math.max(-8, Math.min(8, vx / size * 14)) + (float) Math.sin(t * 1.3) * 1.2f * (1 - droop);
    float breathe = (float) (.5 + .5 * Math.sin(t * 2 * Math.PI / Math.max(.8, breath)));
    float rise = B * (.03f + .03f * (1 - droop)) * breathe;
    float stretch = Math.max(0, -vy) / (size * 5f);
    float sx = 1 + sq * .14f - stretch * .5f, sy = 1 - sq * .16f + stretch;
    float tiltTop = (float) Math.sin(t * 1.1) * 2.5f * (1 - droop) - droop * 9;
    // soft shadow stays on the ground while the buddy hops
    float lift = Math.min(1, -y / (size * .35f));
    fill.setColor(0x33000000);
    box.set(feetX - B * .6f * (1 - .35f * lift), feetY - y - B * .07f, feetX + B * .6f * (1 - .35f * lift), feetY - y + B * .09f);
    c.drawOval(box, fill);

    float hb = B * .58f, ht = B * .74f, sp = B * .04f;
    float midY = -hb - sp - hb / 2 - gap[0] - rise * .5f;
    float topY = -hb - sp - hb - sp - ht / 2 - gap[1] - rise;
    c.save();
    c.translate(feetX, feetY);
    c.rotate(lean);
    c.scale(sx, sy);
    pill(c, 0, -hb / 2, B, hb, 0, GREEN_LOW);
    pill(c, 0, midY, B, hb, rot[0] - tiltTop * .3f, GREEN_MID);
    // the face is part of the top piece and moves with it
    c.save();
    c.translate(0, topY);
    c.rotate(tiltTop + rot[1]);
    pill(c, 0, 0, B, ht, 0, GREEN);
    c.translate(0, -ht * .02f);
    face(c, B, now);
    c.restore();
    c.translate(0, topY);
    sparkles(c, B);
    zeds(c, B);
    c.restore();
    // area that reacts to taps
    tapX0 = feetX - B * .8f;
    tapX1 = feetX + B * .8f;
    tapY0 = feetY - B * 2.4f;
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
    float ex = B * .21f, ey = -B * .05f;
    float lookDx = lookX * B * .045f, lookDy = lookY * B * .03f;
    line.setColor(INK);
    line.setStrokeWidth(B * .06f);
    boolean blink = now < blinkUntil;
    // open eyes (a small vertical dash) fade into closed or happy arcs
    float dotAlpha = Math.max(0, dot);
    if (dotAlpha > .02f) {
      line.setAlpha((int) (255 * dotAlpha));
      float len = B * .08f * (blink ? .15f : 1) * (1 - .35f * speak * 0);
      for (int s = -1; s <= 1; s += 2) {
        float px = s * ex + lookDx, py = ey + lookDy;
        c.drawLine(px, py - len / 2, px, py + len / 2, line);
      }
    }
    float arcAlpha = 1 - dotAlpha;
    if (arcAlpha > .02f) {
      line.setAlpha((int) (255 * arcAlpha));
      line.setStrokeWidth(B * .065f);
      float depth = arc * B * .055f;
      for (int s = -1; s <= 1; s += 2) {
        float px = s * ex + lookDx * .4f, py = ey + B * .02f;
        path.reset();
        path.moveTo(px - B * .075f, py);
        path.quadTo(px, py + depth * 2, px + B * .075f, py);
        c.drawPath(path, line);
      }
    }
    line.setAlpha(255);
    // mouth: a smile that can open as it talks
    float mouthY = B * .1f, mw = B * (.13f + .04f * smile);
    float talk = speak * (.35f + .65f * (.5f + .5f * (float) Math.sin(t * 15 + Math.sin(t * 3.7) * 2)));
    float upper = B * (.03f + .09f * smile), od = B * (.14f * open + .17f * talk);
    line.setStrokeWidth(B * .05f);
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
