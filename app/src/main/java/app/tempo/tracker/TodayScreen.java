package app.tempo.tracker;

import static app.tempo.tracker.NativeScreen.*;
import static app.tempo.tracker.TempoData.*;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.JSONObject;

final class TodayScreen {
  final MainActivity a;
  final List<JSONObject> activities = new ArrayList<>();
  final Map<String, Integer> totals = new HashMap<>();
  final String today = today();
  int complete, active, width, height, capacity, pages;
  FrameLayout host;
  LinearLayout page;
  SwipeTiles grid;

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
      if (totals.getOrDefault(item.optString("id"), 0) >= item.optInt("goal", 1)) complete++;
      if (a.filter.equals("All") || a.filter.equals(item.optString("cat"))) activities.add(item);
    }
    host = new FrameLayout(a);
    a.body.addView(host, -1, -1);
    host.addOnLayoutChangeListener(
        (v, l, t, r, b, ol, ot, or, ob) -> {
          if (r - l != or - ol || b - t != ob - ot)
            host.post(
                () -> {
                  if (!host.isAttachedToWindow()) return;
                  width =
                      Math.round(host.getWidth() / a.getResources().getDisplayMetrics().density);
                  height =
                      Math.round(host.getHeight() / a.getResources().getDisplayMetrics().density);
                  build();
                });
        });
  }

  void build() {
    host.removeAllViews();
    page = a.column();
    host.addView(page, -1, -1);
    boolean shortView = height < 365;
    LinearLayout top = a.row(page);
    top.setGravity(Gravity.CENTER_VERTICAL);
    ImageView mark = new ImageView(a);
    mark.setImageResource(R.drawable.tempo);
    mark.setBackground(a.glass(22));
    mark.setClipToOutline(true);
    top.addView(mark, a.dp(38), a.dp(38));
    top.addView(new Space(a), a.dp(10), 1);
    LinearLayout greeting = a.column();
    a.flex(top, greeting);
    a.label(greeting, format(today, "EEE, MMM d"), 13, MUTED);
    a.label(greeting, "Today", 20, TEXT);
    Button menu = compactButton("•••", "Today options", () -> {});
    top.addView(menu, a.dp(48), a.dp(48));
    menu.setOnClickListener(v -> menu(menu));
    if (!shortView) {
      a.space(page, height > 650 ? 20 : 8);
      TextView headline =
          a.text("Ready for today’s\nchallenges?", height > 620 ? 36 : 29, TEXT, true);
      headline.setIncludeFontPadding(false);
      headline.setLetterSpacing(-.035f);
      page.addView(headline);
      a.space(page, 5);
      TextView progress =
          a.text(complete + " of " + active + " daily goals complete", 14, MUTED, false);
      page.addView(progress);
      progress.setOnClickListener(v -> momentum());
      a.space(page, height > 650 ? 24 : 15);
      LinearLayout filters = a.row(page);
      int gap = a.dp(width >= 380 ? 12 : 8);
      float availablePerFilter = (host.getWidth() - 3 * gap) / 4f;
      boolean usePicker =
          a.text("", 14, TEXT, true).getPaint().measureText("Reading") + a.dp(14)
              > availablePerFilter;
      if (usePicker) {
        Button picker = a.action("Filter · " + category(a.filter), false, () -> {});
        picker.setOnClickListener(v -> filters(picker));
        filters.addView(picker);
      } else
        for (String key : new String[] {"All", "habit", "fitness", "more"}) {
          boolean other = key.equals("more");
          boolean selected =
              key.equals(a.filter)
                  || (other && (a.filter.equals("reading") || a.filter.equals("health")));
          String label =
              key.equals("All")
                  ? "All"
                  : key.equals("habit")
                      ? "Habits"
                      : key.equals("fitness") ? "Fitness" : selected ? category(a.filter) : "More";
          Button b = a.action(label, selected, () -> {});
          if (!selected)
            b.setBackground(
                new RippleDrawable(ColorStateList.valueOf(0x22ffffff), a.glass(26), null));
          b.setTextSize(14);
          a.pad(b, 0, 0);
          b.setSingleLine(true);
          b.setOnClickListener(
              v -> {
                if (other) filters(b);
                else filter(key);
              });
          LinearLayout.LayoutParams chip = new LinearLayout.LayoutParams(0, -2, 1);
          if (filters.getChildCount() > 0) chip.setMarginStart(gap);
          filters.addView(b, chip);
        }
    }
    a.space(page, shortView ? 4 : 16);
    int columns = width > 590 ? 4 : 2;
    float scale = a.getResources().getConfiguration().fontScale;
    page.measure(
        View.MeasureSpec.makeMeasureSpec(host.getWidth(), View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    int gridPixels = host.getHeight() - page.getMeasuredHeight() - a.dp(40);
    int minimumTile = a.dp(50 + 46 * Math.max(1, scale));
    int rowCount = gridPixels >= minimumTile * 2 + a.dp(9) ? 2 : 1;
    boolean dense =
        (gridPixels - a.dp(9) * (rowCount - 1)) / rowCount < a.dp(134 * Math.max(1, scale));
    capacity = columns * rowCount;
    pages = Math.max(1, (activities.size() + 1 + capacity - 1) / capacity);
    if (a.tilePage == Integer.MAX_VALUE)
      a.tilePage = (Math.max(0, activities.size() - 1)) / capacity;
    a.tilePage = Math.max(0, Math.min(a.tilePage, pages - 1));
    grid = new SwipeTiles(a, this::turn);
    page.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
    for (int row = 0; row < rowCount; row++) {
      LinearLayout line = new LinearLayout(a);
      grid.addView(line, new LinearLayout.LayoutParams(-1, 0, 1));
      for (int col = 0; col < columns; col++) {
        int index = a.tilePage * capacity + row * columns + col;
        View tile =
            index < activities.size()
                ? tile(activities.get(index), dense)
                : index == activities.size() ? addTile() : new Space(a);
        if (col > 0) line.addView(new Space(a), a.dp(9), 1);
        line.addView(tile, new LinearLayout.LayoutParams(0, -1, 1));
      }
      if (row + 1 < rowCount) a.space(grid, 9);
    }
    LinearLayout controls = a.row(page);
    controls.setGravity(Gravity.CENTER);
    Button prev = compactButton("‹", "Previous activity page", () -> turn(-1)),
        next = compactButton("›", "Next activity page", () -> turn(1));
    prev.setEnabled(a.tilePage > 0);
    next.setEnabled(a.tilePage + 1 < pages);
    prev.setAlpha(prev.isEnabled() ? 1 : .35f);
    next.setAlpha(next.isEnabled() ? 1 : .35f);
    controls.addView(prev, a.dp(48), a.dp(40));
    StringBuilder dots = new StringBuilder();
    for (int i = 0; i < Math.min(pages, 8); i++) dots.append(i == a.tilePage ? "●  " : "○  ");
    TextView count =
        a.text(
            pages <= 8 ? dots.toString().trim() : (a.tilePage + 1) + " / " + pages,
            14,
            GREEN,
            false);
    count.setGravity(Gravity.CENTER);
    count.setContentDescription("Activity page " + (a.tilePage + 1) + " of " + pages);
    a.flex(controls, count);
    controls.addView(next, a.dp(48), a.dp(40));
    prev.setBackgroundColor(0);
    next.setBackgroundColor(0);
  }

  String category(String key) {
    return key.equals("habit")
        ? "Habit"
        : key.substring(0, 1).toUpperCase(Locale.ROOT) + key.substring(1);
  }

  Button compactButton(String title, String description, Runnable click) {
    Button b = a.action(title, false, click);
    b.setContentDescription(description);
    b.setTextSize(20);
    a.pad(b, 0, 0);
    return b;
  }

  void filter(String key) {
    a.filter = key;
    a.tilePage = 0;
    a.render();
  }

  void filters(View v) {
    PopupMenu p = new PopupMenu(a, v);
    for (String key : new String[] {"All", "habit", "fitness", "reading", "health"})
      p.getMenu()
          .add(category(key))
          .setOnMenuItemClickListener(
              m -> {
                filter(key);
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
    content.addView(Rewards.dailySprite(a), a.dp(70), a.dp(70));
    a.label(content, complete + " of " + active + " goals complete", 22, TEXT);
    a.label(content, Rewards.daily(today), 16, MUTED);
    new AlertDialog.Builder(a)
        .setTitle("Daily momentum")
        .setView(content)
        .setPositiveButton("Done", null)
        .show();
  }

  View tile(JSONObject item, boolean dense) {
    String cat = item.optString("cat"),
        name = item.optString("name"),
        unit = item.optString("unit"),
        id = item.optString("id");
    LinearLayout tile = a.column();
    a.pad(tile, 13, dense ? 6 : 13);
    tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x257f9d72), a.glass(19), null));
    LinearLayout icons = a.row(tile);
    ImageView glyph = new ImageView(a);
    glyph.setImageResource(a.iconFor(cat));
    glyph.setColorFilter(0xffe5ebdc);
    glyph.setBackground(a.glass(24));
    a.pad(glyph, 6, 6);
    icons.addView(glyph, a.dp(32), a.dp(32));
    a.flex(icons, new Space(a));
    Button detail =
        compactButton(
            "↗",
            name + " details",
            () -> {
              if (cat.equals("habit")) a.habitDetails(item);
              else a.tools.editActivity(item);
            });
    detail.setMinimumWidth(0);
    detail.setMinWidth(0);
    detail.setBackground(
        new android.graphics.drawable.InsetDrawable(
            new RippleDrawable(ColorStateList.valueOf(0x22ffffff), a.glass(22), null),
            a.dp(5),
            a.dp(2),
            a.dp(5),
            a.dp(2)));
    icons.addView(detail, a.dp(42), a.dp(36));
    tile.addView(new Space(a), new LinearLayout.LayoutParams(1, 0, 1));
    TextView title = a.label(tile, name, 19, TEXT);
    title.setMaxLines(1);
    title.setEllipsize(TextUtils.TruncateAt.END);
    String amount = totals.getOrDefault(id, 0) + " / " + item.optInt("goal", 1) + " " + unit;
    TextView metric = a.label(tile, amount, 15, 0xffd9dfd7);
    metric.setSingleLine();
    metric.setEllipsize(TextUtils.TruncateAt.END);
    if (cat.equals("habit") && !dense) {
      TextView streak = a.label(tile, a.progress(item).current + " day streak", 13, GREEN);
      streak.setSingleLine();
    }
    tile.setContentDescription(name + ", " + amount + ", tap to log");
    tile.setOnClickListener(v -> a.quick(item, null));
    tile.setOnLongClickListener(
        v -> {
          a.tools.editActivity(item);
          return true;
        });
    return tile;
  }

  View addTile() {
    LinearLayout tile = a.column();
    tile.setGravity(Gravity.CENTER);
    tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff), a.glass(19), null));
    TextView plus = a.label(tile, "＋", 28, TEXT);
    plus.setGravity(Gravity.CENTER);
    TextView label = a.label(tile, "Add activity", 15, MUTED);
    label.setGravity(Gravity.CENTER);
    tile.setOnClickListener(v -> a.tools.editActivity(null));
    return tile;
  }

  void turn(int delta) {
    int next = Math.max(0, Math.min(pages - 1, a.tilePage + delta));
    if (next == a.tilePage) return;
    a.tilePage = next;
    build();
    if (a.data.state.optBoolean("motion", true)) {
      grid.setTranslationX(a.dp(15) * delta);
      grid.animate().translationX(0).setDuration(150);
    }
  }
}
