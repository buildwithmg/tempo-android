package app.tempo.tracker;

import static app.tempo.tracker.TempoData.*;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.hardware.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

public class MainActivity extends NativeScreen implements SensorEventListener {
  TempoData data;
  String page = "Today",
      day = today(),
      metric = "push",
      period = "Weekly",
      anchor = today(),
      planId,
      filter = "All";
  int tilePage, rewardCount;
  View reward;
  boolean ready, visible;
  ToneGenerator tone;
  final Handler handler = new Handler(Looper.getMainLooper());
  NativeTimer timer;
  ActivityTools tools;
  SensorManager sensors;
  Sensor gyro;
  static final int[] ICONS = {
    R.drawable.ic_home, R.drawable.ic_calendar, R.drawable.ic_insights, R.drawable.ic_settings
  };
  static final String[] PAGES = {"Today", "Calendar", "Insights", "Settings"};

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().setStatusBarColor(BG);
    getWindow().setNavigationBarColor(BG);
    sensors = getSystemService(SensorManager.class);
    gyro = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    data = new TempoData(this);
    timer = new NativeTimer(this);
    tools = new ActivityTools(this);
    if (b != null) {
      page = b.getString("page", "Today");
      day = b.getString("day", today());
      tilePage = b.getInt("tile");
      planId = b.getString("plan");
    }
    if (data.state != null) {
      start();
      return;
    }
    try {
      PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
      if (info.firstInstallTime == info.lastUpdateTime) {
        initialize(null);
        return;
      }
    } catch (PackageManager.NameNotFoundException ignored) {
    }
    migrate();
  }

  void migrate() {
    layout();
    label(body, "Bringing your history into Tempo…", 22, TEXT);
    LegacyImport.read(
        this,
        new LegacyImport.Result() {
          public void done(JSONObject legacy) {
            initialize(legacy);
          }

          public void failed() {
            migrationError();
          }
        });
  }

  void initialize(JSONObject legacy) {
    try {
      data.initialize(legacy);
      start();
    } catch (JSONException e) {
      migrationError();
    }
  }

  void migrationError() {
    layout();
    label(body, "Your previous tracker data could not be imported.", 20, TEXT);
    btn(body, "Retry import", true, this::migrate);
  }

  void start() {
    ready = true;
    syncWater();
    render();
    openReminder();
  }

  void syncWater() {
    try {
      JSONArray entries = new JSONArray(WaterActions.logs(this));
      if (entries.length() == 0) return;
      android.database.sqlite.SQLiteDatabase db = data.getWritableDatabase();
      db.beginTransaction();
      try {
        for (JSONObject e : rows(entries)) data.insert(e);
        db.setTransactionSuccessful();
      } finally {
        db.endTransaction();
      }
    } catch (JSONException ignored) {
    }
  }

  final SharedPreferences.OnSharedPreferenceChangeListener listener =
      (p, k) -> {
        if (ready && k != null && k.startsWith(WaterActions.LOG)) {
          syncWater();
          if (!timer.running()) render();
        }
      };

  @Override
  protected void onStart() {
    super.onStart();
    WaterActions.store(this).registerOnSharedPreferenceChangeListener(listener);
  }

  @Override
  protected void onStop() {
    WaterActions.store(this).unregisterOnSharedPreferenceChangeListener(listener);
    super.onStop();
  }

  @Override
  protected void onResume() {
    super.onResume();
    visible = true;
    if (ready) {
      syncWater();
      render();
      openReminder();
    }
  }

  @Override
  protected void onPause() {
    visible = false;
    handler.removeCallbacks(timer.tick);
    sensors.unregisterListener(this);
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    if (tone != null) tone.release();
    super.onDestroy();
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("page", page);
    b.putString("day", day);
    b.putInt("tile", tilePage);
    b.putString("plan", planId);
  }

  @Override
  public void onSensorChanged(SensorEvent e) {
    timer.motion(e);
  }

  @Override
  public void onAccuracyChanged(Sensor s, int n) {}

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    if (ready) openReminder();
  }

  void openReminder() {
    Intent i = getIntent();
    if (timer.running() || !"app.tempo.OPEN".equals(i.getAction()) || i.getData() == null) return;
    String id = i.getData().getSchemeSpecificPart();
    i.setAction(null);
    JSONObject a = data.find(id);
    if (a == null) return;
    if (a.has("steps")) {
      planId = id;
      go("Plan");
    } else if (!a.optBoolean("graduated")) {
      go("Today");
      if ("check".equals(a.optString("mode")))
        confirm(a.optString("name"), "Log this check-in?", "Check in", () -> quick(a, null));
      else quick(a, null);
    }
  }

  @Override
  public void onBackPressed() {
    if (ready && timer.running()) {
      timer.askEnd();
      return;
    }
    if (!page.equals("Today")) {
      go("Today");
      return;
    }
    super.onBackPressed();
  }

  void chime() {
    if (!data.state.optBoolean("sound", true)) return;
    try {
      if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 18);
      tone.startTone(ToneGenerator.TONE_PROP_ACK, 85);
    } catch (RuntimeException ignored) {
    }
  }

  void go(String next) {
    page = next;
    if (next.equals("Today")) day = today();
    render();
  }

  void render() {
    if (!ready || isFinishing()) return;
    if (timer.running()) {
      timer.screen();
      return;
    }
    handler.removeCallbacks(timer.tick);
    sensors.unregisterListener(this);
    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    getWindow().getDecorView().setSystemUiVisibility(0);
    layout();
    LinearLayout top = row(body);
    TextView brand = text("Ⅲ   tempo.", 24, GREEN, true);
    flex(top, brand);
    btn(top, "Timers", false, () -> go("Timers"));
    space(body, 12);
    switch (page) {
      case "Calendar":
        History.calendar(this);
        break;
      case "Insights":
        History.insights(this);
        break;
      case "Settings":
        tools.settings();
        break;
      case "Timers":
        tools.timers();
        break;
      case "Plans":
        tools.plans();
        break;
      case "Plan":
        tools.plan();
        break;
      case "Graduated":
        tools.graduated();
        break;
      case "History":
        history(data.logs(day, offset(day, 1), null));
        break;
      default:
        home();
    }
    for (int i = 0; i < PAGES.length; i++) {
      String name = PAGES[i];
      boolean active = page.equals(name);
      LinearLayout cell = column();
      cell.setGravity(Gravity.CENTER);
      flex(nav, cell);
      ImageButton b = new ImageButton(this);
      b.setImageResource(ICONS[i]);
      b.setColorFilter(active ? DEEP : GREEN);
      pad(b, 11, 11);
      b.setContentDescription(name);
      b.setBackground(
          new RippleDrawable(
              ColorStateList.valueOf(0x5577a05a), surface(active ? GREEN : CARD, 21), null));
      b.setOnClickListener(v -> go(name));
      cell.addView(b, dp(60), dp(60));
      TextView caption = text(name, 12, active ? GREEN : MUTED, false);
      caption.setGravity(Gravity.CENTER);
      cell.addView(caption);
      cell.setOnClickListener(v -> go(name));
    }
  }

  void history(List<JSONObject> logs) {
    if (logs.isEmpty()) label(body, "No entries yet.", 15, MUTED);
    for (int i = logs.size() - 1; i >= 0; i--) {
      JSONObject log = logs.get(i), a = data.find(log.optString("id"));
      if (a == null) continue;
      LinearLayout c = card(body);
      label(
          c,
          a.optString("name") + "   ·   " + log.optInt("v") + " " + a.optString("unit"),
          17,
          TEXT);
      label(
          c,
          log.optString("day")
              + "   "
              + android.text.format.DateFormat.getTimeFormat(this)
                  .format(new Date(log.optLong("at"))),
          13,
          MUTED);
    }
  }

  int iconFor(String cat) {
    switch (cat) {
      case "fitness":
        return R.drawable.ic_fitness;
      case "health":
        return R.drawable.ic_health;
      case "reading":
        return R.drawable.ic_reading;
      case "focus":
        return R.drawable.ic_focus;
      default:
        return R.drawable.ic_habit;
    }
  }

  void home() {
    String today = today();
    day = today;
    boolean compact = getResources().getConfiguration().screenHeightDp < 660;
    if (!compact) {
      label(body, format(today, "EEEE, MMMM d"), 14, GREEN);
      label(body, "Today’s rhythm", 30, TEXT);
      space(body, 6);
    } else pad(body, 14, 5);
    Map<String, Integer> amounts = new HashMap<>();
    for (JSONObject l : data.logs(today, offset(today, 1), null)) {
      String id = l.optString("id");
      amounts.put(id, amounts.getOrDefault(id, 0) + l.optInt("v"));
    }
    int done = 0, active = 0;
    List<JSONObject> visibleItems = new ArrayList<>();
    for (JSONObject a : data.items()) {
      if (a.optBoolean("graduated")) continue;
      active++;
      if (amounts.getOrDefault(a.optString("id"), 0) >= a.optInt("goal", 1)) done++;
      if (filter.equals("All") || a.optString("cat").equals(filter)) visibleItems.add(a);
    }
    LinearLayout hero = card(body);
    hero.setBackground(surface(0xff34452d, 23));
    LinearLayout heroRow = row(hero);
    LinearLayout copy = column();
    flex(heroRow, copy);
    label(copy, compact ? format(today, "EEE, MMM d") : "DAILY MOMENTUM", 12, GREEN);
    label(copy, done + " of " + active + " goals", 24, TEXT);
    heroRow.addView(Rewards.dailySprite(this), dp(62), dp(62));
    label(hero, Rewards.daily(today), 15, TEXT);
    LinearLayout head = row(body);
    flex(head, text("Activities", 21, TEXT, true));
    btn(
        head,
        filter.equals("All") ? "Filter" : filter,
        false,
        () ->
            new AlertDialog.Builder(this)
                .setTitle("Activity category")
                .setItems(
                    new String[] {"All", "habit", "fitness", "health", "reading"},
                    (d, i) -> {
                      filter = new String[] {"All", "habit", "fitness", "health", "reading"}[i];
                      tilePage = 0;
                      render();
                    })
                .show());
    btn(head, "＋ Add", false, () -> tools.editActivity(null));
    space(body, 6);
    int per = getResources().getConfiguration().screenHeightDp < 660 ? 2 : 4;
    int pages = Math.max(1, (visibleItems.size() + per - 1) / per);
    tilePage = Math.min(tilePage, pages - 1);
    SwipeTiles tiles = new SwipeTiles(this, delta -> changeTile(delta, pages));
    body.addView(tiles);
    for (int start = tilePage * per;
        start < Math.min(visibleItems.size(), (tilePage + 1) * per);
        start += 2) {
      LinearLayout pair = row(tiles);
      for (int j = 0; j < 2; j++) {
        int idx = start + j;
        if (idx >= visibleItems.size()) {
          flex(pair, new Space(this));
          continue;
        }
        JSONObject a = visibleItems.get(idx);
        LinearLayout tile = column();
        boolean roomy = getResources().getConfiguration().screenHeightDp >= 760;
        pad(tile, 14, roomy ? 14 : 10);
        tile.setMinimumHeight(dp(roomy ? 137 : 108));
        tile.setBackground(
            new RippleDrawable(
                ColorStateList.valueOf(0x338cbd68),
                surface(j == 0 ? 0xff2c382c : 0xff30392a, 20),
                null));
        flex(pair, tile);
        LinearLayout title = row(tile);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconFor(a.optString("cat")));
        icon.setBackground(surface(0xff3c4b34, 12));
        pad(icon, 6, 6);
        title.addView(icon, dp(roomy ? 40 : 33), dp(roomy ? 40 : 33));
        if (a.optString("cat").equals("habit")) {
          Progress p = progress(a);
          TextView count = text("  " + p.current + "d streak", 13, GREEN, true);
          title.addView(count);
        }
        space(tile, roomy ? 8 : 3);
        label(tile, a.optString("name"), 19, TEXT);
        label(
            tile,
            amounts.getOrDefault(a.optString("id"), 0)
                + " / "
                + a.optInt("goal")
                + " "
                + a.optString("unit"),
            13,
            MUTED);
        tile.setOnClickListener(v -> quick(a, null));
        tile.setOnLongClickListener(
            v -> {
              tools.editActivity(a);
              return true;
            });
        if (!a.optString("cat").equals("habit")) {
          space(tile, 4);
          label(
              tile,
              Arrays.asList("timed", "reps").contains(a.optString("mode"))
                  ? "▷   Start set"
                  : "＋   Log",
              14,
              GREEN);
        }
        if (a.optString("cat").equals("habit") && !a.optString("cue").isEmpty())
          label(tile, "After " + a.optString("cue"), 14, MUTED);
        if (a.optString("cat").equals("habit"))
          btn(tile, "Habit details", false, () -> habitDetails(a));
        if (j == 0) pair.addView(new Space(this), dp(7), 1);
      }
      space(tiles, 6);
    }
    if (visibleItems.isEmpty()) label(tiles, "No active activities in this category.", 15, MUTED);
    if (pages > 1) {
      LinearLayout controls = row(body);
      btn(controls, "‹", false, () -> changeTile(-1, pages));
      StringBuilder dots = new StringBuilder();
      for (int n = 0; n < pages; n++) dots.append(n == tilePage ? "● " : "○ ");
      TextView count =
          text(pages <= 8 ? dots.toString() : (tilePage + 1) + " / " + pages, 17, GREEN, true);
      count.setGravity(Gravity.CENTER);
      count.setContentDescription("Activity page " + (tilePage + 1) + " of " + pages);
      flex(controls, count);
      btn(controls, "›", false, () -> changeTile(1, pages));
    }
    LinearLayout links = row(body);
    flex(links, action("My plans", false, () -> go("Plans")));
    flex(links, action("Activity log", false, () -> go("History")));
  }

  void changeTile(int delta, int pages) {
    int n = Math.max(0, Math.min(pages - 1, tilePage + delta));
    if (n != tilePage) {
      tilePage = n;
      render();
      if (data.state.optBoolean("motion", true)) {
        body.setTranslationX(dp(12) * delta);
        body.animate().translationX(0).setDuration(140);
      }
    }
  }

  Progress progress(JSONObject a) {
    return new Progress(data.earned(a.optString("id")), 1, today());
  }

  void habitDetails(JSONObject a) {
    Progress p = progress(a);
    StringBuilder s = new StringBuilder();
    for (String[] f :
        new String[][] {
          {"identity", "Identity"},
          {"cue", "After"},
          {"tiny", "Smallest step"},
          {"reward", "Reward"}
        })
      if (!a.optString(f[0]).isEmpty())
        s.append(f[1]).append(" · ").append(a.optString(f[0])).append("\n");
    s.append("\n")
        .append(p.current)
        .append("-day streak · Best ")
        .append(p.best)
        .append("\n")
        .append(p.days)
        .append(" of 90 practice days");
    LinearLayout detail = column();
    pad(detail, 22, 8);
    label(detail, s.toString().trim(), 16, TEXT);
    space(detail, 10);
    ProgressBar growth = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    growth.setMax(90);
    growth.setProgress(Math.min(90, p.days));
    growth.setProgressTintList(ColorStateList.valueOf(GREEN));
    detail.addView(growth, -1, dp(8));
    space(detail, 14);
    label(detail, "Last seven days", 14, MUTED);
    LinearLayout week = row(detail);
    Map<String, Integer> totals = data.earned(a.optString("id"));
    for (int i = -6; i <= 0; i++) {
      String date = offset(today(), i);
      boolean done = totals.containsKey(date);
      TextView mark =
          text(
              format(date, "EE").substring(0, 1) + "\n" + (done ? "●" : "○"),
              15,
              done ? GREEN : MUTED,
              true);
      mark.setGravity(Gravity.CENTER);
      mark.setContentDescription(format(date, "MMM d") + (done ? ", complete" : ", open"));
      flex(week, mark);
    }
    ScrollView wrap = new ScrollView(this);
    wrap.addView(detail);
    AlertDialog.Builder b =
        new AlertDialog.Builder(this)
            .setTitle(a.optString("name"))
            .setView(wrap)
            .setNegativeButton("Close", null)
            .setNeutralButton("Edit routine", (d, w) -> tools.editActivity(a));
    if (p.days >= 90 && !a.optBoolean("graduated"))
      b.setPositiveButton("Graduate", (d, w) -> graduate(a));
    b.show();
  }

  void graduate(JSONObject a) {
    put(a, "graduated", true);
    data.save();
    String id = a.optString("id");
    for (JSONObject r : tools.reminders())
      if (id.equals(r.optString("target"))) Reminders.remove(this, r.optString("id"));
    render();
    Rewards.show(this, "Habit graduated", a.optString("name") + " · 90 practice days earned", true);
  }

  void quick(JSONObject a, String plan) {
    String mode = a.optString("mode");
    if (mode.equals("timed") || mode.equals("reps")) {
      timer.setup(a, plan);
      return;
    }
    if (mode.equals("check")) {
      log(a, 1, plan);
      return;
    }
    LinearLayout f = column();
    EditText n = input(f, a.optString("unit"), "" + a.optInt("goal", 1), true);
    form(
        a.optString("name"),
        f,
        "Log activity",
        () -> {
          log(a, value(n, 1, 99999), plan);
          return true;
        });
  }

  void log(JSONObject a, int n, String plan) {
    String when = plan == null ? day : data.state.optJSONObject("planRun").optString("day");
    if (plan == null
        && a.optString("cat").equals("habit")
        && a.optString("mode").equals("check")
        && data.totals(a.optString("id")).getOrDefault(when, 0) >= a.optInt("goal", 1)) {
      say("Daily goal already complete");
      return;
    }
    android.database.sqlite.SQLiteDatabase db = data.getWritableDatabase();
    db.beginTransaction();
    try {
      saveEntry(a, n, when);
      tools.advance(plan);
      data.save();
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    render();
    celebrate(a);
  }

  void saveEntry(JSONObject a, int n, String when) {
    data.insert(
        obj("id", a.optString("id"), "v", n, "day", when, "at", System.currentTimeMillis()));
    data.checkGoal(a, when);
  }

  void celebrate(JSONObject a) {
    chime();
    if (a.optString("cat").equals("habit")) {
      Progress p = progress(a);
      if (p.days >= 90 && !a.optBoolean("graduated") && !a.optBoolean("offered")) {
        put(a, "offered", true);
        data.save();
        confirm(
            "90 practice days",
            "Graduate this habit to remove its daily goal and reminders. Your history stays"
                + " available.",
            "Graduate",
            () -> graduate(a));
      }
      boolean milestone =
          p.current == 3
              || p.current == 7
              || p.current == 14
              || p.current == 30
              || p.current == 60
              || p.days == 90;
      String encouragement = Rewards.daily(today()).split("\\. ")[0] + ".";
      Rewards.show(
          this,
          p.days == 90
              ? "90 practice days earned"
              : milestone ? p.current + " days of showing up" : a.optString("name") + " logged",
          p.current
              + "-day streak · "
              + p.days
              + " practice days"
              + "\n"
              + (a.optString("reward").isEmpty() ? encouragement : a.optString("reward")),
          milestone);
    } else
      Rewards.show(
          this,
          a.optString("name") + " logged",
          Rewards.daily(today()).split("\\. ")[0] + ".",
          false);
  }
}
