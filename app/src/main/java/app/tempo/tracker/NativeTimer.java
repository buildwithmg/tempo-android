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
  TextView digits, subtitle;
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
    int[] d = {work, focus ? 1 : 3, focus ? 300 : 30};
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

  void setup(JSONObject item, String plan) {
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
            "work",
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
    screen();
  }

  void screen() {
    JSONObject t = timer();
    if (t == null) return;
    a.handler.removeCallbacks(tick);
    a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    a.getWindow().getDecorView().setSystemUiVisibility(5894 | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    String phase = t.optString("phase");
    boolean count = phase.equals("count") || overtime(t);
    drawn = count ? "input" : phase;
    a.stage = new FrameLayout(a);
    screen = a.column();
    screen.setGravity(Gravity.CENTER);
    a.pad(screen, 24, 18);
    ScrollView viewport = new ScrollView(a);
    viewport.setFillViewport(true);
    viewport.addView(screen);
    a.stage.addView(viewport);
    a.setContentView(a.stage);
    JSONObject item = a.data.find(t.optString("id"));
    subtitle =
        a.label(
            screen, "SET " + t.optInt("set") + " OF " + t.optInt("total"), 15, MainActivity.GREEN);
    subtitle.setGravity(Gravity.CENTER);
    a.label(screen, phase.equals("rest") ? "Rest" : item.optString("name"), 30, MainActivity.TEXT)
        .setGravity(Gravity.CENTER);
    digits = a.label(screen, "", 72, MainActivity.TEXT);
    digits.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    digits.setGravity(Gravity.CENTER);
    a.space(screen, 16);
    if (count) {
      String set = t.optString("id") + "/" + t.optLong("start") + "/" + t.optInt("set");
      String draft = set.equals(inputSet) && reps != null ? reps.getText().toString() : "";
      inputSet = set;
      reps = a.input(screen, "How many reps did you complete?", draft, true);
      a.btn(
          screen,
          "Save count",
          true,
          () -> {
            try {
              int n = a.value(reps, 0, 99999);
              complete(n);
            } catch (IllegalArgumentException e) {
              a.say(e.getMessage());
            }
          });
    } else if (phase.equals("rest")) a.btn(screen, "Skip rest", true, this::next);
    else {
      Button stop = a.action("Stop set", true, () -> stop(false));
      stop.setTextSize(22);
      screen.addView(stop, -1, a.dp(80));
      a.label(screen, "Tap anywhere to finish", 15, MainActivity.MUTED).setGravity(Gravity.CENTER);
      screen.setOnClickListener(v -> stop(false));
    }
    a.space(screen, 8);
    a.btn(screen, "End session", false, this::askEnd);
    screen.setFocusableInTouchMode(true);
    screen.requestFocus();
    sensor();
    tick.run();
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
          boolean rest = phase.equals("rest");
          float ratio = duration == 0 ? 1 : Math.min(1, (float) elapsed / duration);
          screen.setBackgroundColor(
              Color.HSVToColor(
                  new float[] {rest ? 200 : 128 - 50 * ratio, .10f + .12f * ratio, .97f - .03f * ratio}));
          String display = clock(left);
          if (phase.equals("count"))
            display =
                t.has("restAt") && t.optInt("set") < t.optInt("total")
                    ? "Rest "
                        + clock(
                            Math.max(
                                0,
                                t.optInt("rest")
                                    - (System.currentTimeMillis() - t.optLong("restAt")) / 1000))
                    : "Reps";
          else if (overtime(t)) display = "+" + clock(elapsed - duration);
          if (!display.contentEquals(digits.getText())) digits.setText(display);
          a.handler.postDelayed(this, 250);
        }
      };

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
        a.tools.advance(t.isNull("planId") ? null : t.optString("planId"));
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
    a.confirm(
        "End session?",
        "Completed sets stay in your history.",
        "End session",
        () -> {
          a.data.state.remove("timer");
          a.data.save();
          a.render();
          a.openReminder();
        });
  }
}
