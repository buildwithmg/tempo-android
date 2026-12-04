package app.tempo.tracker;

import static app.tempo.tracker.NativeScreen.*;
import static app.tempo.tracker.TempoData.*;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.provider.Settings;
import android.text.*;
import android.text.style.StyleSpan;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

final class TodayScreen {
  static final String[][] FILTERS = {
    {"All", "All"}, {"routine", "Routines"}, {"habit", "Habits"}, {"fitness", "Fitness"},
    {"reading", "Reading"}, {"health", "Health"}
  };
  final MainActivity a;
  final List<JSONObject> activities = new ArrayList<>();
  final Map<String, Integer> totals = new HashMap<>();
  final String today = today(), day;
  final boolean past, future;
  int complete, active;

  TodayScreen(MainActivity a) {
    this.a = a;
    day =
        a.homeDay.compareTo(offset(today, -3)) >= 0 && a.homeDay.compareTo(offset(today, 3)) <= 0
            ? a.homeDay
            : today;
    past = day.compareTo(today) < 0;
    future = day.compareTo(today) > 0;
  }

  void attach() {
    a.day = day;
    for (JSONObject log : a.data.logs(day, offset(day, 1), null)) {
      String id = log.optString("id");
      totals.put(id, totals.getOrDefault(id, 0) + log.optInt("v"));
    }
    for (JSONObject item : a.data.items()) {
      if (item.optBoolean("graduated")) continue;
      active++;
      if (done(item)) complete++;
      if (a.filter.equals("All") || a.filter.equals(item.optString("cat"))) activities.add(item);
    }
    for (JSONObject plan : a.data.plans())
      if (plan.optBoolean("daily") && (a.filter.equals("All") || a.filter.equals("routine")))
        activities.add(0, plan);
    // Open goals first, finished ones sink to the bottom like a checked list.
    Collections.sort(activities, (x, y) -> Boolean.compare(done(x), done(y)));
    LinearLayout page = a.body;
    header(page);
    a.space(page, 14);
    week(page);
    a.space(page, 8);
    buddy(page);
    a.space(page, 8);
    LinearLayout heading = a.row(page);
    TextView title =
        a.text(day.equals(today) ? "Today’s habits" : format(day, "EEEE, MMM d"), 20, TEXT, true);
    title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    a.flex(heading, title);
    TextView count =
        a.text(future ? "Upcoming" : complete + " / " + active + " done", 14, MUTED, false);
    count.setOnClickListener(v -> momentum());
    heading.addView(count);
    a.space(page, 10);
    chips(page);
    a.space(page, 12);
    if (activities.isEmpty()) {
      TextView none =
          a.label(
              page,
              a.filter.equals("routine")
                  ? "No daily routines yet. Open My plans to build one or unlock a workout."
                  : a.filter.equals("All")
                      ? "Nothing planned yet. Tap “New habit” to add your first one."
                      : "No " + category(a.filter).toLowerCase(Locale.getDefault()) + " activities yet.",
              15,
              MUTED);
      none.setGravity(Gravity.CENTER);
      none.setPadding(0, a.dp(18), 0, a.dp(18));
      if (a.filter.equals("routine")) a.btn(page, "Open workout library", false, () -> a.go("Plans"));
    }
    for (JSONObject item : activities)
      if (item.has("steps")) routine(page, item);
      else row(page, item);
  }

  boolean done(JSONObject item) {
    if (item.has("steps")) {
      int[] s = steps(item);
      return s[1] > 0 && s[0] == s[1];
    }
    return totals.getOrDefault(item.optString("id"), 0) >= item.optInt("goal", 1);
  }

  /** {finished, total} exercises in a routine for the selected day. */
  int[] steps(JSONObject plan) {
    int doneCount = 0, total = 0;
    JSONArray ids = plan.optJSONArray("steps");
    for (int i = 0; i < ids.length(); i++) {
      JSONObject it = a.data.find(ids.optString(i));
      if (it == null || it.optBoolean("graduated")) continue;
      total++;
      if (totals.getOrDefault(it.optString("id"), 0) >= it.optInt("goal", 1)) doneCount++;
    }
    return new int[] {doneCount, total};
  }

  void header(LinearLayout page) {
    LinearLayout top = a.row(page);
    int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    String part = hour < 5 ? "night" : hour < 12 ? "morning" : hour < 17 ? "afternoon" : "evening";
    SpannableStringBuilder hello = new SpannableStringBuilder("Good ");
    int start = hello.length();
    hello.append(part).append("!");
    hello.setSpan(new StyleSpan(Typeface.BOLD), start, hello.length(), 0);
    TextView greeting = a.text("", 30, TEXT, false);
    greeting.setText(hello);
    greeting.setLetterSpacing(-.02f);
    greeting.setSingleLine();
    greeting.setEllipsize(TextUtils.TruncateAt.END);
    a.flex(top, greeting);
    Button menu = a.action("•••", false, () -> {});
    menu.setContentDescription("Today options");
    menu.setTextSize(16);
    a.pad(menu, 0, 0);
    menu.setBackground(
        new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), a.glass(24), null));
    menu.setOnClickListener(v -> menu(menu));
    top.addView(menu, a.dp(46), a.dp(46));
  }

  /** Seven-day strip: tap a day to see it. Selected day is a dark capsule. */
  void week(LinearLayout page) {
    Set<String> achieved = new HashSet<>();
    Map<String, Map<String, Integer>> byDay = new HashMap<>();
    for (JSONObject log : a.data.logs(offset(today, -3), offset(today, 1), null)) {
      Map<String, Integer> m = byDay.computeIfAbsent(log.optString("day"), k -> new HashMap<>());
      m.merge(log.optString("id"), log.optInt("v"), Integer::sum);
    }
    for (Map.Entry<String, Map<String, Integer>> e : byDay.entrySet())
      for (JSONObject item : a.data.items())
        if (e.getValue().getOrDefault(item.optString("id"), 0) >= item.optInt("goal", 1))
          achieved.add(e.getKey());
    LinearLayout strip = a.row(page);
    for (int i = -3; i <= 3; i++) {
      String date = offset(today, i);
      boolean selected = date.equals(day), isToday = i == 0, met = achieved.contains(date);
      LinearLayout cell = a.column();
      cell.setGravity(Gravity.CENTER_HORIZONTAL);
      a.pad(cell, 0, 8);
      String dow = format(date, "EE").toUpperCase(Locale.getDefault());
      TextView name =
          a.text(
              dow.substring(0, Math.min(2, dow.length())),
              12,
              selected ? 0xffffffff : isToday ? GREEN : MUTED,
              true);
      name.setGravity(Gravity.CENTER);
      cell.addView(name);
      cell.addView(new Space(a), 1, a.dp(6));
      TextView num =
          a.text(
              format(date, "d"),
              15,
              selected ? 0xffffffff : isToday ? GREEN : i > 0 ? MUTED : TEXT,
              true);
      num.setGravity(Gravity.CENTER);
      if (met && !selected) num.setBackground(a.surface(0xffe1e8c6, 18));
      else if (isToday && !selected) {
        GradientDrawable ring = a.surface(0, 18);
        ring.setStroke(a.dp(2), GREEN);
        num.setBackground(ring);
      }
      cell.addView(num, a.dp(34), a.dp(34));
      cell.setContentDescription(
          format(date, "EEEE, MMM d")
              + (met ? ", goal met" : "")
              + (isToday ? ", today" : "")
              + (selected ? ", selected" : ""));
      cell.setBackground(
          new RippleDrawable(
              ColorStateList.valueOf(0x223f9a4e),
              selected ? a.surface(INK, 26) : null,
              a.surface(0xffffffff, 26)));
      cell.setOnClickListener(
          v -> {
            if (date.equals(day)) return;
            a.fx(Sound.Fx.TAP);
            a.homeDay = date;
            a.render();
          });
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
      lp.setMargins(a.dp(2), 0, a.dp(2), 0);
      strip.addView(cell, lp);
    }
  }

  int line;

  /** Mascot with a handwritten speech bubble beside it. Tap the buddy for a new pep talk. */
  void buddy(LinearLayout page) {
    boolean motion = motion();
    boolean allDone = active > 0 && complete == active;
    Library.Routine unlocked = day.equals(today) ? Library.fresh(a.data, false) : null;
    Mascot.Mood mood =
        unlocked != null
            ? Mascot.Mood.PROUD
            : future || (past && complete == 0)
                ? Mascot.Mood.SLEEPY
                : allDone ? Mascot.Mood.CHEER : complete > 0 ? Mascot.Mood.HAPPY : Mascot.Mood.WAVE;
    FrameLayout scene = new FrameLayout(a);
    scene.setClipChildren(false);
    page.addView(scene, -1, a.dp(176));
    Mascot mascot = new Mascot(a, mood, motion);
    mascot.setContentDescription("Your Tempo buddy. Tap for encouragement.");
    scene.addView(
        mascot, new FrameLayout.LayoutParams(a.dp(150), a.dp(170), Gravity.BOTTOM | Gravity.START));
    List<String> lines = pep(unlocked, allDone);
    TextView bubble = a.scribble(lines.get(0), 14, TEXT);
    bubble.setGravity(Gravity.CENTER_VERTICAL);
    int tail = a.dp(14);
    bubble.setPadding(tail + a.dp(16), a.dp(14), a.dp(16), a.dp(14));
    bubble.setBackground(new Bubble(a.dp(22), tail, CARD));
    bubble.setMaxLines(4);
    bubble.setEllipsize(TextUtils.TruncateAt.END);
    if (unlocked != null && !unlocked.id.equals(a.sparkled)) {
      a.sparkled = unlocked.id;
      scene.postDelayed(() -> a.fx(Sound.Fx.SPARKLE), 350);
    }
    bubble.setOnClickListener(v -> {
      a.fx(Sound.Fx.POP);
      if (unlocked != null) a.go("Plans");
      else momentum();
    });
    FrameLayout.LayoutParams lp =
        new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL | Gravity.START);
    lp.setMargins(a.dp(138), 0, 0, a.dp(30));
    scene.addView(bubble, lp);
    mascot.setOnClickListener(
        v -> {
          mascot.react();
          a.fx(Sound.Fx.BOING);
          mascot.postDelayed(() -> a.fx(Sound.Fx.GIGGLE), 160);
          line = (line + 1) % lines.size();
          say(bubble, lines.get(line), motion);
          mascot.postDelayed(() -> a.fx(Sound.Fx.POP), 120);
        });
    if (motion) {
      mascot.talk(1600);
      bubble.setScaleX(.85f);
      bubble.setScaleY(.85f);
      bubble.setAlpha(0);
      bubble.setPivotX(0);
      bubble.setPivotY(a.dp(40));
      bubble.animate().scaleX(1).scaleY(1).alpha(1).setStartDelay(120).setDuration(260).start();
    }
  }

  boolean motion() {
    return a.data.state.optBoolean("motion", true)
        && Settings.Global.getFloat(a.getContentResolver(), "animator_duration_scale", 1) > 0;
  }

  void say(TextView bubble, String text, boolean motion) {
    if (!motion) {
      bubble.setText(text.toUpperCase(Locale.getDefault()));
      return;
    }
    bubble.animate().cancel();
    bubble
        .animate()
        .scaleX(.9f)
        .scaleY(.9f)
        .alpha(0)
        .setStartDelay(0)
        .setDuration(110)
        .withEndAction(
            () -> {
              bubble.setText(text.toUpperCase(Locale.getDefault()));
              bubble.animate().scaleX(1).scaleY(1).alpha(1).setDuration(180).start();
            })
        .start();
    bubble.announceForAccessibility(text);
  }

  /** What the buddy says: first line fits the moment, the rest rotate on each tap. */
  List<String> pep(Library.Routine unlocked, boolean allDone) {
    List<String> out = new ArrayList<>();
    String dayName = format(day, "EEEE");
    JSONObject next = null;
    int streak = 0;
    String streakName = "";
    for (JSONObject item : a.data.items()) {
      if (item.optBoolean("graduated")) continue;
      if (next == null && !done(item)) next = item;
      Map<String, Integer> history = new HashMap<>();
      for (String d : Library.goalDays(a.data, item)) history.put(d, 1);
      int run = new Progress(history, 1, today).current;
      if (run > streak) {
        streak = run;
        streakName = item.optString("name");
      }
    }
    int left = active - complete;
    int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    if (unlocked != null) {
      out.add("New workout unlocked: " + unlocked.name + "! Tap here to see it.");
      out.add("You earned this one. Ready to level up?");
    } else if (future) {
      out.add(dayName + " is coming up. Plan your first tiny step.");
      out.add("Decide now when and where you'll start. Future you will thank you!");
      out.add("I'm saving my energy for " + dayName + ". Zzz…");
    } else if (past) {
      if (allDone) out.add("You nailed every goal on " + dayName + "! Legend.");
      else if (complete == 0)
        out.add(dayName + " was quiet. Did you do something? Tap a habit to fill it in.");
      else out.add(dayName + ": " + complete + " of " + active + " done. Tap one to fill it in.");
      out.add("Missing one day is fine. Never miss twice!");
    } else if (allDone) {
      out.add("Good job! Every goal is done today. I'm so proud of you!");
      out.add("That's a perfect day. Do a little victory dance!");
      out.add("You're becoming the kind of person who shows up.");
      if (streak > 1) out.add(streak + " days in a row on " + streakName + ". Unstoppable!");
      out.add("Rest up. Tomorrow we go again!");
    } else {
      if (complete > 0) out.add(complete + " down, " + left + " to go. Keep it rolling!");
      else if (hour < 12) out.add("Good morning! Let's grab an easy win first.");
      else if (hour >= 19) out.add("There's still time today. Just one small win?");
      else out.add("Hey! Ready for a quick win? I believe in you!");
      if (next != null) {
        String tiny = next.optString("tiny");
        out.add(
            tiny.isEmpty()
                ? "How about " + next.optString("name") + " next? Just start, I'll cheer!"
                : "Next up: " + next.optString("name") + ". Just " + lower(tiny) + ".");
      }
      if (streak > 1)
        out.add("Your " + streakName + " streak is " + streak + " days. Don't break the chain!");
      out.add("Two minutes is all it takes to get going.");
      out.add("Every rep is a vote for who you want to be.");
      out.add("Small steps every day add up to big changes!");
      out.add(Rewards.daily(today));
    }
    return out;
  }

  static String lower(String s) {
    return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
  }

  void chips(LinearLayout page) {
    HorizontalScrollView scroller = new HorizontalScrollView(a);
    scroller.setHorizontalScrollBarEnabled(false);
    scroller.setClipToPadding(false);
    LinearLayout line = new LinearLayout(a);
    scroller.addView(line);
    page.addView(scroller, -1, -2);
    for (String[] f : FILTERS) {
      boolean selected = f[0].equals(a.filter);
      TextView chip = a.text(f[1], 14, selected ? 0xffffffff : TEXT, true);
      chip.setGravity(Gravity.CENTER);
      a.pad(chip, 16, 0);
      chip.setMinHeight(a.dp(38));
      chip.setBackground(
          new RippleDrawable(
              ColorStateList.valueOf(0x223f9a4e), a.surface(selected ? INK : CARD, 20), null));
      chip.setOnClickListener(
          v -> {
            a.fx(Sound.Fx.TAP);
            filter(f[0]);
          });
      chip.setContentDescription(f[1] + (selected ? ", selected" : " filter"));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, a.dp(38));
      lp.setMarginEnd(a.dp(8));
      line.addView(chip, lp);
    }
  }

  /** Shared card shell: icon, title, status, habit-forming bar, divider and metric. */
  LinearLayout shell(
      LinearLayout page,
      int icon,
      String name,
      boolean finished,
      String status,
      int tone,
      int days,
      String big,
      String small) {
    LinearLayout card = new LinearLayout(a);
    card.setGravity(Gravity.CENTER_VERTICAL);
    card.setPadding(a.dp(14), a.dp(14), a.dp(6), a.dp(14));
    card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), a.glass(20), null));
    if (future) card.setAlpha(.7f);
    ImageView glyph = new ImageView(a);
    glyph.setImageResource(icon);
    glyph.setColorFilter(finished ? MUTED : TEXT);
    card.addView(glyph, a.dp(24), a.dp(24));
    card.addView(new Space(a), a.dp(14), 1);
    LinearLayout copy = a.column();
    a.flex(card, copy);
    TextView title = a.text(name, 17, finished ? MUTED : TEXT, false);
    title.setSingleLine();
    title.setEllipsize(TextUtils.TruncateAt.END);
    if (finished) title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
    copy.addView(title);
    TextView state = a.text(status, 13, tone, false);
    state.setSingleLine();
    state.setEllipsize(TextUtils.TruncateAt.END);
    copy.addView(state);
    // Progress toward an automatic habit (graduation at AUTOMATIC practice days).
    LinearLayout growth = new LinearLayout(a);
    growth.setGravity(Gravity.CENTER_VERTICAL);
    growth.setPadding(0, a.dp(8), 0, 0);
    copy.addView(growth);
    View bar = a.meter(growth, days, AUTOMATIC, days >= AUTOMATIC ? GREEN : 0xff7cbf6a);
    bar.setLayoutParams(new LinearLayout.LayoutParams(0, a.dp(5), 1));
    TextView left = a.text(Math.min(days, AUTOMATIC) + "/" + AUTOMATIC + " days", 11, MUTED, false);
    left.setPadding(a.dp(8), 0, 0, 0);
    growth.addView(left);
    growth.setContentDescription(
        days + " of " + AUTOMATIC + " practice days toward making this automatic");
    View divider = new View(a);
    divider.setBackgroundColor(0x1a1e211c);
    LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(a.dp(1), a.dp(44));
    line.setMargins(a.dp(10), 0, 0, 0);
    card.addView(divider, line);
    LinearLayout metric = a.column();
    metric.setGravity(Gravity.CENTER);
    TextView bigText = a.text(big, 18, finished ? MUTED : TEXT, true);
    bigText.setGravity(Gravity.CENTER);
    TextView smallText = a.text(small, 12, MUTED, false);
    smallText.setGravity(Gravity.CENTER);
    smallText.setSingleLine();
    smallText.setEllipsize(TextUtils.TruncateAt.END);
    metric.addView(bigText);
    metric.addView(smallText);
    metric.setBackground(
        new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), null, a.surface(0xffffffff, 16)));
    card.addView(metric, a.dp(68), a.dp(56));
    page.addView(card, -1, -2);
    a.space(page, 10);
    return card;
  }

  void row(LinearLayout page, JSONObject item) {
    String cat = item.optString("cat"),
        name = item.optString("name"),
        unit = item.optString("unit"),
        id = item.optString("id");
    int goal = item.optInt("goal", 1), have = totals.getOrDefault(id, 0);
    boolean finished = have >= goal;
    Map<String, Integer> history = new HashMap<>();
    for (String d : Library.goalDays(a.data, item)) history.put(d, 1);
    Progress p = new Progress(history, 1, today);
    String status;
    int tone;
    if (future) {
      status = "◷ Upcoming";
      tone = MUTED;
    } else if (finished) {
      status = "✓ Done";
      tone = GREEN;
    } else if (have > 0) {
      status = "◐ " + have + " of " + goal + " " + unit;
      tone = BLUE;
    } else if (p.current > 0 && !past) {
      status = "↗ " + p.current + "-day streak";
      tone = GREEN;
    } else if (a.data.totals(id).isEmpty()) {
      status = "✱ New";
      tone = PINK;
    } else {
      status = past ? "○ Missed" : "○ Not started";
      tone = MUTED;
    }
    LinearLayout card =
        shell(page, a.iconFor(cat), name, finished, status, tone, p.days, "" + goal, unit);
    View metric = card.getChildAt(card.getChildCount() - 1);
    metric.setContentDescription(name + " details");
    metric.setOnClickListener(
        v -> {
          if (cat.equals("habit")) a.habitDetails(item);
          else a.tools.editActivity(item);
        });
    card.setContentDescription(
        name + ", " + status + ", goal " + goal + " " + unit + ", tap to start, hold to edit");
    card.setOnClickListener(
        v -> {
          if (future) {
            a.fx(Sound.Fx.BWOMP);
            a.say("You can log this on " + format(day, "EEEE"));
          }
          else a.quick(item, null);
        });
    card.setOnLongClickListener(
        v -> {
          a.tools.editActivity(item);
          return true;
        });
  }

  /** A grouped daily routine (plan) shown as one habit. */
  void routine(LinearLayout page, JSONObject plan) {
    int[] s = steps(plan);
    boolean finished = s[1] > 0 && s[0] == s[1];
    // Days where every exercise in the routine reached its goal.
    Set<String> together = null;
    JSONArray ids = plan.optJSONArray("steps");
    for (int i = 0; i < ids.length(); i++) {
      JSONObject it = a.data.find(ids.optString(i));
      if (it == null || it.optBoolean("graduated")) continue;
      Set<String> d = Library.goalDays(a.data, it);
      if (together == null) together = new HashSet<>(d);
      else together.retainAll(d);
    }
    int days = together == null ? 0 : together.size();
    String status;
    int tone;
    if (future) {
      status = "◷ Upcoming";
      tone = MUTED;
    } else if (finished) {
      status = "✓ Routine done";
      tone = GREEN;
    } else if (s[0] > 0) {
      status = "◐ " + s[0] + " of " + s[1] + " exercises";
      tone = BLUE;
    } else {
      status = "▶ Routine · " + s[1] + " exercises";
      tone = GREEN;
    }
    LinearLayout card =
        shell(page, R.drawable.ic_fitness, plan.optString("name"), finished, status, tone, days,
            "" + s[1], "moves");
    Runnable open =
        () -> {
          a.planId = plan.optString("id");
          a.go("Plan");
        };
    card.getChildAt(card.getChildCount() - 1).setOnClickListener(v -> open.run());
    card.setContentDescription(plan.optString("name") + ", " + status + ", tap to start");
    card.setOnClickListener(
        v -> {
          if (future) {
            a.fx(Sound.Fx.BWOMP);
            a.say("You can start this on " + format(day, "EEEE"));
          }
          else a.tools.startPlan(plan, day);
        });
    card.setOnLongClickListener(
        v -> {
          open.run();
          return true;
        });
  }

  String category(String key) {
    return key.equals("habit")
        ? "Habit"
        : key.substring(0, 1).toUpperCase(Locale.ROOT) + key.substring(1);
  }

  void filter(String key) {
    a.filter = key;
    a.render();
  }

  void filters(View v) {
    PopupMenu p = new PopupMenu(a, v);
    for (String[] f : FILTERS)
      p.getMenu()
          .add(f[1])
          .setOnMenuItemClickListener(
              m -> {
                filter(f[0]);
                return true;
              });
    p.show();
  }

  void menu(View v) {
    PopupMenu p = new PopupMenu(a, v);
    Map<String, Runnable> actions = new LinkedHashMap<>();
    actions.put("Add activity", () -> a.tools.editActivity(null));
    actions.put("Timers", () -> a.go("Timers"));
    actions.put("My plans", () -> a.go("Plans"));
    actions.put("Activity log", () -> a.go("History"));
    actions.put("Daily momentum", this::momentum);
    actions.put("Workout library", () -> a.go("Plans"));
    for (Map.Entry<String, Runnable> e : actions.entrySet())
      p.getMenu()
          .add(e.getKey())
          .setOnMenuItemClickListener(
              m -> {
                e.getValue().run();
                return true;
              });
    p.show();
  }

  void momentum() {
    NativeScreen.Sheet sheet = a.new Sheet("Daily momentum");
    LinearLayout content = sheet.content;
    content.setGravity(Gravity.CENTER_HORIZONTAL);
    a.space(content, 8);
    boolean allDone = active > 0 && complete == active;
    content.addView(
        new Mascot(a, allDone ? Mascot.Mood.CHEER : complete > 0 ? Mascot.Mood.HAPPY : Mascot.Mood.WAVE, motion()),
        a.dp(120),
        a.dp(130));
    a.space(content, 8);
    TextView total = a.label(content, complete + " of " + active + " goals complete", 22, TEXT);
    total.setGravity(Gravity.CENTER);
    a.space(content, 6);
    TextView tip = a.scribble(Rewards.daily(today), 15, MUTED);
    tip.setGravity(Gravity.CENTER);
    content.addView(tip);
    a.space(content, 14);
    int days = Library.practiceDays(a.data);
    a.meter(content, days, AUTOMATIC, GREEN);
    a.space(content, 6);
    TextView all = a.label(content, days + " practice days in total", 13, MUTED);
    all.setGravity(Gravity.CENTER);
    sheet.button("Done", true, sheet::close);
    sheet.show();
  }

  /** Rounded speech bubble with a small tail pointing down-left at the mascot. */
  static final class Bubble extends Drawable {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final float radius, tail;

    Bubble(float radius, float tail, int color) {
      this.radius = radius;
      this.tail = tail;
      paint.setColor(color);
    }

    public void draw(Canvas c) {
      Rect b = getBounds();
      float left = b.left + tail;
      c.drawRoundRect(new RectF(left, b.top, b.right, b.bottom), radius, radius, paint);
      // Tail on the left edge, pointing down-left toward the mascot's mouth.
      float mid = b.top + b.height() * .58f;
      path.reset();
      path.moveTo(left + 1, mid - tail * .7f);
      path.lineTo(left + 1, mid + tail * .7f);
      path.lineTo(b.left, mid + tail * 1.2f);
      path.close();
      c.drawPath(path, paint);
    }

    public void setAlpha(int alpha) {
      paint.setAlpha(alpha);
    }

    public void setColorFilter(ColorFilter f) {
      paint.setColorFilter(f);
    }

    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }
}
