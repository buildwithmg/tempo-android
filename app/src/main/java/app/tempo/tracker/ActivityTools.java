package app.tempo.tracker;

import static app.tempo.tracker.NativeScreen.*;
import static app.tempo.tracker.TempoData.*;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.util.*;
import org.json.*;

final class ActivityTools {
  final MainActivity a;

  ActivityTools(MainActivity a) {
    this.a = a;
  }

  interface Index {
    void pick(int i);
  }

  void select(Spinner spinner, Index action) {
    spinner.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          public void onNothingSelected(AdapterView<?> p) {}

          public void onItemSelected(AdapterView<?> p, View v, int i, long id) {
            action.pick(i);
          }
        });
  }

  void editActivity(JSONObject existing) {
    JSONObject old =
        existing == null
            ? activity("a" + UUID.randomUUID(), "", "habit", "check", "check-in", 1)
            : existing;
    LinearLayout f = a.column();
    EditText name = a.input(f, "Activity name", old.optString("name"), false);
    List<String> cats = Arrays.asList("habit", "fitness", "reading", "health"),
        modes = Arrays.asList("check", "number", "timed", "reps", "time");
    Spinner cat =
        a.choices(
            f,
            "Category",
            Arrays.asList("Habit", "Fitness", "Reading", "Health"),
            cats.indexOf(old.optString("cat")));
    Spinner mode =
        a.choices(
            f,
            "Logging",
            Arrays.asList("Check in", "Quantity", "Timed set (countdown)", "Rep set", "Track time (count up)"),
            modes.indexOf(old.optString("mode")));
    if (existing != null) {
      mode.setEnabled(false);
      cat.setEnabled(false);
    }
    LinearLayout units = a.column();
    f.addView(units);
    EditText unit = a.input(units, "Unit (e.g. pages)", old.optString("unit"), false);
    if (existing != null) unit.setEnabled(false);
    EditText goal = a.input(f, "Daily goal", old.optString("goal"), true);
    TextView goalHint = a.text("For time tracking, the goal is in minutes.", 13, MUTED, false);
    goalHint.setPadding(a.dp(4), a.dp(6), 0, 0);
    f.addView(goalHint);
    LinearLayout habits = a.column();
    f.addView(habits);
    EditText
        identity = a.input(habits, "I want to be someone who…", old.optString("identity"), false),
        cue = a.input(habits, "After I… (your cue)", old.optString("cue"), false),
        tiny = a.input(habits, "My two-minute starting step", old.optString("tiny"), false),
        reward = a.input(habits, "A reward I look forward to", old.optString("reward"), false);
    identity.setHint("reads a little every day");
    cue.setHint("finish my morning coffee");
    tiny.setHint("Open the book and read one paragraph");
    reward.setHint("Enjoy a quiet minute by the window");
    Runnable timerSave = null;
    if (existing != null && Arrays.asList("timed", "reps").contains(old.optString("mode"))) {
      a.space(f, 8);
      a.label(f, "Timer", 18, TEXT);
      timerSave = a.timer.timerFields(f, old);
    }
    Runnable saveTimer = timerSave;
    select(cat, i -> habits.setVisibility(i == 0 ? View.VISIBLE : View.GONE));
    select(
        mode,
        i -> {
          units.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
          goalHint.setVisibility(i == 4 ? View.VISIBLE : View.GONE);
        });
    a.form(
        existing == null ? "New activity" : "Edit activity",
        f,
        "Save",
        () -> {
          String title = a.val(name);
          if (title.isEmpty()) throw new IllegalArgumentException("Give your activity a name");
          String m = modes.get(mode.getSelectedItemPosition()),
              u =
                  m.equals("number")
                      ? a.val(unit)
                      : m.equals("reps")
                      ? "reps"
                      : m.equals("timed") ? "sec" : m.equals("time") ? "min" : "check-in";
          if (u.isEmpty()) throw new IllegalArgumentException("Enter a unit");
          int g = a.value(goal, 1, 99999);
          put(old, "name", title);
          put(old, "cat", cats.get(cat.getSelectedItemPosition()));
          put(old, "mode", m);
          put(old, "unit", u);
          put(old, "goal", g);
          put(old, "identity", a.val(identity));
          put(old, "cue", a.val(cue));
          put(old, "tiny", a.val(tiny));
          put(old, "reward", a.val(reward));
          if (saveTimer != null) saveTimer.run();
          if (existing == null) {
            a.data.state.optJSONArray("items").put(old);
            a.filter = old.optString("cat");
            a.tilePage = Integer.MAX_VALUE;
          }
          a.data.checkGoal(old, today());
          a.data.save();
          a.render();
          return true;
        });
  }

  List<JSONObject> active() {
    List<JSONObject> items = a.data.items();
    items.removeIf(it -> it.optBoolean("graduated"));
    items.add(focus());
    return items;
  }

  void timers() {
    for (JSONObject it : active()) {
      String mode = it.optString("mode");
      if (!Arrays.asList("timed", "reps", "time").contains(mode)) continue;
      LinearLayout c = a.card(a.body);
      a.label(c, it.optString("name"), 20, TEXT);
      if (mode.equals("time")) {
        a.label(c, "Counts up · goal " + it.optInt("goal", 1) + " min a day", 14, MUTED);
        a.space(c, 10);
        LinearLayout actions = a.row(c);
        Button go = a.action("Start tracking", true, () -> a.timer.track(it));
        actions.addView(go, new LinearLayout.LayoutParams(0, a.dp(48), 1));
        continue;
      }
      int[] p = a.timer.prefs(it);
      a.label(
          c,
          p[1] + " × " + (it.optString("id").equals("focus") ? p[0] / 60 + " min" : p[0] + " sec")
              + " · rest " + (it.optString("id").equals("focus") ? p[2] / 60 + " min" : p[2] + " sec"),
          14,
          MUTED);
      a.space(c, 10);
      LinearLayout actions = a.row(c);
      Button start = a.action("Start", true, () -> a.timer.setup(it, null));
      Button adjust = a.action("Adjust", false, () -> a.timer.configure(it, null));
      adjust.setBackground(a.surface(BG, 24));
      actions.addView(start, new LinearLayout.LayoutParams(0, a.dp(48), 2));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, a.dp(48), 1);
      lp.setMarginStart(a.dp(10));
      actions.addView(adjust, lp);
    }
  }

  void plans() {
    Library.fresh(a.data, true);
    a.btn(a.body, "＋ Create your own routine", true, () -> editPlan(null));
    for (JSONObject p : a.data.plans()) {
      LinearLayout c = a.card(a.body);
      c.setOnClickListener(
          v -> {
            a.planId = p.optString("id");
            a.go("Plan");
          });
      a.label(c, p.optString("name"), 19, TEXT);
      a.label(
          c,
          p.optJSONArray("steps").length()
              + " exercises"
              + (p.optBoolean("daily") ? " · daily routine on Today" : ""),
          14,
          MUTED);
    }
    int days = Library.practiceDays(a.data);
    a.section("Workout library");
    a.label(
        a.body,
        "New routines unlock as your practice days add up. You have " + days + " so far.",
        15,
        MUTED);
    a.space(a.body, 12);
    for (Library.Routine r : Library.ROUTINES) {
      boolean open = days >= r.unlock;
      JSONObject have = Library.added(a.data, r);
      LinearLayout c = a.card(a.body);
      LinearLayout head = a.row(c);
      a.flex(head, a.text((open ? "" : "🔒  ") + r.name, 19, open ? TEXT : MUTED, true));
      a.label(c, r.blurb, 14, MUTED);
      StringBuilder list = new StringBuilder();
      for (Object[] step : r.steps)
        list.append(list.length() == 0 ? "" : " · ").append(step[1]).append(" ").append(step[4])
            .append(" ").append(step[3]);
      a.space(c, 6);
      a.label(c, list.toString(), 13, open ? TEXT : MUTED);
      a.space(c, 10);
      if (!open) {
        a.meter(c, days, r.unlock, GREEN);
        a.space(c, 4);
        a.label(c, "Unlocks in " + (r.unlock - days) + " more practice days", 13, MUTED);
      } else if (have != null)
        a.btn(c, "Start · added to Today", false, () -> startPlan(have, today()));
      else
        a.btn(
            c,
            "Add as daily routine",
            true,
            () -> {
              Library.add(a.data, r);
              a.say(r.name + " added to Today");
              a.render();
            });
    }
  }

  /** Starts or continues a routine from the first step not yet finished on {@code day}. */
  void startPlan(JSONObject p, String day) {
    JSONObject run = a.data.state.optJSONObject("planRun");
    String id = p.optString("id");
    JSONArray steps = p.optJSONArray("steps");
    Runnable go =
        () -> {
          Map<String, Integer> sums = new HashMap<>();
          for (JSONObject log : a.data.logs(day, offset(day, 1), null))
            sums.merge(log.optString("id"), log.optInt("v"), Integer::sum);
          int index = -1;
          for (int i = 0; i < steps.length(); i++) {
            JSONObject it = a.data.find(steps.optString(i));
            if (it == null || it.optBoolean("graduated")) continue;
            if (sums.getOrDefault(it.optString("id"), 0) < it.optInt("goal", 1)) {
              index = i;
              break;
            }
          }
          if (index < 0) {
            a.say(p.optString("name") + " is already complete");
            return;
          }
          put(a.data.state, "planRun", obj("id", id, "index", index, "day", day));
          a.data.save();
          a.planId = id;
          a.quick(a.data.find(steps.optString(index)), id);
        };
    if (run != null && !id.equals(run.optString("id")))
      a.confirm("Switch routines?", "Completed entries stay in your history.", "Switch", go);
    else go.run();
  }

  void editPlan(JSONObject old) {
    LinearLayout f = a.column();
    EditText name = a.input(f, "Plan name", old == null ? "" : old.optString("name"), false);
    List<JSONObject> items = active();
    List<String> names = new ArrayList<>();
    for (JSONObject i : items) names.add(i.optString("name"));
    List<String> ids = new ArrayList<>();
    if (old != null)
      for (int i = 0; i < old.optJSONArray("steps").length(); i++)
        ids.add(old.optJSONArray("steps").optString(i));
    CheckBox daily = new CheckBox(a);
    daily.setText("Show on Today as a daily routine");
    daily.setTextColor(TEXT);
    daily.setChecked(old == null || old.optBoolean("daily"));
    a.space(f, 8);
    f.addView(daily);
    a.fieldLabel(f, "Exercises in order");
    LinearLayout list = a.column();
    f.addView(list);
    Runnable draw =
        new Runnable() {
          public void run() {
            list.removeAllViews();
            for (int i = 0; i < ids.size(); i++) {
              int at = i;
              LinearLayout row = a.row(list);
              a.flex(
                  row,
                  a.text(
                      (i + 1) + ". " + a.data.find(ids.get(i)).optString("name"), 16, TEXT, false));
              a.btn(
                  row,
                  "Remove",
                  false,
                  () -> {
                    ids.remove(at);
                    run();
                  });
            }
          }
        };
    draw.run();
    Spinner choice = a.choices(f, "Choose an activity", names, 0);
    a.btn(
        f,
        "＋ Add step",
        false,
        () -> {
          ids.add(items.get(choice.getSelectedItemPosition()).optString("id"));
          draw.run();
        });
    a.form(
        "Activity plan",
        f,
        "Save plan",
        () -> {
          if (ids.isEmpty() || a.val(name).isEmpty())
            throw new IllegalArgumentException("Name the plan and add a step");
          JSONObject p = old == null ? obj("id", "p" + UUID.randomUUID()) : old;
          put(p, "name", a.val(name));
          put(p, "steps", new JSONArray(ids));
          put(p, "daily", daily.isChecked());
          if (old == null) a.data.state.optJSONArray("plans").put(p);
          a.data.save();
          a.render();
          return true;
        });
  }

  void plan() {
    JSONObject p = a.data.find(a.planId == null ? "" : a.planId);
    if (p == null) {
      plans();
      return;
    }
    JSONObject run = a.data.state.optJSONObject("planRun");
    boolean active = run != null && a.planId.equals(run.optString("id"));
    int index = nextTracked(p, active ? run.optInt("index") : 0);
    a.label(a.body, p.optString("name"), 28, TEXT);
    JSONArray steps = p.optJSONArray("steps");
    for (int i = 0; i < steps.length(); i++) {
      JSONObject it = a.data.find(steps.optString(i));
      LinearLayout c = a.card(a.body);
      a.label(
          c,
          (active && index > i ? "✓  " : "")
              + (i + 1)
              + ". "
              + it.optString("name")
              + (it.optBoolean("graduated") ? " · Graduated" : ""),
          18,
          TEXT);
    }
    if (index >= steps.length()) {
      if (active) {
        a.data.state.remove("planRun");
        a.data.save();
      }
      a.label(a.body, "All habits in this plan have graduated.", 16, GREEN);
      a.btn(a.body, "Edit plan", false, () -> editPlan(p));
      return;
    }
    if (active && index != run.optInt("index")) {
      put(run, "index", index);
      a.data.save();
    }
    a.btn(
        a.body,
        active
            ? "Continue · " + a.data.find(steps.optString(index)).optString("name")
            : "Start plan",
        true,
        () -> {
          Runnable start =
              () -> {
                if (!active) {
                  put(a.data.state, "planRun", obj("id", a.planId, "index", index, "day", today()));
                  a.data.save();
                  a.render();
                }
                a.quick(a.data.find(steps.optString(index)), a.planId);
              };
          if (run != null && !active)
            a.confirm(
                "Switch plans?", "Completed entries stay in your history.", "Start plan", start);
          else start.run();
        });
    if (active)
      a.btn(
          a.body,
          "End plan",
          false,
          () ->
              a.confirm(
                  "End plan?",
                  "Completed entries stay in your history.",
                  "End",
                  () -> {
                    a.data.state.remove("planRun");
                    a.data.save();
                    a.render();
                  }));
    else a.btn(a.body, "Edit plan", false, () -> editPlan(p));
    a.btn(a.body, "Set reminder", false, () -> reminder(null, a.planId, false));
  }

  private int nextTracked(JSONObject plan, int index) {
    JSONArray steps = plan.optJSONArray("steps");
    while (index < steps.length() && a.data.find(steps.optString(index)).optBoolean("graduated"))
      index++;
    return index;
  }

  void advance(String plan) {
    JSONObject r = a.data.state.optJSONObject("planRun");
    if (plan == null || r == null || !plan.equals(r.optString("id"))) return;
    int i = nextTracked(a.data.find(plan), r.optInt("index") + 1);
    if (i >= a.data.find(plan).optJSONArray("steps").length()) a.data.state.remove("planRun");
    else put(r, "index", i);
  }

  void toggle(String title, String key, boolean def, boolean enabled) {
    Switch sw = new Switch(a);
    sw.setText(title);
    sw.setMinHeight(a.dp(52));
    sw.setChecked(a.data.state.optBoolean(key, def));
    sw.setEnabled(enabled);
    a.body.addView(sw);
    sw.setOnCheckedChangeListener(
        (v, on) -> {
          put(a.data.state, key, on);
          a.data.save();
          a.syncSound();
          a.fx(Sound.Fx.TAP);
        });
  }

  void graduated() {
    int n = 0;
    for (JSONObject it : a.data.items())
      if (it.optBoolean("graduated")) {
        n++;
        LinearLayout c = a.card(a.body);
        a.label(c, it.optString("name"), 20, GREEN);
        a.label(c, a.progress(it).days + " completed days", 15, MUTED);
        a.btn(
            c,
            "Track again",
            false,
            () -> {
              put(it, "graduated", false);
              a.data.save();
              a.render();
            });
      }
    if (n == 0)
      a.label(
          a.body,
          "Once a habit reaches " + AUTOMATIC + " practice days, you can graduate it here and keep its history.",
          16,
          MUTED);
  }

  void settings() {
    toggle("Sound effects", "sound", true, true);
    toggle("Background music", "music", true, true);
    toggle("Celebration animations", "motion", true, true);
    toggle("Pick up phone to finish a set", "gyro", false, a.gyro != null);
    a.space(a.body, 12);
    a.btn(a.body, "Graduated habits", false, () -> a.go("Graduated"));
    a.btn(a.body, "Workout library", false, () -> a.go("Plans"));
    a.section("Daily reminders");
    a.label(a.body, "Gentle nudges at the times you choose.", 14, MUTED);
    a.space(a.body, 12);
    a.btn(
        a.body,
        "Water schedule",
        true,
        () -> {
          JSONObject found = null;
          for (JSONObject r : reminders())
            if ("water".equals(r.optString("target")) && r.has("windows")) {
              found = r;
              break;
            }
          reminder(found, "water", true);
        });
    a.btn(a.body, "＋ Reminder", false, () -> reminder(null, null, false));
    List<JSONObject> list = reminders();
    if (!list.isEmpty() && !Reminders.enabled(a))
      a.btn(a.body, "Enable notifications", true, this::permission);
    if (!list.isEmpty()) a.space(a.body, 8);
    for (JSONObject r : list) {
      LinearLayout c = a.card(a.body);
      a.label(c, r.optString("name"), 19, TEXT);
      if (r.has("windows"))
        for (JSONObject w : rows(r.optJSONArray("windows")))
          a.label(
              c,
              time(w.optInt("start"))
                  + " – "
                  + time(w.optInt("end"))
                  + " · every "
                  + w.optInt("interval")
                  + " min",
              14,
              MUTED);
      else a.label(c, "Daily · " + time(r.optInt("hour") * 60 + r.optInt("minute")), 15, MUTED);
      a.space(c, 8);
      LinearLayout actions = a.row(c);
      a.btn(actions, "Edit", false, () -> reminder(r, r.optString("target"), false));
      a.btn(
          actions,
          "Delete",
          false,
          () ->
              a.confirm(
                  "Delete reminder?",
                  r.optString("name"),
                  "Delete",
                  () -> {
                    Reminders.remove(a, r.optString("id"));
                    a.render();
                  }));
    }
  }

  List<JSONObject> reminders() {
    List<JSONObject> result = new ArrayList<>();
    for (Object raw : Reminders.store(a).getAll().values())
      try {
        result.add(new JSONObject(raw.toString()));
      } catch (JSONException ignored) {
      }
    return result;
  }

  void permission() {
    if (Build.VERSION.SDK_INT >= 33
        && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        && (!a.getPreferences(0).getBoolean("askedNotifications", false)
            || a.shouldShowRequestPermissionRationale(
                android.Manifest.permission.POST_NOTIFICATIONS))) {
      a.getPreferences(0).edit().putBoolean("askedNotifications", true).apply();
      a.requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    } else
      a.startActivity(
          new Intent(
              Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              Uri.parse("package:" + a.getPackageName())));
  }

  String time(int min) {
    return String.format(Locale.US, "%02d:%02d", min / 60, min % 60);
  }

  Button picker(LinearLayout p, String title, int min) {
    Button b = a.action(title + " " + time(min), false, () -> {});
    b.setTag(min);
    b.setOnClickListener(
        v -> {
          int n = (Integer) b.getTag();
          new TimePickerDialog(
                  a,
                  (d, h, m) -> {
                    b.setTag(h * 60 + m);
                    b.setText(title + " " + time(h * 60 + m));
                  },
                  n / 60,
                  n % 60,
                  android.text.format.DateFormat.is24HourFormat(a))
              .show();
        });
    p.addView(b);
    return b;
  }

  void reminder(JSONObject old, String target, boolean preset) {
    LinearLayout f = a.column();
    List<JSONObject> objects = active();
    objects.addAll(a.data.plans());
    List<String> names = new ArrayList<>();
    int pos = 0;
    for (int i = 0; i < objects.size(); i++) {
      names.add(objects.get(i).optString("name"));
      if (objects.get(i).optString("id").equals(target)) pos = i;
    }
    Spinner choose = a.choices(f, "Activity or plan", names, pos),
        mode =
            a.choices(
                f,
                "Schedule",
                Arrays.asList("Once daily", "Repeat within windows"),
                preset || old != null && old.has("windows") ? 1 : 0);
    Button single =
        picker(
            f, "Daily at", old == null ? 540 : old.optInt("hour", 9) * 60 + old.optInt("minute"));
    LinearLayout windows = a.column();
    f.addView(windows);
    List<WindowRow> fields = new ArrayList<>();
    if (old != null && old.has("windows"))
      for (JSONObject w : rows(old.optJSONArray("windows")))
        fields.add(
            new WindowRow(
                windows, w.optInt("start"), w.optInt("end"), w.optInt("interval"), fields));
    else {
      fields.add(new WindowRow(windows, 540, 1020, 60, fields));
      fields.add(new WindowRow(windows, 1020, 1320, 120, fields));
    }
    Button add =
        a.action(
            "＋ Time window",
            false,
            () -> fields.add(new WindowRow(windows, 1020, 1320, 120, fields)));
    f.addView(add);
    TextView alerts = a.text("", 14, MUTED, false);
    Button preview =
        a.action(
            "Preview alerts",
            false,
            () -> {
              try {
                TreeSet<Integer> times = new TreeSet<>();
                for (JSONObject window : rows(windowValues(fields))) {
                  for (int t = window.optInt("start");
                      t <= window.optInt("end");
                      t += window.optInt("interval")) times.add(t);
                }
                List<String> labels = new ArrayList<>();
                for (int t : times) labels.add(time(t));
                alerts.setText(
                    times.size() + " alerts per day: " + android.text.TextUtils.join(" · ", labels));
              } catch (IllegalArgumentException e) {
                a.say(e.getMessage());
              }
            });
    a.space(f, 8);
    f.addView(preview);
    a.space(f, 6);
    f.addView(alerts);
    select(
        mode,
        i -> {
          single.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
          windows.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
          add.setVisibility(windows.getVisibility());
          alerts.setVisibility(windows.getVisibility());
          preview.setVisibility(windows.getVisibility());
        });
    a.form(
        "Daily reminder",
        f,
        "Save",
        () -> {
          JSONObject it = objects.get(choose.getSelectedItemPosition());
          String id = old == null ? "r" + UUID.randomUUID() : old.optString("id");
          JSONObject r = obj("id", id, "target", it.optString("id"), "name", it.optString("name"));
          if (mode.getSelectedItemPosition() == 1) {
            put(r, "windows", windowValues(fields));
          } else {
            int n = (Integer) single.getTag();
            put(r, "hour", n / 60);
            put(r, "minute", n % 60);
          }
          try {
            Reminders.schedule(a, id, r);
          } catch (JSONException e) {
            throw new IllegalArgumentException("Invalid schedule");
          }
          Reminders.store(a).edit().putString(id, r.toString()).commit();
          WaterActions.cancel(a, id);
          a.getSystemService(NotificationManager.class).cancel(id, 1);
          a.render();
          if (!Reminders.enabled(a)) permission();
          return true;
        });
  }

  private JSONArray windowValues(List<WindowRow> fields) {
    JSONArray arr = new JSONArray();
    for (WindowRow field : fields) {
      int start = (Integer) field.from.getTag(), end = (Integer) field.to.getTag();
      if (start >= end) throw new IllegalArgumentException("End must be later than start");
      arr.put(obj("start", start, "end", end, "interval", a.value(field.every, 1, 1440)));
    }
    return arr;
  }

  class WindowRow {
    Button from, to;
    EditText every;

    WindowRow(LinearLayout p, int s, int e, int interval, List<WindowRow> fields) {
      LinearLayout c = a.column();
      p.addView(c);
      LinearLayout times = a.row(c);
      from = picker(times, "From", s);
      to = picker(times, "Until", e);
      every = a.input(c, "Every (minutes)", "" + interval, true);
      a.btn(
          c,
          "Remove window",
          false,
          () -> {
            if (fields.size() > 1) {
              fields.remove(this);
              p.removeView(c);
            } else a.say("Keep at least one window");
          });
    }
  }
}
