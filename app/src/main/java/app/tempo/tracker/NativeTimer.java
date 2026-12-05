package app.tempo.tracker;

import static app.tempo.tracker.TempoData.*;

import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import org.json.*;

final class NativeTimer {
  final MainActivity a;
  LinearLayout screen;
  TextView subtitle;
  EditText reps;
  String drawn = "", inputSet = "";
  long armedAt;
  boolean armed;
  long lastTick = -1;

  NativeTimer(MainActivity a) {
    this.a = a;
  }

  JSONObject timer() {
    return a.data.state == null ? null : a.data.state.optJSONObject("timer");
  }

  boolean running() {
    return timer() != null;
  }

  /** Saved timer settings per activity: work seconds, sets and rest seconds. */
  int[] prefs(JSONObject item) {
    boolean focus = item.optString("id").equals("focus");
    JSONObject all = a.data.state.optJSONObject("timerPrefs");
    JSONObject p = all == null ? null : all.optJSONObject(item.optString("id"));
    int work =
        focus ? 1500 : item.optString("mode").equals("reps") ? 45 : item.optInt("goal", 60);
    int[] d = {work, focus ? 1 : item.optInt("sets", 3), focus ? 300 : item.optInt("rest", 30)};
    if (p == null) return d;
    return new int[] {p.optInt("work", d[0]), p.optInt("sets", d[1]), p.optInt("rest", d[2])};
  }

  /** Adds the timer fields to a form and returns a saver for them. */
  Runnable timerFields(LinearLayout f, JSONObject item) {
    boolean focus = item.optString("id").equals("focus");
    int[] p = prefs(item);
    int scale = focus ? 60 : 1;
    EditText duration =
        a.input(
            f,
            focus ? "Work interval (minutes)" : "Set duration (seconds)",
            "" + p[0] / scale,
            true);
    EditText sets = a.input(f, "Number of sets", "" + p[1], true),
        rest = a.input(f, focus ? "Break (minutes)" : "Rest between sets (seconds)", "" + p[2] / scale, true);
    return () -> {
      int seconds = a.value(duration, 1, focus ? 240 : 86400) * scale,
          total = a.value(sets, 1, 100),
          pause = a.value(rest, 0, focus ? 240 : 3600) * scale;
      JSONObject all = a.data.state.optJSONObject("timerPrefs");
      if (all == null) put(a.data.state, "timerPrefs", all = new JSONObject());
      put(all, item.optString("id"), obj("work", seconds, "sets", total, "rest", pause));
    };
  }

  void configure(JSONObject item, String plan) {
    LinearLayout f = a.column();
    Runnable save = timerFields(f, item);
    a.form(
        item.optString("name"),
        f,
        "Save & start",
        () -> {
          save.run();
          a.data.save();
          setup(item, plan);
          return true;
        });
  }

  /** Count-up time tracking with no countdown pressure. */
  void track(JSONObject item, String plan) {
    lastLine = null;
    JSONObject run = a.data.state.optJSONObject("planRun");
    put(
        a.data.state,
        "timer",
        obj(
            "id", item.optString("id"),
            "day", plan != null && run != null ? run.optString("day") : a.page.equals("Timers") ? today() : a.day,
            "planId", plan,
            "phase", "ready", "then", "track", "readyFor", readyFor(item),
            "start", System.currentTimeMillis(), "away", 0));
    a.data.save();
    a.closeSheet();
    askNotifications();
    screen();
  }

  /** Seconds to get into position: 10 for exercises, 5 for everything else. */
  static int readyFor(JSONObject item) {
    return "fitness".equals(item.optString("cat")) ? 10 : 5;
  }

  /** Ends the get-ready countdown and starts the real timer from the planned moment. */
  void begin() {
    JSONObject t = timer();
    if (t == null || !"ready".equals(t.optString("phase"))) return;
    long at = Math.min(System.currentTimeMillis(), t.optLong("start") + 1000L * t.optInt("readyFor"));
    boolean track = "track".equals(t.optString("then"));
    put(t, "phase", track ? "track" : "work");
    put(t, "start", at);
    if (track) put(t, "away", 0);
    t.remove("then");
    t.remove("readyFor");
    a.data.save();
    a.fx(Sound.Fx.GO);
    lastTick = -1;
    // Say "go", and skip the first regular line so it doesn't talk over it.
    lastLine = track ? "Love this! This time is all yours." : "Let's go! Strong start, find your rhythm!";
    String go = track ? "Let's begin! I'll keep count for you!" : "Go! Let's do this!";
    screen();
    cheer.setText(NativeScreen.comic(go));
    buddy.react();
    buddy.talk(1300);
    a.voice.say(go);
  }

  void askNotifications() {
    if (android.os.Build.VERSION.SDK_INT >= 33
        && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED
        && !a.getPreferences(0).getBoolean("askedTimerNotifications", false)) {
      a.getPreferences(0).edit().putBoolean("askedTimerNotifications", true).apply();
      a.requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 2);
    }
  }

  void pause(boolean on) {
    JSONObject t = timer();
    if (t == null) return;
    long now = System.currentTimeMillis();
    if (on && !t.has("pausedAt")) put(t, "pausedAt", now);
    else if (!on && t.has("pausedAt")) {
      put(t, "away", t.optLong("away") + now - t.optLong("pausedAt"));
      t.remove("pausedAt");
    }
    a.data.save();
    screen();
  }

  void saveTracked() {
    JSONObject t = timer();
    if (t == null) return;
    JSONObject item = a.data.find(t.optString("id"));
    int minutes = LiveTimer.minutes(LiveTimer.tracked(t, System.currentTimeMillis()));
    a.data.state.remove("timer");
    if (minutes > 0) {
      a.saveEntry(item, minutes, t.optString("day"));
      if (minutes >= item.optInt("goal", 1)) ActivityTools.advance(a.data, t.optString("planId", null));
    }
    a.data.save();
    a.render();
    if (minutes > 0) a.celebrate(item);
    else a.say("Under 30 seconds, so nothing was saved");
  }

  void setup(JSONObject item, String plan) {
    lastLine = null;
    int[] p = prefs(item);
    put(
        a.data.state,
        "timer",
        obj(
            "id",
            item.optString("id"),
            "day",
            plan == null
                ? (a.page.equals("Timers") ? today() : a.day)
                : a.data.state.optJSONObject("planRun").optString("day"),
            "planId",
            plan,
            "phase",
            "ready",
            "then",
            "work",
            "readyFor",
            readyFor(item),
            "start",
            System.currentTimeMillis(),
            "set",
            1,
            "total",
            p[1],
            "duration",
            p[0],
            "rest",
            p[2]));
    a.data.save();
    a.closeSheet();
    askNotifications();
    screen();
  }

  TimerRing ring;
  LiveBuddy buddy;
  TimerScene scene;
  TextView cheer;
  Mascot.Mood mood;

  static final float[] STOPS = {0, .5f, .8f, 1};
  static final int[] WORK_BG = {0xffdcf2cf, 0xfffff0c2, 0xffffdcbc, 0xffffc8c2},
      WORK_RING = {0xff3f9a4e, 0xffd09400, 0xffe5742b, 0xffd94b46},
      REST_BG = {0xffd5e7fa, 0xffd8ecf5, 0xffdcf0ea, 0xffe0f3dc},
      REST_RING = {0xff3a78d0, 0xff3a8fc0, 0xff3a9f9a, 0xff3f9a4e},
      TRACK_BG = {0xffe2eff9, 0xffe4f3ec, 0xffeef4dc, 0xffe0f1d4},
      TRACK_RING = {0xff3a78d0, 0xff3a9f9a, 0xff6a9f3a, 0xff3f9a4e};

  static int along(int[] colors, float r) {
    r = Math.max(0, Math.min(1, r));
    for (int i = 1; i < STOPS.length; i++)
      if (r <= STOPS[i])
        return NativeScreen.blend(
            colors[i - 1], colors[i], (r - STOPS[i - 1]) / (STOPS[i] - STOPS[i - 1]));
    return colors[colors.length - 1];
  }

  Button big(String title, boolean primary, Runnable click) {
    Button b = a.action(title, primary, click);
    b.setTextSize(primary ? 20 : 17);
    b.setTextColor(primary ? 0xffffffff : MainActivity.TEXT);
    b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    b.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(primary ? 0x33ffffff : 0x221e211c),
            a.surface(primary ? MainActivity.INK : 0x8cffffff, 34),
            null));
    return b;
  }

  View stat(String label, String value) {
    LinearLayout c = a.column();
    c.setGravity(Gravity.CENTER);
    c.setPadding(a.dp(8), a.dp(6), a.dp(8), a.dp(6));
    c.setBackground(a.surface(0x8cffffff, 18));
    TextView l = a.text(label, 11, MainActivity.MUTED, true);
    l.setLetterSpacing(.12f);
    l.setGravity(Gravity.CENTER);
    TextView v = a.text(value, 16, MainActivity.TEXT, true);
    v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    v.setSingleLine();
    v.setEllipsize(android.text.TextUtils.TruncateAt.END);
    v.setGravity(Gravity.CENTER);
    c.addView(l);
    c.addView(v);
    c.setContentDescription(label + " " + value);
    return c;
  }

  void screen() {
    JSONObject t = timer();
    if (t == null) return;
    a.sound.setTimer(!t.has("pausedAt"));
    a.handler.removeCallbacks(tick);
    a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    a.getWindow().getDecorView().setSystemUiVisibility(5894 | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    String phase = t.optString("phase");
    boolean tracking = phase.equals("track"), paused = t.has("pausedAt"),
        ready = phase.equals("ready");
    boolean count = !tracking && (phase.equals("count") || overtime(t)), rest = phase.equals("rest");
    drawn = count ? "input" : phase;
    JSONObject item = a.data.find(t.optString("id"));
    String unit = item.optString("unit");
    int set = t.optInt("set"), total = t.optInt("total");
    boolean motion =
        a.data.state.optBoolean("motion", true)
            && android.provider.Settings.Global.getFloat(
                    a.getContentResolver(), "animator_duration_scale", 1)
                > 0;

    a.stage = new FrameLayout(a);
    screen = a.column();
    screen.setPadding(a.dp(20), a.dp(26), a.dp(20), a.dp(20));
    screen.setBackgroundColor(tracking ? TRACK_BG[0] : rest ? REST_BG[0] : WORK_BG[0]);
    LiveTimer.post(a, a.data);
    a.stage.addView(screen, -1, -1);
    a.setContentView(a.stage);
    a.cutout();
    // Keep the header clear of a camera notch now that the screen draws underneath it.
    screen.setOnApplyWindowInsetsListener(
        (v, ins) -> {
          int cut = 0;
          if (android.os.Build.VERSION.SDK_INT >= 28 && ins.getDisplayCutout() != null)
            cut = ins.getDisplayCutout().getSafeInsetTop();
          v.setPadding(a.dp(20), Math.max(a.dp(26), cut + a.dp(12)), a.dp(20), a.dp(20));
          return ins;
        });
    screen.requestApplyInsets();

    // Header: phase label, big name, close
    LinearLayout top = a.row(screen);
    LinearLayout titles = a.column();
    a.flex(top, titles);
    subtitle =
        a.text(
            (ready
                    ? "GET READY · " + ("track".equals(t.optString("then")) ? "TIME TRACKING" : "SET 1 OF " + total)
                    : tracking
                    ? (paused ? "PAUSED" : "TRACKING TIME") + " · NO PRESSURE"
                    : rest ? "REST · NEXT SET " + Math.min(total, set + 1) : "SET " + set + " OF " + total)
                + (t.isNull("planId") ? "" : " · ROUTINE"),
            13,
            MainActivity.INK,
            true);
    subtitle.setLetterSpacing(.12f);
    titles.addView(subtitle);
    JSONArray moves = item.optJSONArray("moves");
    String move =
        moves == null || moves.length() == 0
            ? null
            : moves.optString((Math.min(total, rest ? set + 1 : set) - 1 + moves.length()) % moves.length());
    if (move != null && rest) subtitle.setText(subtitle.getText() + " · " + move.toUpperCase(Locale.getDefault()));
    TextView name =
        a.text(
            rest ? "Breathe & rest" : move != null && !tracking ? move : item.optString("name"),
            34,
            MainActivity.TEXT,
            true);
    name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    name.setLetterSpacing(-.02f);
    name.setSingleLine();
    name.setEllipsize(android.text.TextUtils.TruncateAt.END);
    titles.addView(name);
    Button close = big("✕", false, this::askEnd);
    close.setTextSize(18);
    close.setContentDescription("End session");
    a.pad(close, 0, 0);
    close.setMinWidth(0);
    close.setMinimumWidth(0);
    top.addView(close, a.dp(52), a.dp(52));
    a.space(screen, 14);

    // Set progress segments (time tracking shows when it started instead)
    LinearLayout segs = a.row(screen);
    if (ready) {
      TextView soon = a.text("Get into position. Tap the dial to start now.", 15, MainActivity.MUTED, false);
      segs.addView(soon);
    } else if (tracking) {
      TextView since =
          a.text(
              "Started at "
                  + android.text.format.DateFormat.getTimeFormat(a)
                      .format(new java.util.Date(t.optLong("start"))),
              15,
              MainActivity.MUTED,
              false);
      segs.addView(since);
    }
    for (int i = 1; i <= (tracking || ready ? 0 : total); i++) {
      View seg = new View(a);
      seg.setBackground(
          a.surface(i < set || (i == set && count) ? 0xd91e211c : i == set ? 0x731e211c : 0x261e211c, 4));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(8), 1);
      if (i > 1) lp.setMarginStart(a.dp(6));
      segs.addView(seg, lp);
    }

    // The dial keeps its full size at the top; the buddy's little garden sits underneath it.
    int shown = a.getResources().getDisplayMetrics().widthPixels - a.dp(40);
    int ringBox = Math.min(shown, (int) (a.getResources().getDisplayMetrics().heightPixels * .47f));
    FrameLayout area = new FrameLayout(a);
    LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, ringBox);
    ap.topMargin = a.dp(12);
    area.setClipChildren(false);
    area.setClipToPadding(false);
    screen.addView(area, ap);
    ring = new TimerRing(a);
    area.addView(ring, -1, -1);
    if (phase.equals("work") && !count) ring.setOnClickListener(v -> stop(false));
    if (tracking) ring.setOnClickListener(v -> pause(!paused));
    if (ready) ring.setOnClickListener(v -> begin());

    // One buddy instance is kept for the whole session, so it keeps moving through the phases.
    mood = moodFor(phase, 0, 99, false, paused, tracking, count, ready, rest);
    if (buddy == null) buddy = new LiveBuddy(a, mood, motion);
    if (buddy.getParent() instanceof ViewGroup) ((ViewGroup) buddy.getParent()).removeView(buddy);
    FrameLayout yard = new FrameLayout(a);
    LinearLayout.LayoutParams yp = new LinearLayout.LayoutParams(-1, 0, 1);
    yard.setMinimumHeight(a.dp(80));
    yp.topMargin = a.dp(6);
    yp.bottomMargin = a.dp(4);
    screen.addView(yard, yp);
    scene = new TimerScene(a);
    yard.addView(scene, -1, -1);
    // The buddy's view reaches above the card so it can hop out of it without being cut off.
    buddy.extra = a.dp(70);
    FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, -1);
    bp.topMargin = -buddy.extra;
    yard.addView(buddy, bp);
    yard.setClipChildren(false);
    screen.setClipChildren(false);
    screen.setClipToPadding(false);
    buddy.setMood(mood);
    buddy.setRing(ring);
    ring.onSet =
        (p, color) -> {
          buddy.setProgress(p);
          scene.set(p, color);
        };
    buddy.setOnBuddyTap(
        () -> {
          if (lastLine != null) a.voice.say(lastLine);
        });
    // The written pep line only appears when the voice is off.
    cheer = a.scribble("", 16, MainActivity.TEXT);
    cheer.setMaxLines(2);
    cheer.setGravity(Gravity.CENTER);
    if (!a.voice.speaks()) screen.addView(cheer, new LinearLayout.LayoutParams(-1, -2));
    a.space(screen, 4);

    // Stats
    LinearLayout stats = a.row(screen);
    String today = t.optString("day", today());
    int done = 0;
    for (JSONObject log : a.data.logs(today, offset(today, 1), item.optString("id")))
      done += log.optInt("v");
    int week = 0;
    for (JSONObject log : a.data.logs(offset(today, -6), offset(today, 1), item.optString("id")))
      week += log.optInt("v");
    View[] chips = {
      stat("GOAL", item.optInt("goal", 1) + " " + unit),
      stat("TODAY", done + " " + unit),
      tracking
          ? stat("7 DAYS", week >= 60 && unit.equals("min") ? week / 60 + " h " + week % 60 + " m" : week + " " + unit)
          : rest
          ? stat("NEXT", "Set " + Math.min(total, set + 1))
          : stat("REST", t.optInt("rest") >= 60 ? t.optInt("rest") / 60 + " min" : t.optInt("rest") + " s")
    };
    for (int i = 0; i < chips.length; i++) {
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
      if (i > 0) lp.setMarginStart(a.dp(8));
      stats.addView(chips[i], lp);
    }
    a.space(screen, 10);

    // Controls fixed at the bottom
    if (ready) {
      screen.addView(big("Start now", true, this::begin), -1, a.dp(58));
    } else if (tracking) {
      LinearLayout row = a.row(screen);
      row.addView(
          big(paused ? "Resume" : "Pause", false, () -> pause(!paused)),
          new LinearLayout.LayoutParams(0, a.dp(58), 1));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(58), 2);
      lp.setMarginStart(a.dp(10));
      row.addView(big("Stop & save", true, this::saveTracked), lp);
    } else if (count) {
      String key = t.optString("id") + "/" + t.optLong("start") + "/" + set;
      String draft =
          key.equals(inputSet) && reps != null && reps.getText().length() > 0
              ? reps.getText().toString()
              : "" + item.optInt("goal", 1);
      inputSet = key;
      LinearLayout stepper = a.row(screen);
      Button minus = big("−", false, () -> nudge(-1));
      Button plus = big("+", false, () -> nudge(1));
      minus.setTextSize(28);
      plus.setTextSize(28);
      reps = new EditText(a);
      reps.setText(draft);
      reps.setSelectAllOnFocus(true);
      reps.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
      reps.setGravity(Gravity.CENTER);
      reps.setTextSize(32);
      reps.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
      reps.setTextColor(MainActivity.TEXT);
      reps.setBackground(a.surface(0xccffffff, 34));
      reps.setContentDescription("Reps completed");
      stepper.addView(minus, new LinearLayout.LayoutParams(a.dp(72), a.dp(58)));
      LinearLayout.LayoutParams mid = new LinearLayout.LayoutParams(0, a.dp(58), 1);
      mid.setMargins(a.dp(10), 0, a.dp(10), 0);
      stepper.addView(reps, mid);
      stepper.addView(plus, new LinearLayout.LayoutParams(a.dp(72), a.dp(58)));
      a.space(screen, 10);
      screen.addView(
          big(
              "Save " + unit,
              true,
              () -> {
                try {
                  complete(a.value(reps, 0, 99999));
                } catch (IllegalArgumentException e) {
                  a.say(e.getMessage());
                }
              }),
          -1,
          a.dp(58));
    } else if (rest) {
      LinearLayout row = a.row(screen);
      row.addView(
          big(
              "+15 s",
              false,
              () -> {
                put(t, "rest", t.optInt("rest") + 15);
                a.data.save();
              }),
          new LinearLayout.LayoutParams(0, a.dp(58), 1));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(58), 2);
      lp.setMarginStart(a.dp(10));
      row.addView(big("Skip rest", true, this::next), lp);
    } else {
      screen.addView(big("Finish set", true, () -> stop(false)), -1, a.dp(58));
    }
    screen.setFocusableInTouchMode(true);
    screen.requestFocus();
    sensor();
    tick.run();
  }

  void nudge(int d) {
    int n;
    try {
      n = Integer.parseInt(reps.getText().toString());
    } catch (NumberFormatException e) {
      n = 0;
    }
    reps.setText("" + Math.max(0, n + d));
  }

  String lastLine;

  /** Shows the line, and has the buddy say it out loud when it is new. */
  void speak(String line) {
    cheer.setText(NativeScreen.comic(line));
    if (line.equals(lastLine)) return;
    lastLine = line;
    buddy.talk(Math.max(1200, line.length() * 70));
    a.voice.say(line);
  }

  String pep(String phase, float ratio, long leftSec, boolean over) {
    if (phase.equals("track")) {
      if (leftSec < 0) return "Taking a little break. Jump back in when you're ready!";
      if (ratio >= 1) return "Yes! Goal reached! Stay as long as you like!";
      long minute = leftSec / 60;
      String[] calm = {
        "Love this! This time is all yours.",
        "You're in the zone! I'm keeping count.",
        "Stay with it! I'll remember every minute.",
        "Every minute here is a win!"
      };
      return calm[(int) (minute / 5 % calm.length)];
    }
    if (phase.equals("count")) return "Woohoo! Nice set! How many did you do?";
    if (over) return "Bonus time! Every extra rep counts!";
    if (phase.equals("rest"))
      return leftSec <= 5 ? "Get ready! Here we go again!" : "Great work! Shake it out and breathe deep.";
    if (leftSec <= 10) return "Final seconds! Push, push, push!";
    if (ratio < .25f) return "Let's go! Strong start, find your rhythm!";
    if (ratio < .5f) return "Yes! Keep breathing, you've totally got this!";
    if (ratio < .75f) return "Halfway there! Stay with it, you're doing amazing!";
    return "Almost there! Don't you dare stop now!";
  }

  boolean overtime(JSONObject t) {
    return "work".equals(t.optString("phase"))
        && "reps".equals(a.data.find(t.optString("id")).optString("mode"))
        && elapsed(t) >= t.optInt("duration");
  }

  long elapsed(JSONObject t) {
    return Math.max(0, (System.currentTimeMillis() - t.optLong("start")) / 1000);
  }

  String clock(long sec) {
    return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
  }

  final Runnable tick =
      new Runnable() {
        public void run() {
          JSONObject t = timer();
          if (t == null || !a.visible) return;
          String phase = t.optString("phase");
          if (phase.equals("ready")) {
            int total = Math.max(1, t.optInt("readyFor", 5));
            long gone = System.currentTimeMillis() - t.optLong("start");
            long leftMs = total * 1000L - gone;
            if (leftMs <= 0) {
              begin();
              return;
            }
            long sec = (long) Math.ceil(leftMs / 1000.0);
            if (sec <= 3 && sec != lastTick) {
              lastTick = sec;
              if (!a.voice.speaks()) a.fx(Sound.Fx.TICK);
            }
            float ratio = Math.min(1, gone / (total * 1000f));
            screen.setBackgroundColor(NativeScreen.blend(0xfffff3c4, 0xffffe3a8, ratio));
            ring.set(ratio, "" + sec, sec == 1 ? "second" : "seconds", "get ready", 0xffd09400);
            subtitle.setTextColor(0xff8a6200);
            speak(
                sec <= 3
                    ? new String[] {"One!", "Two!", "Three!"}[(int) sec - 1]
                    : total >= 10 ? "Get ready! Starting in ten seconds!" : "Get ready! Starting in five seconds!");
            a.handler.postDelayed(this, 100);
            return;
          }
          if (phase.equals("track")) {
            JSONObject item = a.data.find(t.optString("id"));
            boolean paused = t.has("pausedAt");
            long ms = LiveTimer.tracked(t, System.currentTimeMillis());
            long goalMs = Math.max(1, item.optInt("goal", 1)) * 60000L;
            float ratio = Math.min(1, ms / (float) goalMs);
            String[] parts = TimerRing.splitUp(ms);
            String detail =
                paused
                    ? "paused · " + TimerRing.clock(ms / 1000)
                    : TimerRing.clock(ms / 1000)
                        + (ratio >= 1 ? " · goal met" : " · goal " + item.optInt("goal", 1) + " min");
            int tone = along(TRACK_RING, ratio);
            screen.setBackgroundColor(along(TRACK_BG, ratio));
            ring.set(ratio, parts[0], parts[1], detail, tone);
            subtitle.setTextColor(NativeScreen.blend(tone, MainActivity.INK, .35f));
            speak(pep(phase, ratio, paused ? -1 : ms / 1000, false));
            Mascot.Mood next =
                paused ? Mascot.Mood.SLEEPY : ratio >= 1 ? Mascot.Mood.CHEER : Mascot.Mood.HAPPY;
            if (next != mood) {
              mood = next;
              buddy.setMood(next);
            }
            a.handler.postDelayed(this, paused ? 500 : 200);
            return;
          }
          long elapsed = elapsed(t);
          int duration = t.optInt(phase.equals("rest") ? "rest" : "duration");
          long left = Math.max(0, duration - elapsed);
          if (phase.equals("rest") && left == 0) {
            a.fx(Sound.Fx.GO);
            next();
            return;
          }
          if (left > 0 && left <= 3 && left != lastTick && !phase.equals("count")) {
            lastTick = left;
            a.fx(Sound.Fx.TICK);
          }
          if (phase.equals("work") && left == 0) {
            if (!overtime(t)) {
              stop(false);
              return;
            }
            if (!drawn.equals("input")) {
              a.chime();
              screen();
              return;
            }
          }
          boolean rest = phase.equals("rest"), over = overtime(t);
          long now = System.currentTimeMillis();
          long elapsedMs = Math.max(0, now - t.optLong("start"));
          float ratio;
          int bg, tone;
          String[] parts;
          String detail;
          long leftSec;
          if (phase.equals("count")) {
            boolean between = t.has("restAt") && t.optInt("set") < t.optInt("total");
            long restLeft =
                Math.max(0, t.optInt("rest") * 1000L - (now - t.optLong("restAt", now)));
            if (between && restLeft > 0) {
              ratio = 1 - restLeft / (float) Math.max(1, t.optInt("rest") * 1000L);
              parts = TimerRing.split(restLeft);
              parts[1] = parts[1] + " rest";
              detail = "then set " + (t.optInt("set") + 1);
              bg = along(REST_BG, ratio);
              tone = along(REST_RING, ratio);
            } else {
              ratio = 1;
              parts = new String[] {"✓", "set " + t.optInt("set") + " done"};
              detail = "log your reps below";
              bg = 0xffe2f2d6;
              tone = MainActivity.GREEN;
            }
            leftSec = 0;
          } else if (over) {
            long extra = elapsedMs - duration * 1000L;
            parts = TimerRing.split(extra);
            parts[0] = "+" + parts[0];
            parts[1] = parts[1] + " over";
            ratio = 1;
            detail = "goal " + TimerRing.clock(duration);
            bg = WORK_BG[3];
            tone = WORK_RING[3];
            leftSec = 0;
          } else {
            long durMs = Math.max(1, duration * 1000L), leftMs = Math.max(0, durMs - elapsedMs);
            ratio = Math.min(1, elapsedMs / (float) durMs);
            parts = TimerRing.split(leftMs);
            leftSec = (long) Math.ceil(leftMs / 1000.0);
            detail = TimerRing.clock(leftSec) + " / " + TimerRing.clock(duration);
            bg = along(rest ? REST_BG : WORK_BG, ratio);
            tone = along(rest ? REST_RING : WORK_RING, ratio);
          }
          screen.setBackgroundColor(bg);
          ring.set(ratio, parts[0], parts[1], detail, tone);
          subtitle.setTextColor(NativeScreen.blend(tone, MainActivity.INK, .35f));
          speak(pep(phase, ratio, leftSec, over));
          Mascot.Mood next = moodFor(phase, ratio, leftSec, over, false, false, phase.equals("count"), false, rest);
          if (next != mood) {
            mood = next;
            buddy.setMood(next);
          }
          a.handler.postDelayed(this, 100);
        }
      };

  /** Picks the buddy's mood from where the timer is, so it can cheer you on. */
  Mascot.Mood moodFor(
      String phase, float ratio, long leftSec, boolean over, boolean paused, boolean tracking,
      boolean count, boolean ready, boolean rest) {
    if (paused) return Mascot.Mood.SLEEPY;
    if (ready || count || over) return Mascot.Mood.CHEER;
    if (tracking) return ratio >= 1 ? Mascot.Mood.CHEER : Mascot.Mood.HAPPY;
    if (rest) return Mascot.Mood.WAVE;
    if (leftSec <= 10) return Mascot.Mood.CHEER;
    if (ratio > .45f && ratio < .6f) return Mascot.Mood.PROUD;
    return Mascot.Mood.HAPPY;
  }

  void sensor() {
    a.sensors.unregisterListener(a);
    armed =
        a.visible
            && a.gyro != null
            && a.data.state.optBoolean("gyro")
            && "work".equals(timer().optString("phase"))
            && !"focus".equals(timer().optString("id"));
    if (armed) {
      armedAt = SystemClock.elapsedRealtime();
      a.sensors.registerListener(a, a.gyro, SensorManager.SENSOR_DELAY_GAME);
    }
  }

  void motion(SensorEvent e) {
    if (!running() || !armed || SystemClock.elapsedRealtime() - armedAt < 1800) return;
    float[] v = e.values;
    if (v[0] * v[0] + v[1] * v[1] + v[2] * v[2] > 2.25) {
      armed = false;
      stop(true);
    }
  }

  void stop(boolean pickup) {
    JSONObject t = timer();
    if (t == null || !"work".equals(t.optString("phase"))) return;
    if ("reps".equals(a.data.find(t.optString("id")).optString("mode"))) {
      put(t, "phase", "count");
      if (pickup) put(t, "restAt", System.currentTimeMillis());
      a.data.save();
      screen();
    } else complete((int) Math.min(t.optInt("duration"), elapsed(t)));
  }

  void complete(int n) {
    JSONObject t = timer(), item = a.data.find(t.optString("id"));
    boolean last = t.optInt("set") >= t.optInt("total");
    android.database.sqlite.SQLiteDatabase db = a.data.getWritableDatabase();
    db.beginTransaction();
    try {
      if (n > 0 || "reps".equals(item.optString("mode"))) a.saveEntry(item, n, t.optString("day"));
      if (last) {
        ActivityTools.advance(a.data, t.isNull("planId") ? null : t.optString("planId"));
        a.data.state.remove("timer");
      } else if (t.optInt("rest") > 0) {
        put(t, "phase", "rest");
        put(t, "start", t.optLong("restAt", System.currentTimeMillis()));
      } else nextState(t);
      a.data.save();
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    a.render();
    if (last) {
      a.celebrate(item);
      a.openReminder();
    } else a.chime();
  }

  void nextState(JSONObject t) {
    put(t, "set", t.optInt("set") + 1);
    put(t, "start", System.currentTimeMillis());
    put(t, "phase", "work");
    t.remove("restAt");
  }

  void next() {
    nextState(timer());
    a.data.save();
    screen();
  }

  void askEnd() {
    boolean tracking = timer() != null && "track".equals(timer().optString("phase"));
    a.confirm(
        tracking ? "Discard this time?" : "End session?",
        tracking
            ? "The time you tracked will not be saved. Use Stop & save to keep it."
            : "Completed sets stay in your history.",
        tracking ? "Discard" : "End session",
        () -> {
          a.data.state.remove("timer");
          a.data.save();
          a.render();
          a.openReminder();
        });
  }
}
