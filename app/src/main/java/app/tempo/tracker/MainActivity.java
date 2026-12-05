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
  String homeDay = today(), sparkled, justLogged, programId, libraryFilter = "all";
  String shownPage, shownDay, shownFilter, shownLibraryFilter;
  int shownTab = -1;
  View reward;
  boolean ready, visible, fresh;
  View welcomeView;
  final Handler handler = new Handler(Looper.getMainLooper());
  NativeTimer timer;
  Voice voice;
  ActivityTools tools;
  SensorManager sensors;
  Sensor gyro;
  static final int[] ICONS = {
    R.drawable.ic_home, R.drawable.ic_library, R.drawable.ic_calendar, R.drawable.ic_insights,
    R.drawable.ic_settings
  };
  static final String[] PAGES = {"Today", "Library", "Calendar", "Insights", "Settings"};

  /** Which dock tab a page belongs to. */
  static String tab(String page) {
    switch (page) {
      case "Program":
      case "Plans":
      case "Plan":
        return "Library";
      case "Graduated":
        return "Settings";
      case "Timers":
      case "History":
        return "Today";
      default:
        return page;
    }
  }

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    lightBars();
    getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    sensors = getSystemService(SensorManager.class);
    gyro = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    data = new TempoData(this);
    sound = new Sound(this);
    voice = new Voice(this, sound);
    Mascot.preload(this);
    timer = new NativeTimer(this);
    tools = new ActivityTools(this);
    fresh = b == null;
    if (b != null) {
      page = b.getString("page", "Today");
      day = b.getString("day", today());
      tilePage = b.getInt("tile");
      planId = b.getString("plan");
      programId = b.getString("program");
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
    if (fresh) {
      fresh = false;
      welcome();
    }
  }

  static final String[] UPLIFT = {
    "Small steps every day become a life you're proud of.",
    "You don't need a perfect day. Just one good step.",
    "Showing up is the hardest part, and you're here.",
    "Every time you show up, you prove who you are becoming.",
    "Progress, not perfection.",
    "Today is a fresh page. Write something kind on it.",
    "Two minutes is enough to begin.",
    "Be proud of how far you've come.",
    "Your future self is cheering for you right now.",
    "Tiny habits, big changes.",
    "Start where you are. Use what you have.",
    "Consistency beats intensity, every time.",
    "Be gentle with yourself and keep going.",
    "One small win can turn the whole day around.",
    "The best time to start is now. The second best is also now.",
    "You've done hard things before. You can do this.",
    "Growth is quiet. Keep watering it.",
    "Missing a day is human. Coming back is the habit.",
    "Make it easy, make it small, make it yours.",
    "Breathe in. Begin again.",
    "A little better than yesterday is plenty.",
    "Your habits are votes for the person you want to be."
  };

  /**
   * A short welcome when Tempo opens: the buddy waves with a greeting for the time of day and an
   * encouraging line, then the screen fades into Today. Tap to skip.
   */
  void welcome() {
    ViewGroup decor = (ViewGroup) getWindow().getDecorView();
    FrameLayout overlay = new FrameLayout(this);
    overlay.setBackgroundColor(BG);
    overlay.setClickable(true);
    overlay.setElevation(dp(40));
    LinearLayout box = column();
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    pad(box, 32, 0);
    overlay.addView(box, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
    boolean motion = motion();
    Mascot buddy = new Mascot(this, Mascot.Mood.WAVE, motion);
    box.addView(buddy, dp(170), dp(190));
    space(box, 18);
    int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    String hello =
        hour < 5 ? "Hello, night owl!" : hour < 12 ? "Good morning!" : hour < 17 ? "Good afternoon!" : "Good evening!";
    TextView title = text(hello, 32, TEXT, true);
    title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
    title.setGravity(Gravity.CENTER);
    box.addView(title);
    space(box, 14);
    TextView line = scribble(UPLIFT[new Random().nextInt(UPLIFT.length)], 20, GREEN);
    line.setGravity(Gravity.CENTER);
    box.addView(line);
    int days = Library.practiceDays(data);
    if (days > 0) {
      space(box, 18);
      TextView stat =
          text(days == 1 ? "1 day of practice so far. Let's add another." : days + " days of practice so far. Keep it going!", 14, MUTED, false);
      stat.setGravity(Gravity.CENTER);
      box.addView(stat);
    }
    TextView skip = text("Tap anywhere to begin", 13, 0xffa3a89c, false);
    skip.setGravity(Gravity.CENTER);
    FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    sp.bottomMargin = dp(48);
    overlay.addView(skip, sp);
    decor.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
    welcomeView = overlay;
    if (motion) {
      buddy.talk(1400);
      View[] parts = {title, line, skip};
      for (int i = 0; i < parts.length; i++) {
        parts[i].setAlpha(0);
        parts[i].setTranslationY(dp(14));
        parts[i]
            .animate()
            .alpha(1)
            .translationY(0)
            .setStartDelay(150 + 180L * i)
            .setDuration(380)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();
      }
    }
    Runnable done = this::dismissWelcome;
    overlay.setOnClickListener(v -> dismissWelcome());
    overlay.postDelayed(done, 2600);
  }

  void dismissWelcome() {
    View v = welcomeView;
    if (v == null) return;
    welcomeView = null;
    v.animate()
        .alpha(0)
        .scaleX(1.06f)
        .scaleY(1.06f)
        .setDuration(320)
        .withEndAction(() -> {
          if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        })
        .start();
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
    if (ready) data.reload();
    syncSound();
    sound.setVisible(true);
    if (ready) {
      syncWater();
      render();
      openReminder();
    }
  }

  @Override
  protected void onPause() {
    visible = false;
    sound.setVisible(false);
    voice.stop();
    handler.removeCallbacks(timer.tick);
    sensors.unregisterListener(this);
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    sound.release();
    voice.release();
    super.onDestroy();
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("page", page);
    b.putString("day", day);
    b.putInt("tile", tilePage);
    b.putString("plan", planId);
    b.putString("program", programId);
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
    if (welcomeView != null) {
      dismissWelcome();
      return;
    }
    if (closeSheet()) return;
    if (ready && page.equals("Today") && !homeDay.equals(today())) {
      homeDay = today();
      render();
      return;
    }
    if (ready && timer.running()) {
      timer.askEnd();
      return;
    }
    if (!page.equals("Today")) {
      JSONObject plan = planId == null ? null : data.find(planId);
      String up =
          page.equals("Program") || page.equals("Plans")
              ? "Library"
              : page.equals("Plan")
                  ? plan != null && plan.has("program") ? "Program" : "Plans"
                  : page.equals("Graduated") ? "Settings" : "Today";
      if (up.equals("Program") && plan != null) programId = plan.optString("program");
      go(up);
      return;
    }
    super.onBackPressed();
  }

  void syncSound() {
    if (data.state == null) return;
    sound.setEffects(data.state.optBoolean("sound", true));
    sound.setStyle(data.state.optString("musicStyle", "challenges"));
    sound.setMusic(data.state.optBoolean("music", true));
    sound.setNature(data.state.optBoolean("nature", true));
    voice.setEnabled(data.state.optBoolean("voice", true));
  }

  void chime() {
    fx(Sound.Fx.SUCCESS);
  }

  /** True when every active goal is met on {@code when}. */
  boolean allDone(String when) {
    Map<String, Integer> sums = new HashMap<>();
    for (JSONObject log : data.logs(when, offset(when, 1), null))
      sums.merge(log.optString("id"), log.optInt("v"), Integer::sum);
    int open = 0;
    for (JSONObject it : data.items())
      if (!it.optBoolean("graduated") && !it.optBoolean("archived") && sums.getOrDefault(it.optString("id"), 0) < it.optInt("goal", 1))
        open++;
    return open == 0;
  }

  void go(String next) {
    if (next.equals("Today") && !page.equals("Today")) homeDay = today();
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
    sound.setTimer(false);
    handler.removeCallbacks(timer.tick);
    sensors.unregisterListener(this);
    LiveTimer.cancel(this);
    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    // Stay where you were when the same page refreshes (after logging, deleting or undo).
    int keep =
        scroller != null && page.equals(shownPage) && homeDay.equals(shownDay)
            ? scroller.getScrollY()
            : 0;
    layout();
    if (keep > 0) {
      ScrollView s = scroller;
      s.post(() -> s.scrollTo(0, keep));
    }
    if (!page.equals("Today") && !page.equals("Program") && !page.equals("Plan")) {
      LinearLayout top = row(body);
      String heading =
          page.equals("Timers")
              ? "Timer studio"
              : page.equals("Plans")
                  ? "My routines"
                  : page.equals("Library")
                      ? "Habit library"
                      : page.equals("Graduated")
                          ? "Graduated"
                          : page.equals("History") ? "Activity log" : page;
      TextView title = text(heading, 30, TEXT, true);
      title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
      title.setLetterSpacing(-.02f);
      flex(top, title);
      if (page.equals("Graduated")) {
      } else if (page.equals("Library")) btn(top, "My routines", false, () -> go("Plans"));
      else if (!page.equals("Timers")) btn(top, "Timers", false, () -> go("Timers"));
      space(body, 14);
    } else if (!page.equals("Today")) {
      // Detail pages get a back chip instead of a big title.
      LinearLayout top = row(body);
      Button back = action("‹  Back", false, this::onBackPressed);
      top.addView(back, new LinearLayout.LayoutParams(-2, dp(42)));
      space(body, 14);
    }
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
      case "Library":
        tools.library();
        break;
      case "Program":
        tools.program();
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
        new TodayScreen(this).attach();
    }
    dock();
    transition();
  }

  boolean motion() {
    return data.state.optBoolean("motion", true)
        && android.provider.Settings.Global.getFloat(getContentResolver(), "animator_duration_scale", 1) > 0;
  }

  /**
   * Animates what changed since the last render: a new tab slides in from the side it lives on,
   * a new day on Today slides in its direction, and the cards rise in one after another.
   */
  void transition() {
    int tabIndex = Arrays.asList(PAGES).indexOf(tab(page));
    boolean pageChanged = !page.equals(shownPage),
        dayChanged = page.equals("Today") && !homeDay.equals(shownDay),
        filterChanged = !filter.equals(shownFilter) || !libraryFilter.equals(shownLibraryFilter);
    int dir =
        pageChanged
            ? tabIndex != shownTab && shownTab >= 0 ? Integer.signum(tabIndex - shownTab) : 1
            : dayChanged && shownDay != null ? homeDay.compareTo(shownDay) > 0 ? 1 : -1 : 0;
    boolean first = shownPage == null;
    shownPage = page;
    shownDay = homeDay;
    shownFilter = filter;
    shownLibraryFilter = libraryFilter;
    shownTab = tabIndex;
    if (!motion() || first || !(pageChanged || dayChanged || filterChanged)) return;
    android.view.animation.DecelerateInterpolator ease =
        new android.view.animation.DecelerateInterpolator(2f);
    if (dir != 0) {
      body.setTranslationX(dp(56) * dir);
      body.setAlpha(0);
      body.animate().translationX(0).alpha(1).setDuration(280).setInterpolator(ease).start();
    }
    int n = Math.min(body.getChildCount(), 14);
    for (int i = 0; i < n; i++) {
      View v = body.getChildAt(i);
      if (v instanceof Space) continue;
      v.setTranslationY(dp(18));
      v.setAlpha(0);
      v.animate()
          .translationY(0)
          .alpha(1)
          .setStartDelay(30L * i)
          .setDuration(320)
          .setInterpolator(ease)
          .start();
    }
  }

  /** Charcoal dock: the current destination expands into a green pill. */
  void dock() {
    String current = tab(page);
    boolean grow = motion() && !current.equals(tab(shownPage == null ? current : shownPage));
    for (int i = 0; i < PAGES.length; i++) {
      String name = PAGES[i];
      boolean active = current.equals(name) && !(name.equals("Today") && !page.equals("Today"));
      if (active) {
        boolean home = name.equals("Today");
        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER);
        pad(pill, 18, 0);
        pill.setBackground(
            new RippleDrawable(ColorStateList.valueOf(0x44ffffff), surface(GREEN, 30), null));
        if (!home) {
          ImageView icon = new ImageView(this);
          icon.setImageResource(ICONS[i]);
          icon.setColorFilter(DEEP);
          pill.addView(icon, dp(20), dp(20));
          pill.addView(new Space(this), dp(8), 1);
        }
        TextView label = text(home ? "+  New habit" : name, 15, DEEP, true);
        label.setSingleLine();
        pill.addView(label);
        pill.setContentDescription(home ? "New habit" : name);
        pill.setOnClickListener(v -> {
          fx(Sound.Fx.TAP);
          if (home) tools.editActivity(null);
          else go(name);
        });
        press(pill);
        nav.addView(pill, new LinearLayout.LayoutParams(-2, dp(54)));
        if (grow) {
          // The pill grows out of the icon that was tapped and the label fades in.
          label.setAlpha(0);
          pill.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
          int target = pill.getMeasuredWidth();
          android.animation.ValueAnimator w = android.animation.ValueAnimator.ofInt(dp(54), target);
          w.setDuration(340);
          w.setInterpolator(new android.view.animation.OvershootInterpolator(1.1f));
          w.addUpdateListener(
              an -> {
                ViewGroup.LayoutParams lp = pill.getLayoutParams();
                lp.width = (int) an.getAnimatedValue();
                pill.setLayoutParams(lp);
              });
          w.addListener(
              new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator an) {
                  ViewGroup.LayoutParams lp = pill.getLayoutParams();
                  lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                  pill.setLayoutParams(lp);
                }
              });
          w.start();
          label.animate().alpha(1).setStartDelay(140).setDuration(200).start();
        }
        continue;
      }
      ImageButton b = new ImageButton(this);
      b.setImageResource(ICONS[i]);
      b.setColorFilter(0xffd7d9cf);
      b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
      pad(b, 14, 14);
      b.setContentDescription(name);
      GradientDrawable mask = surface(0xffffffff, 30);
      b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff), null, mask));
      b.setOnClickListener(
          v -> {
            fx(Sound.Fx.TAP);
            go(name);
          });
      press(b);
      if (android.os.Build.VERSION.SDK_INT >= 26) b.setTooltipText(name);
      nav.addView(b, new LinearLayout.LayoutParams(0, dp(54), 1));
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
        .append(" of " + AUTOMATIC + " practice days");
    LinearLayout detail = column();
    pad(detail, 22, 8);
    label(detail, s.toString().trim(), 16, TEXT);
    space(detail, 10);
    ProgressBar growth = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    growth.setMax(AUTOMATIC);
    growth.setProgress(Math.min(AUTOMATIC, p.days));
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
    detail.setPadding(0, 0, 0, 0);
    Sheet sh = new Sheet(a.optString("name"));
    sh.content.addView(detail);
    sh.button("Edit", false, () -> {
      sh.close();
      tools.editActivity(a);
    });
    if (p.days >= AUTOMATIC && !a.optBoolean("graduated"))
      sh.button("Graduate", true, () -> {
        sh.close();
        graduate(a);
      });
    else sh.button("Close", true, sh::close);
    sh.show();
  }

  void graduate(JSONObject a) {
    put(a, "graduated", true);
    data.save();
    String id = a.optString("id");
    for (JSONObject r : tools.reminders())
      if (id.equals(r.optString("target"))) Reminders.remove(this, r.optString("id"));
    render();
    fx(Sound.Fx.FANFARE);
    Rewards.show(this, "Habit graduated", a.optString("name") + " · " + AUTOMATIC + " practice days earned", true);
  }

  void quick(JSONObject a, String plan) {
    String mode = a.optString("mode");
    if (mode.equals("timed") || mode.equals("reps")) {
      timer.setup(a, plan);
      return;
    }
    if (mode.equals("time")) {
      timer.track(a, plan);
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
      ActivityTools.advance(data, plan);
      data.save();
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    render();
    celebrate(a);
  }

  void saveEntry(JSONObject a, int n, String when) {
    justLogged = a.optString("id");
    data.insert(
        obj("id", a.optString("id"), "v", n, "day", when, "at", System.currentTimeMillis()));
    data.checkGoal(a, when);
  }

  private String victoryDay = "";

  void celebrate(JSONObject a) {
    if (Library.sync(data) && page.equals("Today")) render();
    JSONObject stage = Library.cheer(data);
    if (stage != null) {
      Library.Program p = Library.program(stage.optString("program"));
      fx(Sound.Fx.FANFARE);
      if (p != null) {
        int st = Math.min(stage.optInt("stage"), p.stages.length - 1);
        boolean last = stage.optBoolean("complete");
        Rewards.show(
            this,
            last ? p.name + " complete!" : "Stage " + (st + 1) + " complete!",
            last
                ? p.days() + " days of showing up. This is who you are now."
                : "Stage " + (st + 2) + " · " + p.stages[st + 1].name + " unlocks tomorrow.",
            true);
      }
      return;
    }
    boolean perfect = allDone(day);
    fx(perfect ? Sound.Fx.FANFARE : Sound.Fx.SUCCESS);
    if (perfect && !day.equals(victoryDay)) {
      victoryDay = day;
      sound.victory();
    }
    if (a.optString("cat").equals("habit")) {
      Progress p = progress(a);
      if (p.days >= AUTOMATIC && !a.optBoolean("graduated") && !a.optBoolean("offered")) {
        put(a, "offered", true);
        data.save();
        confirm(
            AUTOMATIC + " practice days",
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
              || p.days == AUTOMATIC
              || perfect;
      if (milestone && !perfect) fx(Sound.Fx.FANFARE);
      String encouragement = Rewards.daily(today()).split("\\. ")[0] + ".";
      Rewards.show(
          this,
          p.days == AUTOMATIC
              ? AUTOMATIC + " practice days earned"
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
          perfect ? "Every goal done!" : a.optString("name") + " logged",
          Rewards.daily(today()).split("\\. ")[0] + ".",
          perfect);
  }
}
