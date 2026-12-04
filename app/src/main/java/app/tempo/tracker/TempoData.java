package app.tempo.tracker;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.text.*;
import java.util.*;
import org.json.*;

final class TempoData extends SQLiteOpenHelper {
  JSONObject state;

  /** Default practice days for a habit to become automatic (Lally et al., 2010 median). */
  static final int DEFAULT_AUTOMATIC = 66;

  /** Practice days before a habit can graduate; the person can change it on the Graduated page. */
  static int AUTOMATIC = DEFAULT_AUTOMATIC;

  void applyPrefs() {
    if (state != null)
      AUTOMATIC = Math.max(7, Math.min(365, state.optInt("graduateAt", DEFAULT_AUTOMATIC)));
  }

  static JSONObject obj(Object... fields) {
    JSONObject o = new JSONObject();
    for (int i = 0; i < fields.length; i += 2) put(o, (String) fields[i], fields[i + 1]);
    return o;
  }

  static void put(JSONObject o, String k, Object v) {
    try {
      o.put(k, v);
    } catch (JSONException e) {
      throw new IllegalArgumentException(e);
    }
  }

  static List<JSONObject> rows(JSONArray a) {
    List<JSONObject> list = new ArrayList<>();
    if (a != null)
      for (int i = 0; i < a.length(); i++)
        if (a.optJSONObject(i) != null) list.add(a.optJSONObject(i));
    return list;
  }

  static JSONObject activity(
      String id, String name, String cat, String mode, String unit, int goal) {
    return obj("id", id, "name", name, "cat", cat, "mode", mode, "unit", unit, "goal", goal);
  }

  static JSONObject focus() {
    return activity("focus", "Focus session", "focus", "timed", "sec", 1500);
  }

  static JSONObject defaults() {
    JSONArray a = new JSONArray();
    a.put(activity("push", "Push-ups", "fitness", "reps", "reps", 15));
    a.put(activity("book", "Daily reading", "reading", "number", "pages", 10));
    a.put(activity("water", "Drink water", "health", "number", "glasses", 1));
    a.put(activity("plank", "Plank hold", "fitness", "timed", "sec", 60));
    a.put(activity("mind", "Mindful moment", "habit", "check", "check-in", 1));
    return obj("items", a, "plans", new JSONArray(), "sound", true, "gyro", false);
  }

  TempoData(Context c) {
    super(c, "tempo.db", null, 2);
    try (Cursor r = getReadableDatabase().rawQuery("SELECT json FROM settings WHERE id=1", null)) {
      if (r.moveToFirst()) state = new JSONObject(r.getString(0));
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
    applyPrefs();
  }

  public void onCreate(SQLiteDatabase d) {
    d.execSQL("CREATE TABLE settings(id INTEGER PRIMARY KEY,json TEXT NOT NULL)");
    d.execSQL(
        "CREATE TABLE logs(seq INTEGER PRIMARY KEY,id TEXT NOT NULL,day TEXT NOT NULL,v INTEGER NOT"
            + " NULL,at INTEGER NOT NULL,notification TEXT UNIQUE)");
    d.execSQL("CREATE INDEX activity_days ON logs(id,day)");
    d.execSQL("CREATE INDEX dates ON logs(day,at)");
    earnedTable(d);
  }

  private static void earnedTable(SQLiteDatabase d) {
    d.execSQL(
        "CREATE TABLE IF NOT EXISTS practice(id TEXT NOT NULL,day TEXT NOT NULL,PRIMARY"
            + " KEY(id,day))");
  }

  public void onUpgrade(SQLiteDatabase d, int old, int version) {
    if (old < 2) {
      earnedTable(d);
      try (Cursor c = d.rawQuery("SELECT json FROM settings WHERE id=1", null)) {
        if (c.moveToFirst()) {
          try {
            for (JSONObject a : rows(new JSONObject(c.getString(0)).getJSONArray("items")))
              seedPractice(d, a);
          } catch (JSONException e) {
            throw new IllegalStateException(e);
          }
        }
      }
    }
  }

  private static void seedPractice(SQLiteDatabase db, JSONObject a) {
    if ("habit".equals(a.optString("cat")))
      db.execSQL(
          "INSERT OR IGNORE INTO practice SELECT id,day FROM logs WHERE id=? GROUP BY id,day HAVING"
              + " SUM(v)>=?",
          new Object[] {a.optString("id"), a.optInt("goal", 1)});
  }

  void checkGoal(JSONObject a, String day) {
    if (!"habit".equals(a.optString("cat"))) return;
    getWritableDatabase()
        .execSQL(
            "INSERT OR IGNORE INTO practice SELECT id,day FROM logs WHERE id=? AND day=? GROUP BY"
                + " id,day HAVING SUM(v)>=?",
            new Object[] {a.optString("id"), day, a.optInt("goal", 1)});
  }

  TreeMap<String, Integer> earned(String id) {
    TreeMap<String, Integer> days = new TreeMap<>();
    try (Cursor c =
        getReadableDatabase().rawQuery("SELECT day FROM practice WHERE id=?", new String[] {id})) {
      while (c.moveToNext()) days.put(c.getString(0), 1);
    }
    return days;
  }

  void initialize(JSONObject legacy) throws JSONException {
    if (state != null) return;
    SQLiteDatabase d = getWritableDatabase();
    d.beginTransaction();
    try {
      state = legacy == null ? defaults() : legacy;
      state.getJSONArray("items");
      if (!state.has("plans")) put(state, "plans", new JSONArray());
      for (JSONObject log : rows(state.optJSONArray("logs"))) insert(log);
      for (JSONObject a : items()) seedPractice(d, a);
      state.remove("logs");
      save();
      d.setTransactionSuccessful();
    } catch (Exception e) {
      state = null;
      throw e;
    } finally {
      d.endTransaction();
    }
  }

  /** Re-reads state saved by another component, such as a notification action. */
  void reload() {
    try (Cursor r = getReadableDatabase().rawQuery("SELECT json FROM settings WHERE id=1", null)) {
      if (r.moveToFirst()) state = new JSONObject(r.getString(0));
    } catch (JSONException ignored) {
    }
    applyPrefs();
  }

  void save() {
    getWritableDatabase()
        .execSQL("INSERT OR REPLACE INTO settings VALUES(1,?)", new Object[] {state.toString()});
  }

  void insert(JSONObject log) {
    getWritableDatabase()
        .execSQL(
            "INSERT OR IGNORE INTO logs(id,day,v,at,notification) VALUES(?,?,?,?,?)",
            new Object[] {
              log.optString("id"),
              log.optString("day"),
              log.optInt("v"),
              log.optLong("at"),
              log.has("notificationId") ? log.optString("notificationId") : null
            });
  }

  List<JSONObject> items() {
    return rows(state.optJSONArray("items"));
  }

  List<JSONObject> plans() {
    return rows(state.optJSONArray("plans"));
  }

  JSONObject find(String id) {
    if ("focus".equals(id)) return focus();
    for (JSONObject a : items()) if (id.equals(a.optString("id"))) return a;
    for (JSONObject p : plans()) if (id.equals(p.optString("id"))) return p;
    return null;
  }

  List<JSONObject> logs(String from, String until, String id) {
    String sql = "SELECT id,day,v,at FROM logs WHERE day>=? AND day<?";
    String[] args = {from, until};
    if (id != null) {
      sql += " AND id=?";
      args = new String[] {from, until, id};
    }
    List<JSONObject> result = new ArrayList<>();
    try (Cursor c = getReadableDatabase().rawQuery(sql + " ORDER BY at,seq", args)) {
      while (c.moveToNext())
        result.add(
            obj("id", c.getString(0), "day", c.getString(1), "v", c.getInt(2), "at", c.getLong(3)));
    }
    return result;
  }

  TreeMap<String, Integer> totals(String id) {
    TreeMap<String, Integer> days = new TreeMap<>();
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT day,SUM(v) FROM logs " + (id == null ? "" : "WHERE id=? ") + "GROUP BY day",
                id == null ? null : new String[] {id})) {
      while (c.moveToNext()) days.put(c.getString(0), c.getInt(1));
    }
    return days;
  }

  static Calendar date(String key) {
    Calendar c = Calendar.getInstance();
    try {
      c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key));
    } catch (ParseException e) {
      throw new IllegalArgumentException(e);
    }
    c.set(Calendar.HOUR_OF_DAY, 12);
    return c;
  }

  static String key(Calendar c) {
    return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
  }

  static String today() {
    return key(Calendar.getInstance());
  }

  static String move(String day, int field, int n) {
    Calendar c = date(day);
    c.add(field, n);
    return key(c);
  }

  static String offset(String day, int n) {
    return move(day, Calendar.DATE, n);
  }

  static String format(String day, String pattern) {
    return new SimpleDateFormat(pattern, Locale.getDefault()).format(date(day).getTime());
  }

  static class Progress {
    int days, current, best;

    Progress(Map<String, Integer> totals, int goal, String today) {
      TreeSet<String> done = new TreeSet<>();
      for (Map.Entry<String, Integer> e : totals.entrySet())
        if (e.getKey().compareTo(today) <= 0 && e.getValue() >= goal) done.add(e.getKey());
      days = done.size();
      int run = 0;
      String last = "";
      for (String day : done) {
        run = last.equals(offset(day, -1)) ? run + 1 : 1;
        best = Math.max(best, run);
        last = day;
      }
      if (last.equals(today) || last.equals(offset(today, -1))) current = run;
    }
  }
}
