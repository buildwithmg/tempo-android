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
import org.json.JSONObject;

final class TodayScreen {
  static final String[][] FILTERS = {
    {"All", "All"}, {"habit", "Habits"}, {"fitness", "Fitness"}, {"reading", "Reading"},
    {"health", "Health"}, {"focus", "Focus"}
  };
  final MainActivity a;
  final List<JSONObject> activities = new ArrayList<>();
  final Map<String, Integer> totals = new HashMap<>();
  final String today = today();
  int complete, active;

  TodayScreen(MainActivity a) {
    this.a = a;
  }

  void attach() {
    a.day = today;
    for (JSONObject log : a.data.logs(today, offset(today, 1), null)) {
      String id = log.optString("id");
      totals.put(id, totals.getOrDefault(id, 0) + log.optInt("v"));
    }
    for (JSONObject item : a.data.items()) {
      if (item.optBoolean("graduated")) continue;
      active++;
      if (done(item)) complete++;
      if (a.filter.equals("All") || a.filter.equals(item.optString("cat"))) activities.add(item);
    }
    // Open goals first, finished ones sink to the bottom like a checked list.
    Collections.sort(activities, (x, y) -> Boolean.compare(done(x), done(y)));
    LinearLayout page = a.body;
    header(page);
    a.space(page, 14);
    week(page);
    a.space(page, 10);
    buddy(page);
    a.space(page, 8);
    LinearLayout heading = a.row(page);
    TextView title = a.text("Today’s habits", 20, TEXT, true);
    title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    a.flex(heading, title);
    TextView count = a.text(complete + " / " + active + " done", 14, MUTED, false);
    count.setOnClickListener(v -> momentum());
    heading.addView(count);
    a.space(page, 10);
    chips(page);
    a.space(page, 12);
    if (activities.isEmpty()) {
      TextView none =
          a.label(
              page,
              a.filter.equals("All")
                  ? "Nothing planned yet. Tap “New habit” to add your first one."
                  : "No " + category(a.filter).toLowerCase(Locale.getDefault()) + " activities yet.",
              15,
              MUTED);
      none.setGravity(Gravity.CENTER);
      none.setPadding(0, a.dp(18), 0, a.dp(18));
    }
    for (JSONObject item : activities) row(page, item);
  }

  boolean done(JSONObject item) {
    return totals.getOrDefault(item.optString("id"), 0) >= item.optInt("goal", 1);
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

  /** Seven-day strip with today as a dark capsule, days that met a goal tinted green. */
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
      boolean now = i == 0, met = achieved.contains(date);
      LinearLayout cell = a.column();
      cell.setGravity(Gravity.CENTER_HORIZONTAL);
      a.pad(cell, 0, 8);
      String dow = format(date, "EE").toUpperCase(Locale.getDefault());
      TextView name = a.text(dow.substring(0, Math.min(2, dow.length())), 12, now ? 0xffffffff : MUTED, true);
      name.setGravity(Gravity.CENTER);
      cell.addView(name);
      cell.addView(new Space(a), 1, a.dp(6));
      TextView num = a.text(format(date, "d"), 15, now ? 0xffffffff : i > 0 ? MUTED : TEXT, true);
      num.setGravity(Gravity.CENTER);
      if (met && !now) num.setBackground(a.surface(0xffe1e8c6, 18));
      cell.addView(num, a.dp(34), a.dp(34));
      if (now) cell.setBackground(a.surface(INK, 26));
      cell.setContentDescription(
          format(date, "EEEE, MMM d") + (met ? ", goal met" : "") + (now ? ", today" : ""));
      if (i < 0) {
        cell.setBackground(
            new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), null, a.surface(0xffffffff, 26)));
        cell.setOnClickListener(
            v -> {
              a.day = date;
              a.go("History");
            });
      }
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
      lp.setMargins(a.dp(2), 0, a.dp(2), 0);
      strip.addView(cell, lp);
    }
  }

  /** Mascot with a handwritten speech bubble carrying today's nudge. */
  void buddy(LinearLayout page) {
    boolean motion =
        a.data.state.optBoolean("motion", true)
            && Settings.Global.getFloat(a.getContentResolver(), "animator_duration_scale", 1) > 0;
    boolean allDone = active > 0 && complete == active;
    FrameLayout scene = new FrameLayout(a);
    page.addView(scene, -1, a.dp(172));
    Mascot mascot = new Mascot(a, allDone || complete > 0, motion);
    mascot.setContentDescription("Daily momentum");
    mascot.setOnClickListener(v -> momentum());
    scene.addView(mascot, new FrameLayout.LayoutParams(a.dp(136), a.dp(136), Gravity.BOTTOM | Gravity.START));
    String note =
        allDone
            ? "Good job! Every goal is done today."
            : complete > 0
                ? complete + " down, " + (active - complete) + " to go. Keep it rolling!"
                : Rewards.daily(today).split("\\. ")[0] + ".";
    TextView bubble = a.scribble(note, 14, TEXT);
    bubble.setGravity(Gravity.CENTER_VERTICAL);
    bubble.setPadding(a.dp(30), a.dp(14), a.dp(18), a.dp(26));
    bubble.setBackground(new Bubble(a.dp(26), a.dp(12), 0xffeceedd));
    bubble.setMaxLines(4);
    bubble.setEllipsize(TextUtils.TruncateAt.END);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP | Gravity.END);
    lp.setMargins(a.dp(104), a.dp(4), 0, 0);
    scene.addView(bubble, lp);
    if (motion) {
      bubble.setScaleX(.85f);
      bubble.setScaleY(.85f);
      bubble.setAlpha(0);
      bubble.setPivotX(0);
      bubble.setPivotY(a.dp(60));
      bubble.animate().scaleX(1).scaleY(1).alpha(1).setStartDelay(120).setDuration(260).start();
    }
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
      chip.setOnClickListener(v -> filter(f[0]));
      chip.setContentDescription(f[1] + (selected ? ", selected" : " filter"));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, a.dp(38));
      lp.setMarginEnd(a.dp(8));
      line.addView(chip, lp);
    }
  }

  /** List row in the style of a checklist card: icon, name, status, divider, goal. */
  void row(LinearLayout page, JSONObject item) {
    String cat = item.optString("cat"),
        name = item.optString("name"),
        unit = item.optString("unit"),
        id = item.optString("id");
    int goal = item.optInt("goal", 1), have = totals.getOrDefault(id, 0);
    boolean finished = have >= goal;
    LinearLayout card = new LinearLayout(a);
    card.setGravity(Gravity.CENTER_VERTICAL);
    card.setPadding(a.dp(14), a.dp(14), a.dp(6), a.dp(14));
    card.setBackground(
        new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), a.glass(20), null));
    ImageView glyph = new ImageView(a);
    glyph.setImageResource(a.iconFor(cat));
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
    String status;
    int tone;
    if (finished) {
      status = "✓ Done";
      tone = GREEN;
    } else if (have > 0) {
      status = "◐ " + have + " of " + goal + " " + unit;
      tone = BLUE;
    } else if (cat.equals("habit") && a.progress(item).current > 0) {
      status = "↗ " + a.progress(item).current + "-day streak";
      tone = GREEN;
    } else if (a.data.totals(id).isEmpty()) {
      status = "✱ New";
      tone = PINK;
    } else {
      status = "○ Not started";
      tone = MUTED;
    }
    TextView state = a.text(status, 13, tone, false);
    state.setSingleLine();
    state.setEllipsize(TextUtils.TruncateAt.END);
    copy.addView(state);
    View divider = new View(a);
    divider.setBackgroundColor(0x1a1e211c);
    LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(a.dp(1), a.dp(40));
    line.setMargins(a.dp(10), 0, 0, 0);
    card.addView(divider, line);
    LinearLayout metric = a.column();
    metric.setGravity(Gravity.CENTER);
    TextView big = a.text("" + goal, 18, finished ? MUTED : TEXT, true);
    big.setGravity(Gravity.CENTER);
    TextView small = a.text(unit, 12, MUTED, false);
    small.setGravity(Gravity.CENTER);
    small.setSingleLine();
    small.setEllipsize(TextUtils.TruncateAt.END);
    metric.addView(big);
    metric.addView(small);
    metric.setBackground(
        new RippleDrawable(ColorStateList.valueOf(0x223f9a4e), null, a.surface(0xffffffff, 16)));
    metric.setContentDescription(name + " details");
    metric.setOnClickListener(
        v -> {
          if (cat.equals("habit")) a.habitDetails(item);
          else a.tools.editActivity(item);
        });
    card.addView(metric, a.dp(68), a.dp(52));
    card.setContentDescription(name + ", " + status + ", goal " + goal + " " + unit + ", tap to log");
    card.setOnClickListener(v -> a.quick(item, null));
    card.setOnLongClickListener(
        v -> {
          a.tools.editActivity(item);
          return true;
        });
    page.addView(card, -1, -2);
    a.space(page, 10);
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
    actions.put("Filter activities", () -> filters(v));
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
    LinearLayout content = a.column();
    a.pad(content, 22, 14);
    content.setGravity(Gravity.CENTER_HORIZONTAL);
    content.addView(Rewards.dailySprite(a), a.dp(70), a.dp(70));
    a.space(content, 8);
    a.label(content, complete + " of " + active + " goals complete", 22, TEXT);
    a.space(content, 4);
    content.addView(a.scribble(Rewards.daily(today), 15, MUTED));
    new AlertDialog.Builder(a)
        .setTitle("Daily momentum")
        .setView(content)
        .setPositiveButton("Done", null)
        .show();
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
      path.reset();
      float bottom = b.bottom - tail;
      path.addRoundRect(
          new RectF(b.left + tail, b.top, b.right, bottom), radius, radius, Path.Direction.CW);
      float x = b.left + tail + radius * .5f;
      path.moveTo(x, bottom - radius * .5f);
      path.lineTo(b.left, b.bottom);
      path.lineTo(x + tail * 2.4f, bottom - 1);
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
