package app.tempo.tracker;

import static app.tempo.tracker.NativeScreen.*;
import static app.tempo.tracker.TempoData.*;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.Gravity;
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
    items.removeIf(it -> it.optBoolean("graduated") || it.optBoolean("archived"));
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
        Button go = a.action("Start tracking", true, () -> a.timer.track(it, null));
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

  /** Library tab: research-backed programs that level up in stages. */
  void library() {
    Library.sync(a.data);
    a.label(
        a.body,
        "Science-backed programs that grow with you. Finish a stage and the next one unlocks"
            + " automatically.",
        15,
        MUTED);
    a.space(a.body, 16);
    List<JSONObject> running = new ArrayList<>();
    for (JSONObject p : a.data.plans())
      if (Library.program(p.optString("program")) != null) running.add(p);
    if (!running.isEmpty()) {
      a.caps(a.body, "Your programs");
      for (JSONObject plan : running) programCard(Library.program(plan.optString("program")), plan);
      a.space(a.body, 6);
    }
    a.caps(a.body, "Explore");
    HorizontalScrollView scroller = new HorizontalScrollView(a);
    scroller.setHorizontalScrollBarEnabled(false);
    LinearLayout line = new LinearLayout(a);
    scroller.addView(line);
    a.body.addView(scroller, -1, -2);
    for (String[] c : Library.CATS) {
      boolean on = c[0].equals(a.libraryFilter);
      TextView chip = a.chip(line, c[1], on);
      chip.setOnClickListener(
          v -> {
            a.fx(Sound.Fx.TAP);
            a.libraryFilter = c[0];
            a.render();
          });
    }
    a.space(a.body, 14);
    int shown = 0;
    for (Library.Program p : Library.PROGRAMS) {
      if (!a.libraryFilter.equals("all") && !a.libraryFilter.equals(p.cat)) continue;
      if (Library.planFor(a.data, p.id) != null) continue;
      programCard(p, null);
      shown++;
    }
    if (shown == 0) a.label(a.body, "You're running every program in this group. Impressive!", 15, MUTED);
    a.section("Your own routines");
    a.label(a.body, "Group any of your activities into a routine you start with one tap.", 14, MUTED);
    a.space(a.body, 12);
    a.btn(a.body, "My routines", false, () -> a.go("Plans"));
  }

  static String catName(String key) {
    for (String[] c : Library.CATS) if (c[0].equals(key)) return c[1];
    return key;
  }

  /** Emoji on a soft tile of the program's colour. */
  TextView tile(String emoji, int color, int size) {
    TextView t = a.text(emoji, size * 2 / 5, TEXT, false);
    t.setGravity(Gravity.CENTER);
    t.setBackground(a.surface(blend(color, 0xffffffff, .78f), size / 3));
    return t;
  }

  void programCard(Library.Program p, JSONObject plan) {
    LinearLayout c = new LinearLayout(a);
    c.setGravity(Gravity.CENTER_VERTICAL);
    a.pad(c, 14, 14);
    c.setBackground(new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), a.glass(22), null));
    a.press(c);
    c.addView(tile(p.emoji, p.color, 56), a.dp(56), a.dp(56));
    c.addView(new Space(a), a.dp(14), 1);
    LinearLayout copy = a.column();
    a.flex(c, copy);
    TextView name = a.text(p.name, 18, TEXT, true);
    copy.addView(name);
    if (plan == null) {
      copy.addView(
          a.text(p.days() + " days · " + p.stages.length + " stages · " + catName(p.cat), 13, p.color, true));
      TextView blurb = a.text(p.blurb, 13, MUTED, false);
      blurb.setMaxLines(2);
      blurb.setEllipsize(TextUtils.TruncateAt.END);
      blurb.setPadding(0, a.dp(3), 0, 0);
      copy.addView(blurb);
    } else {
      int stage = Math.min(plan.optInt("stage"), p.stages.length - 1);
      int[] all = Library.overall(a.data, plan, p);
      copy.addView(
          a.text(
              plan.optBoolean("complete")
                  ? "Complete · " + p.days() + " days"
                  : "Stage " + (stage + 1) + " of " + p.stages.length + " · " + p.stages[stage].name,
              13,
              p.color,
              true));
      a.space(copy, 8);
      LinearLayout meterRow = a.row(copy);
      View bar = a.meter(meterRow, all[0], all[1], p.color);
      bar.setLayoutParams(new LinearLayout.LayoutParams(0, a.dp(6), 1));
      TextView d = a.text("Day " + all[0] + "/" + all[1], 12, MUTED, false);
      d.setPadding(a.dp(8), 0, 0, 0);
      meterRow.addView(d);
    }
    c.setOnClickListener(
        v -> {
          a.fx(Sound.Fx.TAP);
          a.programId = p.id;
          a.go("Program");
        });
    c.setContentDescription(p.name + ", " + p.blurb);
    a.body.addView(c, -1, -2);
    a.space(a.body, 12);
  }

  static String goalText(Library.Step s) {
    switch (s.mode) {
      case "reps":
        return s.goal + " reps";
      case "timed":
        if (s.moves != null) return s.moves.length + " moves × " + s.goal + " s";
        String t = s.goal % 60 == 0 ? s.goal / 60 + " min" : s.goal + " s";
        return s.sets > 1 ? s.sets + " × " + t : t;
      case "number":
        return String.format(Locale.getDefault(), "%,d %s", s.goal, s.unit);
      case "time":
        return s.goal + " min";
      default:
        return "daily";
    }
  }

  /** Program detail: hero, why it works, and the stage timeline. */
  void program() {
    Library.Program p = Library.program(a.programId == null ? "" : a.programId);
    if (p == null) {
      library();
      return;
    }
    Library.sync(a.data);
    JSONObject plan = Library.planFor(a.data, p.id);
    int current = plan == null ? -1 : Math.min(plan.optInt("stage"), p.stages.length - 1);
    boolean complete = plan != null && plan.optBoolean("complete");

    LinearLayout hero = a.column();
    hero.setPadding(a.dp(20), a.dp(20), a.dp(20), a.dp(20));
    hero.setBackground(a.surface(blend(p.color, BG, .8f), 28));
    a.body.addView(hero, -1, -2);
    LinearLayout head = a.row(hero);
    head.addView(tile(p.emoji, 0xffffffff, 64), a.dp(64), a.dp(64));
    head.addView(new Space(a), a.dp(14), 1);
    LinearLayout names = a.column();
    a.flex(head, names);
    names.addView(a.text(catName(p.cat).toUpperCase(Locale.getDefault()) + " · " + p.days() + " DAYS", 12, blend(p.color, TEXT, .35f), true));
    TextView title = a.text(p.name, 26, TEXT, true);
    title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    title.setLetterSpacing(-.02f);
    names.addView(title);
    a.space(hero, 12);
    a.label(hero, p.blurb, 15, TEXT);
    if (plan != null) {
      int[] all = Library.overall(a.data, plan, p);
      a.space(hero, 14);
      a.meter(hero, all[0], all[1], p.color).setLayoutParams(new LinearLayout.LayoutParams(-1, a.dp(10)));
      a.space(hero, 6);
      a.label(
          hero,
          complete
              ? "Program complete. Keep the routine as long as you like."
              : "Day " + all[0] + " of " + all[1] + " · stage " + (current + 1) + " of " + p.stages.length,
          13,
          MUTED);
    }
    a.space(a.body, 14);
    if (plan == null)
      a.btn(
          a.body,
          "Start program",
          true,
          () -> {
            Library.start(a.data, p);
            a.fx(Sound.Fx.SPARKLE);
            a.render();
            Rewards.show(a, p.name + " started", "Stage 1 · " + p.stages[0].name + " is on Today.", true);
          });
    else {
      a.btn(a.body, "Start today's routine", true, () -> startPlan(plan, today()));
      LinearLayout row = a.row(a.body);
      Button remind =
          a.action(
              reminderFor(plan.optString("id")) == null ? "⏰ Set reminder" : "⏰ Reminder",
              false,
              () -> reminder(reminderFor(plan.optString("id")), plan.optString("id"), false));
      Button leave =
          a.action(
              "Leave program",
              false,
              () ->
                  a.confirm(
                      "Leave " + p.name + "?",
                      "The routine leaves Today. Your history stays in Insights.",
                      "Leave",
                      () -> delete(plan)));
      LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, a.dp(48), 1);
      row.addView(remind, l);
      LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(0, a.dp(48), 1);
      r.setMarginStart(a.dp(10));
      row.addView(leave, r);
    }
    a.space(a.body, 6);
    LinearLayout why = a.card(a.body);
    a.label(why, "Why it works", 18, TEXT);
    a.space(why, 6);
    a.label(why, p.why, 15, TEXT);
    a.space(why, 8);
    TextView src = a.label(why, p.source, 12, MUTED);
    src.setTypeface(Typeface.create("sans-serif", Typeface.ITALIC));
    a.section("Stages");
    for (int i = 0; i < p.stages.length; i++) {
      Library.Stage s = p.stages[i];
      boolean done = plan != null && (i < current || complete || (i == current && plan.has("pending")));
      boolean now = plan != null && i == current && !done;
      boolean locked = plan == null ? i > 0 : i > current;
      LinearLayout c = a.card(a.body);
      if (now) {
        GradientDrawable g = a.glass(20);
        g.setStroke(a.dp(2), p.color);
        c.setBackground(g);
      }
      LinearLayout top = a.row(c);
      TextView badge = a.text(done ? "✓" : "" + (i + 1), 15, done || now ? 0xffffffff : MUTED, true);
      badge.setGravity(Gravity.CENTER);
      GradientDrawable dot = a.surface(done ? GREEN : now ? p.color : 0, 16);
      if (!done && !now) dot.setStroke(a.dp(2), 0x331e211c);
      badge.setBackground(dot);
      top.addView(badge, a.dp(32), a.dp(32));
      top.addView(new Space(a), a.dp(12), 1);
      LinearLayout names2 = a.column();
      a.flex(top, names2);
      names2.addView(a.text(s.name, 17, locked ? MUTED : TEXT, true));
      names2.addView(
          a.text(
              s.days + " days" + (locked && i > 0 ? " · unlocks after stage " + i : ""), 13, MUTED, false));
      if (locked) top.addView(a.text("🔒", 16, MUTED, false));
      a.space(c, 10);
      for (Library.Step step : s.steps) {
        LinearLayout r = a.row(c);
        r.setPadding(a.dp(44), a.dp(3), 0, a.dp(3));
        a.flex(r, a.text("• " + step.name, 14, locked ? MUTED : TEXT, false));
        r.addView(a.text(goalText(step), 13, MUTED, false));
      }
      if (!locked && !s.tip.isEmpty()) {
        a.space(c, 8);
        TextView tip = a.scribble(s.tip, 12, blend(p.color, TEXT, .3f));
        tip.setPadding(a.dp(44), 0, 0, 0);
        c.addView(tip);
      }
      if (now) {
        int d = Library.stageDays(a.data, plan);
        a.space(c, 12);
        a.meter(c, d, s.days, p.color);
        a.space(c, 4);
        a.label(c, d + " of " + s.days + " days done · every step counts toward the next stage", 12, MUTED);
      } else if (plan != null && i == current && plan.has("pending")) {
        a.space(c, 8);
        a.label(c, "Stage complete! The next stage unlocks tomorrow.", 13, GREEN);
      }
    }
  }

  void plans() {
    a.btn(a.body, "＋ Create your own routine", true, () -> editPlan(null));
    int n = 0;
    for (JSONObject p : a.data.plans()) {
      if (Library.program(p.optString("program")) != null) continue;
      n++;
      LinearLayout c = a.card(a.body);
      c.setBackground(new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), a.glass(20), null));
      a.press(c);
      c.setOnClickListener(
          v -> {
            a.planId = p.optString("id");
            a.go("Plan");
          });
      a.label(c, p.optString("name"), 19, TEXT);
      a.label(
          c,
          p.optJSONArray("steps").length()
              + " steps"
              + (p.optBoolean("daily") ? " · daily routine on Today" : ""),
          14,
          MUTED);
    }
    if (n == 0)
      a.label(a.body, "Group your own activities into a routine, or start a program from the Habit library.", 15, MUTED);
    a.space(a.body, 12);
    a.btn(a.body, "Browse the habit library", false, () -> a.go("Library"));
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
    if (p == null || !p.has("steps")) {
      plans();
      return;
    }
    Library.Program prog = Library.program(p.optString("program"));
    TextView title = a.label(a.body, p.optString("name"), 28, TEXT);
    title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    if (prog != null) {
      int stage = Math.min(p.optInt("stage"), prog.stages.length - 1);
      a.label(a.body, "Stage " + (stage + 1) + " of " + prog.stages.length + " · " + prog.stages[stage].name, 15, prog.color);
    }
    a.space(a.body, 14);
    Map<String, Integer> sums = new HashMap<>();
    String day = today();
    for (JSONObject log : a.data.logs(day, offset(day, 1), null))
      sums.merge(log.optString("id"), log.optInt("v"), Integer::sum);
    JSONArray steps = p.optJSONArray("steps");
    int done = 0, total = 0;
    for (int i = 0; i < steps.length(); i++) {
      JSONObject it = a.data.find(steps.optString(i));
      if (it == null || it.optBoolean("graduated")) continue;
      total++;
      int have = sums.getOrDefault(it.optString("id"), 0), goal = it.optInt("goal", 1);
      boolean ok = have >= goal;
      if (ok) done++;
      int at = i;
      LinearLayout c = new LinearLayout(a);
      c.setGravity(Gravity.CENTER_VERTICAL);
      a.pad(c, 16, 14);
      c.setBackground(new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), a.glass(20), null));
      a.press(c);
      TextView mark = a.text(ok ? "✓" : "" + (i + 1), 14, ok ? 0xffffffff : TEXT, true);
      mark.setGravity(Gravity.CENTER);
      GradientDrawable dot = a.surface(ok ? GREEN : 0, 15);
      if (!ok) dot.setStroke(a.dp(2), 0x331e211c);
      mark.setBackground(dot);
      c.addView(mark, a.dp(30), a.dp(30));
      c.addView(new Space(a), a.dp(14), 1);
      LinearLayout copy = a.column();
      a.flex(c, copy);
      TextView name = a.text(it.optString("name"), 17, ok ? MUTED : TEXT, false);
      if (ok) name.setPaintFlags(name.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
      copy.addView(name);
      String unit = it.optString("unit");
      copy.addView(
          a.text(
              unit.equals("check-in")
                  ? (ok ? "Done" : "Tap to check off")
                  : Math.min(have, goal) + " of " + goal + " " + unit,
              13,
              ok ? GREEN : MUTED,
              false));
      c.setOnClickListener(
          v -> {
            if (ok) {
              a.say(it.optString("name") + " is done for today");
              return;
            }
            put(a.data.state, "planRun", obj("id", p.optString("id"), "index", at, "day", day));
            a.data.save();
            a.quick(it, p.optString("id"));
          });
      a.body.addView(c, -1, -2);
      a.space(a.body, 10);
    }
    a.space(a.body, 6);
    if (total > 0 && done == total) a.label(a.body, "Routine complete for today. 🎉", 16, GREEN);
    else a.btn(a.body, done > 0 ? "Continue routine" : "Start routine", true, () -> startPlan(p, day));
    LinearLayout row = a.row(a.body);
    JSONObject rem = reminderFor(p.optString("id"));
    Button remind =
        a.action(rem == null ? "⏰ Set reminder" : "⏰ " + reminderText(rem), false,
            () -> reminder(reminderFor(p.optString("id")), p.optString("id"), false));
    Button other =
        prog != null
            ? a.action("View program", false, () -> {
              a.programId = prog.id;
              a.go("Program");
            })
            : a.action("Edit routine", false, () -> editPlan(p));
    row.addView(remind, new LinearLayout.LayoutParams(0, a.dp(48), 1));
    LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(0, a.dp(48), 1);
    r.setMarginStart(a.dp(10));
    row.addView(other, r);
  }

  private static int nextTracked(TempoData data, JSONObject plan, int index) {
    JSONArray steps = plan.optJSONArray("steps");
    while (index < steps.length()) {
      JSONObject it = data.find(steps.optString(index));
      if (it != null && !it.optBoolean("graduated")) break;
      index++;
    }
    return index;
  }

  /** Moves the running routine to its next step after one is finished. */
  static void advance(TempoData data, String plan) {
    JSONObject r = data.state.optJSONObject("planRun");
    if (plan == null || r == null || !plan.equals(r.optString("id"))) return;
    JSONObject p = data.find(plan);
    if (p == null || !p.has("steps")) {
      data.state.remove("planRun");
      return;
    }
    int i = nextTracked(data, p, r.optInt("index") + 1);
    if (i >= p.optJSONArray("steps").length()) data.state.remove("planRun");
    else put(r, "index", i);
  }

  void toggle(String title, String key, boolean def, boolean enabled) {
    Switch sw = new Switch(a);
    sw.setText(title);
    sw.setTextSize(16);
    sw.setTextColor(TEXT);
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
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    a.pad(top, 18, 16);
    top.setBackground(a.surface(0xffe1e8c6, 22));
    LinearLayout copy = a.column();
    a.flex(top, copy);
    copy.addView(a.text("GRADUATION POINT", 12, GREEN, true));
    TextView n = a.text(AUTOMATIC + " practice days", 22, TEXT, true);
    copy.addView(n);
    copy.addView(a.text("A habit can graduate once it reaches this.", 13, MUTED, false));
    Button edit = a.action("✎ Edit", true, this::editGraduation);
    edit.setContentDescription("Edit graduation point");
    top.addView(edit, new LinearLayout.LayoutParams(-2, a.dp(46)));
    a.body.addView(top, -1, -2);
    a.space(a.body, 16);
    int count = 0;
    for (JSONObject it : a.data.items())
      if (it.optBoolean("graduated") && !it.optBoolean("archived")) {
        count++;
        LinearLayout c = a.card(a.body);
        a.label(c, "🎓  " + it.optString("name"), 20, GREEN);
        a.label(c, a.progress(it).days + " practice days", 15, MUTED);
        a.space(c, 8);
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
    if (count == 0)
      a.label(
          a.body,
          "No graduates yet. Once a habit reaches " + AUTOMATIC + " practice days, you can graduate it"
              + " and keep its history here.",
          15,
          MUTED);
  }

  void editGraduation() {
    NativeScreen.Sheet s = a.new Sheet("When should habits graduate?");
    s.message(
        "In the best-known study, habits took 66 days on average to feel automatic, but it ranged"
            + " from 18 to 254 days. Pick what feels right for you.");
    EditText days = a.input(s.content, "Practice days", "" + AUTOMATIC, true);
    a.space(s.content, 10);
    LinearLayout presets = new LinearLayout(a);
    s.content.addView(presets);
    for (int d : new int[] {21, 30, 66, 90}) {
      TextView chip = a.chip(presets, d + " days", d == AUTOMATIC);
      a.pad(chip, 4, 0);
      LinearLayout.LayoutParams even = new LinearLayout.LayoutParams(0, a.dp(40), 1);
      even.setMarginEnd(d == 90 ? 0 : a.dp(8));
      chip.setLayoutParams(even);
      chip.setOnClickListener(
          v -> {
            a.fx(Sound.Fx.TAP);
            days.setText("" + d);
            for (int i = 0; i < presets.getChildCount(); i++) {
              TextView other = (TextView) presets.getChildAt(i);
              boolean on = other == chip;
              other.setTextColor(on ? 0xffffffff : TEXT);
              other.setBackground(a.surface(on ? INK : CARD, 20));
            }
          });
    }
    s.button("Cancel", false, s::close);
    s.button(
        "Save",
        true,
        () -> {
          try {
            int d = a.value(days, 7, 365);
            put(a.data.state, "graduateAt", d);
            for (JSONObject it : a.data.items()) it.remove("offered");
            a.data.applyPrefs();
            a.data.save();
            s.close();
            a.fx(Sound.Fx.SUCCESS);
            a.render();
          } catch (IllegalArgumentException e) {
            a.say(e.getMessage());
          }
        });
    s.show();
  }

  JSONObject reminderFor(String target) {
    for (JSONObject r : reminders()) if (target.equals(r.optString("target"))) return r;
    return null;
  }

  String reminderText(JSONObject r) {
    if (r.has("windows")) {
      JSONObject w = r.optJSONArray("windows").optJSONObject(0);
      return w == null ? "Repeating" : "Every " + w.optInt("interval") + " min from " + time(w.optInt("start"));
    }
    return "Daily at " + time(r.optInt("hour") * 60 + r.optInt("minute"));
  }

  /** Long-press menu for a habit or routine on Today. */
  void actions(JSONObject t, String day, boolean future) {
    boolean routine = t.has("steps");
    String id = t.optString("id"), mode = t.optString("mode");
    Library.Program prog = routine ? Library.program(t.optString("program")) : null;
    NativeScreen.Sheet s = a.new Sheet(t.optString("name"));
    JSONObject rem = reminderFor(id);
    if (!future)
      option(s, "▶", routine ? "Start routine" : mode.equals("check") ? "Check in now" : "Start now",
          routine ? "Picks up at the next unfinished step" : null, GREEN,
          () -> {
            if (routine) startPlan(t, day);
            else a.quick(t, null);
          });
    option(s, "⏰", rem == null ? "Set a reminder" : "Change reminder",
        rem == null ? "Get a nudge at the right time" : reminderText(rem), BLUE,
        () -> reminder(rem, id, false));
    if (routine) {
      option(s, "☰", "Open routine", "See every step and check them off", INK, () -> {
        a.planId = id;
        a.go("Plan");
      });
      if (prog != null)
        option(s, prog.emoji, "View program", "Stages, progress and the science", prog.color, () -> {
          a.programId = prog.id;
          a.go("Program");
        });
      else option(s, "✎", "Edit routine", null, INK, () -> editPlan(t));
    } else {
      option(s, "✎", "Edit activity", "Name, goal and habit details", INK, () -> editActivity(t));
      if (mode.equals("timed") || mode.equals("reps"))
        option(s, "⏱", "Timer settings", null, INK, () -> a.timer.configure(t, null));
      if (t.optString("cat").equals("habit"))
        option(s, "📈", "Habit progress", "Streak and days toward graduation", GREEN, () -> a.habitDetails(t));
    }
    option(s, "🗑", prog != null ? "Leave program" : "Delete", routine ? "Removes it from Today. History stays." : "Removes it and its reminders. History stays.", 0xffd64545,
        () -> delete(t));
    s.button("Close", false, s::close);
    s.show();
  }

  void option(NativeScreen.Sheet s, String icon, String title, String sub, int tone, Runnable run) {
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    a.pad(row, 14, 12);
    row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), a.glass(18), null));
    a.press(row);
    TextView i = a.text(icon, 18, tone, true);
    i.setGravity(Gravity.CENTER);
    i.setBackground(a.surface(blend(tone, 0xffffffff, .85f), 20));
    row.addView(i, a.dp(40), a.dp(40));
    row.addView(new Space(a), a.dp(14), 1);
    LinearLayout copy = a.column();
    a.flex(row, copy);
    copy.addView(a.text(title, 16, tone == 0xffd64545 ? tone : TEXT, true));
    if (sub != null) copy.addView(a.text(sub, 13, MUTED, false));
    row.setOnClickListener(
        v -> {
          a.fx(Sound.Fx.TAP);
          s.close();
          run.run();
        });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.setMargins(0, a.dp(8), 0, 0);
    s.content.addView(row, lp);
  }

  /** Deletes an activity or routine right away and offers an undo. Logged history is kept. */
  void delete(JSONObject target) {
    String snapshot = a.data.state.toString(), id = target.optString("id");
    List<JSONObject> gone = new ArrayList<>();
    for (JSONObject r : reminders())
      if (id.equals(r.optString("target"))) {
        gone.add(r);
        Reminders.remove(a, r.optString("id"));
      }
    if (target.has("steps")) Library.leave(a.data, target);
    else {
      JSONArray items = a.data.state.optJSONArray("items");
      for (int i = items.length() - 1; i >= 0; i--)
        if (id.equals(items.optJSONObject(i).optString("id"))) items.remove(i);
      for (JSONObject p : a.data.plans()) {
        JSONArray steps = p.optJSONArray("steps"), kept = new JSONArray();
        for (int i = 0; steps != null && i < steps.length(); i++)
          if (!id.equals(steps.optString(i))) kept.put(steps.optString(i));
        put(p, "steps", kept);
      }
      JSONObject prefs = a.data.state.optJSONObject("timerPrefs");
      if (prefs != null) prefs.remove(id);
    }
    a.data.save();
    a.fx(Sound.Fx.WHOOSH);
    a.render();
    a.undo(
        target.optString("name") + (target.has("program") ? " left" : " deleted"),
        () -> {
          try {
            a.data.state = new JSONObject(snapshot);
          } catch (JSONException e) {
            return;
          }
          a.data.save();
          for (JSONObject r : gone)
            try {
              Reminders.schedule(a, r.optString("id"), r);
              Reminders.store(a).edit().putString(r.optString("id"), r.toString()).apply();
            } catch (JSONException ignored) {
            }
          a.fx(Sound.Fx.POP);
          a.render();
        });
  }

  void settings() {
    toggle("Sound effects", "sound", true, true);
    toggle("Nature sounds (birds, stream, wind)", "nature", true, true);
    toggle("Timer music (plays during timers)", "music", true, true);
    toggle("Buddy voice (talks during timers)", "voice", true, true);
    toggle("Celebration animations", "motion", true, true);
    toggle("Pick up phone to finish a set", "gyro", false, a.gyro != null);
    a.space(a.body, 8);
    String style = a.data.state.optString("musicStyle", "challenges");
    boolean calm = style.equals("sunrise") || style.equals("lofi");
    a.btn(
        a.body,
        "♫  Music: " + (calm ? "Sunrise Over the Valley" : "Challenges"),
        false,
        () ->
            a.pick(
                "Background music",
                Arrays.asList("Challenges · upbeat and driving", "Sunrise Over the Valley · calm and warm"),
                i -> {
                  put(a.data.state, "musicStyle", i == 0 ? "challenges" : "sunrise");
                  a.data.save();
                  a.syncSound();
                  a.render();
                }));
    a.btn(a.body, "🎓  Graduated habits", false, () -> a.go("Graduated"));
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
