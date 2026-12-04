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
    panel.setBackground(a.surface(0xff384a30, 22));
    LinearLayout title = a.row(panel);
    a.flex(title, a.text(format(day, "MMMM yyyy"), 23, TEXT, true));
    a.btn(
        title,
        "Today",
        false,
        () -> {
          a.day = today();
          a.render();
        });
    LinearLayout arrows = a.row(panel);
    a.flex(
        arrows,
        a.action(
            "‹  Month",
            false,
            () -> {
              a.day = move(day, Calendar.MONTH, -1);
              a.render();
            }));
    a.flex(
        arrows,
        a.action(
            "Month  ›",
            false,
            () -> {
              a.day = move(day, Calendar.MONTH, 1);
              a.render();
            }));
    String start = offset(first, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7));
    LinearLayout hdr = a.row(panel);
    for (int i = 0; i < 7; i++) {
      TextView w = a.text(format(offset(start, i), "EEEEE").substring(0, 1), 14, MUTED, true);
      w.setGravity(Gravity.CENTER);
      a.flex(hdr, w);
    }
    Map<String, Integer> logged = a.data.totals(null);
    String end = move(first, Calendar.MONTH, 1);
    String week = start;
    while (week.compareTo(end) < 0) {
      LinearLayout r = a.row(panel);
      for (int i = 0; i < 7; i++) {
        String d = offset(week, i);
        boolean marked = logged.containsKey(d), selected = d.equals(day);
        Button b =
            a.action(
                Integer.parseInt(d.substring(8)) + (marked ? "•" : ""),
                selected,
                () -> {
                  a.day = d;
                  a.render();
                });
        a.pad(b, 0, 0);
        b.setTextSize(14);
        if (!d.substring(0, 7).equals(day.substring(0, 7))) b.setAlpha(.55f);
        b.setContentDescription(format(d, "MMMM d") + (marked ? ", has activity" : ""));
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
            String[] names = new String[items.size()];
            for (int i = 0; i < items.size(); i++) names[i] = items.get(i).optString("name");
            new android.app.AlertDialog.Builder(a)
                .setTitle("Choose activity")
                .setItems(names, (dlg, index) -> a.quick(items.get(index), null))
                .show();
          });
    a.history(a.data.logs(day, offset(day, 1), null));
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
    a.label(a.body, "Insights", 30, TEXT);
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
    List<JSONObject> items = a.data.items();
    items.add(focus());
    List<String> names = new ArrayList<>();
    int sel = 0;
    for (int i = 0; i < items.size(); i++) {
      names.add(items.get(i).optString("name"));
      if (items.get(i).optString("id").equals(a.metric)) sel = i;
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
    LinearLayout chart = a.card(a.body);
    a.label(chart, total + " " + unit, 28, GREEN);
    a.label(chart, "Period total · " + change(total - before, past, logs, unit), 14, MUTED);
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
    LinearLayout stats = a.card(a.body);
    a.label(stats, "Best entry   " + best + " " + unit, 19, TEXT);
    a.label(stats, change(best - oldBest, past, logs, unit), 14, MUTED);
    a.label(
        stats,
        "Best day   " + (sums.isEmpty() ? 0 : Collections.max(sums.values())) + " " + unit,
        17,
        TEXT);
    a.label(
        stats,
        "Active streak   " + new Progress(a.data.totals(null), 1, today()).current + " days",
        17,
        TEXT);
    a.section("Entries");
    a.history(logs);
  }

  static String change(int delta, List<JSONObject> before, List<JSONObject> now, String unit) {
    return before.isEmpty() || now.isEmpty()
        ? "No comparison yet"
        : (delta > 0 ? "+" : "") + delta + " " + unit + " vs previous period";
  }
}
