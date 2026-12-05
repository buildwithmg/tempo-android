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
  private static final int GREEN = 0xff4fae5c, INK = 0xff1b1f1a;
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
  private float pendingHeight, windup, squashV;
  private final int[] buddyLocation = new int[2], ringLocation = new int[2];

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
    pendingHeight = Math.max(pendingHeight, height);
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
    float tOpen = cheer || mood == Mascot.Mood.HAPPY ? 1 : 0;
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
        activity = 0; // no dumbbells any more, it just strolls
        nextActivity = now + 6000 + random.nextInt(5000);
      }
      if (!cheer) tx = activity == 1 ? TimerScene.dumbX(w) - w * .15f : left + random.nextFloat() * (right - left);
      nextWander = now + (cheer ? 1300 + random.nextInt(1200) : 2600 + random.nextInt(2800));
    }
    float k = cheer ? 16 : 9;
    vx += (k * (tx - x) - 2 * (float) Math.sqrt(k) * vx * (cheer ? .8f : 1)) * dt;
    x += vx * dt;
    boolean lifting = activity == 1 && !cheer && !sleepy && !rest && !proud
        && Math.abs(x - tx) < w * .05f;
    if (!airborne && pendingHeight == 0) {
      if (lifting && now >= nextRep) {
        squashV += 5;
        gapV[0] += bw * 1.8f;
        gapV[1] += bw * 2.6f;
        nextRep = now + 750;
      } else if (!lifting && now >= nextHop && hopEnergy > .12f) {
        jump(.045f + .22f * hopEnergy * hopEnergy);
        nextHop = now + (long) ((2200 - 1700 * hopEnergy) * (.7f + random.nextFloat() * .6f));
      }
    }
    // Short physics steps keep the spring timing consistent even on slower frames.
    int steps = Math.max(1, (int) Math.ceil(dt * 120));
    float h = dt / steps, gravity = 6 * H;
    for (int n = 0; n < steps; n++) {
      float squashTarget = 0;
      if (airborne) {
        y += (vy + gravity * h * .5f) * h;
        vy += gravity * h;
        if (y >= 0) {
          squashV += 7 * Math.min(1, vy / (1.6f * H));
          y = vy = 0;
          airborne = false;
        }
      } else if (pendingHeight > 0) {
        squashTarget = .85f;
        windup += h;
        if (windup >= .12f) {
          // Reserve space for the stretched stack and its highest mood decoration.
          float height = Math.min(pendingHeight * H, Math.max(0, gy() - 4.6f * bw));
          vy = -(float) Math.sqrt(2 * gravity * height);
          airborne = height > 0;
          pendingHeight = windup = 0;
        }
      }
      if (airborne) squashTarget = -.42f * Math.min(1, Math.abs(vy) / H);
      squashV += (290 * (squashTarget - sq) - 20 * squashV) * h;
      sq += squashV * h;
      float air = Math.min(1, -y / (.17f * H));
      for (int i = 0; i < 2; i++) {
        // Each gap is relative to the piece below. The head follows a little later.
        float target = bw * air * (i == 0 ? .42f : .38f);
        float stiffness = i == 0 ? 230 : 185;
        gapV[i] += (stiffness * (target - gap[i]) - 14 * gapV[i]) * h;
        gap[i] += gapV[i] * h;
        float turn = Math.max(-1, Math.min(1, vx / H));
        float tilt = (turn + air * .5f) * (i == 0 ? -5 : 5);
        rotV[i] += (120 * (tilt - rot[i]) - 13 * rotV[i]) * h;
        rot[i] += rotV[i] * h;
      }
    }
    // blinking and glancing at the progress dot
    if (now >= nextBlink) {
      blinkUntil = now + 130;
      nextBlink = now + 1800 + random.nextInt(3400);
    }
    float dotX = x, dotY = -H * 1.5f;
    if (ring != null && ring.getWidth() > 0) {
      int[] me = buddyLocation, rg = ringLocation;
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
    return extra + TimerScene.groundY(sh) + TimerScene.footOff(sh);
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
    float sx = 1 + sq * .12f, sy = 1 / sx;
    float tiltTop = (float) Math.sin(t * 1.1) * 2.5f * (1 - droop) - droop * 9;
    // soft shadow stays on the ground while the buddy hops
    float lift = Math.min(1, -y / (size * .35f));
    fill.setColor(0x33000000);
    box.set(feetX - B * .6f * (1 - .35f * lift), feetY - y - B * .07f, feetX + B * .6f * (1 - .35f * lift), feetY - y + B * .09f);
    c.drawOval(box, fill);

    // happy.json uses three 271-by-163 capsules, with resting centre spacings of 89 and 105.
    float pieceH = B * (163f / 271), bottomY = -pieceH / 2;
    float midY = bottomY - B * (89f / 271) - gap[0] - rise * .5f;
    float topY = midY - B * (105f / 271) - gap[1] - rise * .5f;
    c.save();
    c.translate(feetX, feetY);
    c.rotate(lean);
    c.scale(sx, sy);
    pill(c, 0, bottomY, B, pieceH, 0, GREEN);
    pill(c, 0, midY, B, pieceH, rot[0] - tiltTop * .3f, GREEN);
    // the face is part of the top piece and moves with it
    c.save();
    c.translate(0, topY);
    c.rotate(tiltTop + rot[1]);
    pill(c, 0, 0, B, pieceH, 0, GREEN);
    face(c, B, now);
    c.restore();
    c.translate(0, topY);
    sparkles(c, B);
    zeds(c, B);
    c.restore();
    // area that reacts to taps
    tapX0 = feetX - B * .8f;
    tapX1 = feetX + B * .8f;
    tapY0 = feetY + (topY - pieceH * .65f) * sy;
    tapY1 = feetY;
    if (motion) postInvalidateOnAnimation();
  }

  private void pill(Canvas c, float px, float py, float w, float h, float deg, int color) {
    c.save();
    c.translate(px, py);
    c.rotate(deg);
    fill.setColor(color);
    box.set(-w / 2, -h / 2, w / 2, h / 2);
    c.drawRoundRect(box, .883321f * h / 2, h / 2, fill);
    c.restore();
  }

  private void face(Canvas c, float B, long now) {
    // Use the face layer's own units. Centre its expression within the moving head.
    float scale = B * .361266f / 271;
    c.save();
    c.scale(scale, scale);
    c.translate(-164, -80);
    float blink = now < blinkUntil
        ? (float) Math.sin(Math.PI * (blinkUntil - now) / 130) : 0;
    line.setColor(INK);
    for (int side = -1; side <= 1; side += 2) {
      float ex = 171.5f + side * 78.5f + 16 * lookX * dot;
      float ey = 25 + 12 * lookY * dot;
      if (dot > .01f) {
        fill.setColor(INK);
        fill.setAlpha(Math.round(255 * dot));
        float halfH = 26 - 22 * blink;
        box.set(ex - 15, ey - halfH, ex + 15, ey + halfH);
        c.drawRoundRect(box, 15, 15, fill);
      }
      if (dot < .99f) {
        line.setAlpha(Math.round(255 * (1 - dot)));
        line.setStrokeWidth(21);
        float edge = ey - arc * 17, center = ey + arc * 18;
        path.rewind();
        path.moveTo(ex - 49, edge);
        path.cubicTo(ex - 49, edge + 19 * arc, ex - 27, center, ex, center);
        path.cubicTo(ex + 27, center, ex + 49, edge + 19 * arc, ex + 49, edge);
        c.drawPath(path, line);
      }
    }
    float syllable = .55f + .45f * (float) Math.sin(t * 15 + Math.sin(t * 3.7) * 2);
    float opening = Math.min(1, open * (1 - speak) + speak * (.25f + .75f * syllable));
    float halfW = (154 - 94 * droop) * (1 - opening) + 105 * opening;
    float lip = 71 + 9 * opening + 13 * droop;
    float curve = (12 + 78 * smile) * (1 - opening);
    float depth = opening * (85 + 20 * joy);
    float left = 164 - halfW, right = 164 + halfW;
    float c1x = 164 - halfW * .63f, c2x = 164 + halfW * .25f;
    float c1y = lip + curve * .76f, c2y = lip + curve * 1.78f;
    path.rewind();
    path.moveTo(left, lip);
    path.cubicTo(c1x, c1y, c2x, c2y, right, lip);
    if (opening > 0) {
      // The lower lip starts on the smile itself, then unfurls as the mouth opens.
      path.cubicTo(c2x + (right - c2x) * opening, c2y + depth * 1.33f,
          c1x + (left - c1x) * opening, c1y + depth * 1.33f, left, lip);
      path.close();
      fill.setColor(INK);
      c.drawPath(path, fill);
    }
    line.setAlpha(255);
    line.setStrokeWidth(20 - 4 * opening);
    c.drawPath(path, line);
    c.restore();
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
