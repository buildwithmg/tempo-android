package app.tempo.tracker;

import static app.tempo.tracker.NativeScreen.*;
import static app.tempo.tracker.TempoData.*;

import android.view.Gravity;
import android.widget.*;
import java.util.*;
import org.json.*;

final class History {
  static void calendar(MainActivity a) {
    String day = a.day;
    Calendar c = date(day);
    c.set(Calendar.DAY_OF_MONTH, 1);
    String first = key(c);
    LinearLayout panel = a.card(a.body);
    panel.setBackground(a.glass(22));
    LinearLayout title = a.row(panel);
    Button back = arrow(a, "‹", "Previous month", () -> {
      a.day = move(day, Calendar.MONTH, -1);
      a.render();
    });
    title.addView(back, a.dp(44), a.dp(44));
    TextView month = a.text(format(day, "MMMM yyyy"), 21, TEXT, true);
    month.setGravity(Gravity.CENTER);
    a.flex(title, month);
    Button ahead = arrow(a, "›", "Next month", () -> {
      a.day = move(day, Calendar.MONTH, 1);
      a.render();
    });
    title.addView(ahead, a.dp(44), a.dp(44));
    if (!day.equals(today())) {
      month.setOnClickListener(v -> {
        a.day = today();
        a.render();
      });
      month.setContentDescription(format(day, "MMMM yyyy") + ", tap to return to today");
    }
    a.space(panel, 10);
    String start = offset(first, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7));
    LinearLayout hdr = a.row(panel);
    for (int i = 0; i < 7; i++) {
      TextView w = a.text(format(offset(start, i), "EEEEE").substring(0, 1), 14, MUTED, true);
      w.setGravity(Gravity.CENTER);
      a.flex(hdr, w);
    }
    Map<String, Integer> logged = a.data.totals(null);
    String end = move(first, Calendar.MONTH, 1);
    Progress overall = new Progress(logged, 1, today());
    if (overall.current >= 2) {
      a.space(panel, 4);
      TextView flame = a.text("🔥 " + overall.current + "-day streak · Best " + overall.best, 14, 0xffe8590c, true);
      flame.setGravity(Gravity.CENTER);
      panel.addView(flame);
    }
    String week = start;
    while (week.compareTo(end) < 0) {
      LinearLayout r = a.row(panel);
      for (int i = 0; i < 7; i++) {
        String d = offset(week, i);
        boolean marked = logged.containsKey(d), selected = d.equals(day);
        // Days that sit in a run of two or more active days get a flame.
        boolean fire = marked && (logged.containsKey(offset(d, -1)) || logged.containsKey(offset(d, 1)));
        Button b =
            a.action(
                Integer.parseInt(d.substring(8)) + (fire ? "🔥" : marked ? "•" : ""),
                selected,
                () -> {
                  a.day = d;
                  a.render();
                });
        a.pad(b, 0, 0);
        b.setTextSize(14);
        if (!d.substring(0, 7).equals(day.substring(0, 7))) b.setAlpha(.55f);
        b.setContentDescription(format(d, "MMMM d") + (fire ? ", on a streak" : marked ? ", has activity" : ""));
        a.flex(r, b);
      }
      week = offset(week, 7);
    }
    a.section(format(day, "EEE, MMM d"));
    if (day.compareTo(today()) <= 0)
      a.btn(
          a.body,
          "＋ Log for this date",
          false,
          () -> {
            List<JSONObject> items = a.tools.active();
            List<String> names = new ArrayList<>();
            for (JSONObject it : items) names.add(it.optString("name"));
            a.pick("Log for " + format(day, "EEE, MMM d"), names, index -> a.quick(items.get(index), null));
          });
    a.history(a.data.logs(day, offset(day, 1), null));
  }

  static Button arrow(MainActivity a, String glyph, String description, Runnable click) {
    Button b = a.action(glyph, false, click);
    b.setTextSize(20);
    a.pad(b, 0, 0);
    b.setMinimumWidth(0);
    b.setMinWidth(0);
    b.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x223f9a4e), a.surface(BG, 22), null));
    b.setContentDescription(description);
    return b;
  }

  static String start(String key, String gran) {
    Calendar c = date(key);
    if (gran.equals("Monthly")) c.set(Calendar.DAY_OF_MONTH, 1);
    if (gran.equals("Weekly")) c.add(Calendar.DATE, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7));
    return key(c);
  }

  static String shiftPeriod(String d, String p, int dir) {
    return p.equals("Monthly")
        ? move(d, Calendar.MONTH, dir)
        : offset(d, dir * (p.equals("Weekly") ? 7 : 1));
  }

  static void insights(MainActivity a) {
    LinearLayout tabs = a.row(a.body);
    for (String p : new String[] {"Daily", "Weekly", "Monthly"})
      a.flex(
          tabs,
          a.action(
              p,
              a.period.equals(p),
              () -> {
                a.period = p;
                a.render();
              }));
    a.space(a.body, 8);
    List<JSONObject> items = a.data.items();
    items.add(focus());
    List<String> names = new ArrayList<>();
    int sel = -1;
    for (int i = 0; i < items.size(); i++) {
      names.add(items.get(i).optString("name"));
      if (items.get(i).optString("id").equals(a.metric)) sel = i;
    }
    // The chosen activity may have been deleted since; fall back to the first one.
    if (sel < 0) {
      sel = 0;
      a.metric = items.get(0).optString("id");
    }
    Spinner selector = a.choices(a.body, "Activity", names, sel);
    selector.setOnItemSelectedListener(
        new android.widget.AdapterView.OnItemSelectedListener() {
          public void onNothingSelected(AdapterView<?> v) {}

          public void onItemSelected(AdapterView<?> v, android.view.View w, int i, long l) {
            String id = items.get(i).optString("id");
            if (!id.equals(a.metric)) {
              a.metric = id;
              a.render();
            }
          }
        });
    String s = start(a.anchor, a.period),
        e = shiftPeriod(s, a.period, 1),
        prev = shiftPeriod(s, a.period, -1);
    a.space(a.body, 16);
    LinearLayout range = a.row(a.body);
    a.btn(
        range,
        "‹",
        false,
        () -> {
          a.anchor = prev;
          a.render();
        });
    TextView date =
        a.text(
            a.period.equals("Monthly")
                ? format(s, "MMMM yyyy")
                : format(s, "MMM d")
                    + (a.period.equals("Weekly")
                        ? " – " + format(offset(e, -1), "MMM d, yyyy")
                        : ", " + format(s, "yyyy")),
            16,
            TEXT,
            true);
    date.setGravity(Gravity.CENTER);
    a.flex(range, date);
    a.btn(
        range,
        "›",
        false,
        () -> {
          a.anchor = e;
          a.render();
        });
    timeSpent(a, s, e, prev);
    List<JSONObject> logs = a.data.logs(s, e, a.metric), past = a.data.logs(prev, s, a.metric);
    Map<String, Integer> sums = a.data.totals(a.metric);
    int total = 0, best = 0, before = 0, oldBest = 0;
    for (JSONObject l : logs) {
      total += l.optInt("v");
      best = Math.max(best, l.optInt("v"));
    }
    for (JSONObject l : past) {
      before += l.optInt("v");
      oldBest = Math.max(oldBest, l.optInt("v"));
    }
    String unit = a.data.find(a.metric).optString("unit");
    a.space(a.body, 16);
    LinearLayout chart = a.card(a.body);
    a.label(chart, total + " " + unit, 28, GREEN);
    a.label(chart, "Period total · " + change(total - before, past, logs, unit), 14, MUTED);
    a.space(chart, 16);
    if (!logs.isEmpty()) {
      HorizontalScrollView sv = new HorizontalScrollView(a);
      chart.addView(sv);
      LinearLayout bars = new LinearLayout(a);
      sv.addView(bars);
      bars.setGravity(Gravity.BOTTOM);
      List<Integer> vals = new ArrayList<>();
      List<String> tags = new ArrayList<>();
      if (a.period.equals("Daily")) {
        for (JSONObject l : logs) {
          vals.add(l.optInt("v"));
          tags.add("#" + vals.size());
        }
      } else
        for (String d = s; d.compareTo(e) < 0; d = offset(d, 1)) {
          vals.add(sums.getOrDefault(d, 0));
          tags.add(format(d, a.period.equals("Weekly") ? "EEE" : "d"));
        }
      int max = Math.max(1, Collections.max(vals));
      for (int i = 0; i < vals.size(); i++) {
        LinearLayout col = a.column();
        col.setGravity(Gravity.CENTER);
        bars.addView(col, a.dp(39), -2);
        a.label(col, "" + vals.get(i), 12, TEXT);
        android.view.View bar = new android.view.View(a);
        bar.setBackground(a.surface(GREEN, 4));
        col.addView(bar, a.dp(14), a.dp(2 + 64f * vals.get(i) / max));
        a.label(col, tags.get(i), 12, MUTED);
      }
    } else a.label(chart, "No entries this period", 15, MUTED);
    a.space(a.body, 4);
    LinearLayout stats = a.card(a.body);
    a.label(stats, "Best entry   " + best + " " + unit, 19, TEXT);
    a.label(stats, change(best - oldBest, past, logs, unit), 14, MUTED);
    a.space(stats, 12);
    a.label(
        stats,
        "Best day   " + (sums.isEmpty() ? 0 : Collections.max(sums.values())) + " " + unit,
        17,
        TEXT);
    a.space(stats, 8);
    a.label(
        stats,
        "Active streak   " + new Progress(a.data.totals(null), 1, today()).current + " days",
        17,
        TEXT);
    a.section("Entries");
    a.history(logs);
  }

  static String hm(int minutes) {
    return minutes >= 60
        ? minutes / 60 + " h" + (minutes % 60 > 0 ? " " + minutes % 60 + " m" : "")
        : minutes + " min";
  }

  /** Where the time went in this period, for every activity measured in minutes or seconds. */
  static void timeSpent(MainActivity a, String s, String e, String prev) {
    Map<String, Integer> now = new HashMap<>(), before = new HashMap<>();
    List<JSONObject> items = new ArrayList<>(a.data.items());
    items.add(focus());
    Map<String, JSONObject> byId = new HashMap<>();
    for (JSONObject it : items)
      if (it.optString("unit").equals("min") || it.optString("unit").equals("sec"))
        byId.put(it.optString("id"), it);
    for (JSONObject l : a.data.logs(s, e, null)) {
      JSONObject it = byId.get(l.optString("id"));
      if (it != null) now.merge(it.optString("id"), l.optInt("v"), Integer::sum);
    }
    for (JSONObject l : a.data.logs(prev, s, null)) {
      JSONObject it = byId.get(l.optString("id"));
      if (it != null) before.merge(it.optString("id"), l.optInt("v"), Integer::sum);
    }
    List<String[]> rows = new ArrayList<>();
    int total = 0, totalBefore = 0, max = 1;
    for (Map.Entry<String, JSONObject> en : byId.entrySet()) {
      boolean sec = en.getValue().optString("unit").equals("sec");
      int m = now.getOrDefault(en.getKey(), 0), b = before.getOrDefault(en.getKey(), 0);
      if (sec) {
        m = Math.round(m / 60f);
        b = Math.round(b / 60f);
      }
      total += m;
      totalBefore += b;
      if (m > 0) {
        rows.add(new String[] {en.getValue().optString("name"), "" + m});
        max = Math.max(max, m);
      }
    }
    Collections.sort(rows, (x, y) -> Integer.parseInt(y[1]) - Integer.parseInt(x[1]));
    a.space(a.body, 16);
    LinearLayout card = a.card(a.body);
    TextView title = a.label(card, "Time spent", 18, TEXT);
    title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
    a.label(card, hm(total), 28, GREEN);
    int delta = total - totalBefore;
    a.label(
        card,
        totalBefore == 0 && total == 0
            ? "Start a time-tracked activity to see where your hours go."
            : (delta == 0 ? "Same as" : (delta > 0 ? "+" : "−") + hm(Math.abs(delta)) + " vs")
                + " the previous " + (a.period.equals("Daily") ? "day" : a.period.equals("Weekly") ? "week" : "month"),
        14,
        MUTED);
    for (String[] r : rows) {
      a.space(card, 12);
      LinearLayout line = a.row(card);
      a.flex(line, a.text(r[0], 15, TEXT, false));
      line.addView(a.text(hm(Integer.parseInt(r[1])), 15, TEXT, true));
      a.space(card, 6);
      a.meter(card, Integer.parseInt(r[1]), max, GREEN);
    }
  }

  static String change(int delta, List<JSONObject> before, List<JSONObject> now, String unit) {
    return before.isEmpty() || now.isEmpty()
        ? "No comparison yet"
        : (delta > 0 ? "+" : "") + delta + " " + unit + " vs previous period";
  }
}
