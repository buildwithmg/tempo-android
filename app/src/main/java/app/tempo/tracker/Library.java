package app.tempo.tracker;

import static app.tempo.tracker.TempoData.*;

import java.util.*;
import org.json.*;

/**
 * Built-in workout routines. Each one unlocks after a number of practice days, so the next
 * challenge appears only once the current routine has become easy (start small, then grow).
 */
final class Library {
  static final class Routine {
    final String id, name, blurb;
    final int unlock;
    final Object[][] steps;

    Routine(String id, String name, int unlock, String blurb, Object[][] steps) {
      this.id = id;
      this.name = name;
      this.unlock = unlock;
      this.blurb = blurb;
      this.steps = steps;
    }
  }

  // id, name, mode, unit, goal
  static final Routine[] ROUTINES = {
    new Routine(
        "lib_wake",
        "Morning wake-up",
        0,
        "Three easy moves to start the day.",
        new Object[][] {
          {"lib_jacks", "Jumping jacks", "timed", "sec", 30},
          {"push", "Push-ups", "reps", "reps", 10},
          {"plank", "Plank hold", "timed", "sec", 30}
        }),
    new Routine(
        "lib_core",
        "Core builder",
        7,
        "A steady core routine for your first full week.",
        new Object[][] {
          {"lib_crunch", "Crunches", "reps", "reps", 15},
          {"plank", "Plank hold", "timed", "sec", 45},
          {"lib_legraise", "Leg raises", "reps", "reps", 12},
          {"lib_sideplank", "Side plank", "timed", "sec", 30}
        }),
    new Routine(
        "lib_full",
        "Full-body 10",
        21,
        "Five moves that cover your whole body.",
        new Object[][] {
          {"lib_squat", "Squats", "reps", "reps", 20},
          {"push", "Push-ups", "reps", "reps", 15},
          {"lib_lunge", "Lunges", "reps", "reps", 16},
          {"lib_climber", "Mountain climbers", "timed", "sec", 40},
          {"plank", "Plank hold", "timed", "sec", 60}
        }),
    new Routine(
        "lib_strength",
        "Strength ladder",
        45,
        "More reps and longer holds once training is part of your day.",
        new Object[][] {
          {"lib_squat", "Squats", "reps", "reps", 30},
          {"push", "Push-ups", "reps", "reps", 25},
          {"lib_burpee", "Burpees", "reps", "reps", 10},
          {"plank", "Plank hold", "timed", "sec", 90}
        }),
    new Routine(
        "lib_athlete",
        "Athlete circuit",
        66,
        "A tough circuit to unlock once exercise is a firm habit.",
        new Object[][] {
          {"lib_burpee", "Burpees", "reps", "reps", 15},
          {"lib_climber", "Mountain climbers", "timed", "sec", 60},
          {"lib_squat", "Squats", "reps", "reps", 40},
          {"push", "Push-ups", "reps", "reps", 30},
          {"plank", "Plank hold", "timed", "sec", 120}
        })
  };

  /** Distinct days on which at least one goal was reached. */
  static int practiceDays(TempoData data) {
    Set<String> days = new HashSet<>();
    for (JSONObject item : data.items()) days.addAll(goalDays(data, item));
    return days.size();
  }

  /** Days on which this activity reached its daily goal. */
  static Set<String> goalDays(TempoData data, JSONObject item) {
    Set<String> days = new TreeSet<>(data.earned(item.optString("id")).keySet());
    for (Map.Entry<String, Integer> e : data.totals(item.optString("id")).entrySet())
      if (e.getValue() >= item.optInt("goal", 1)) days.add(e.getKey());
    return days;
  }

  static JSONObject added(TempoData data, Routine r) {
    for (JSONObject p : data.plans()) if (r.id.equals(p.optString("library"))) return p;
    return null;
  }

  /** Routines unlocked but not yet announced. Marks them as announced when {@code mark}. */
  static Routine fresh(TempoData data, boolean mark) {
    int days = practiceDays(data);
    JSONArray seen = data.state.optJSONArray("seenUnlocks");
    if (seen == null) put(data.state, "seenUnlocks", seen = new JSONArray());
    Set<String> known = new HashSet<>();
    for (int i = 0; i < seen.length(); i++) known.add(seen.optString(i));
    Routine first = null;
    for (Routine r : ROUTINES)
      if (r.unlock > 0 && days >= r.unlock && !known.contains(r.id)) {
        if (first == null) first = r;
        if (mark) seen.put(r.id);
      }
    if (mark && first != null) data.save();
    return first;
  }

  /** Adds the routine as a daily plan, creating any exercise it needs. */
  static JSONObject add(TempoData data, Routine r) {
    JSONArray steps = new JSONArray();
    for (Object[] s : r.steps) {
      String id = (String) s[0];
      JSONObject item = data.find(id);
      if (item == null) {
        item = activity(id, (String) s[1], "fitness", (String) s[2], (String) s[3], (Integer) s[4]);
        data.state.optJSONArray("items").put(item);
      } else if (item.optBoolean("graduated")) put(item, "graduated", false);
      steps.put(id);
    }
    JSONObject plan =
        obj(
            "id", "p" + UUID.randomUUID(), "name", r.name, "steps", steps, "daily", true,
            "library", r.id);
    data.state.optJSONArray("plans").put(plan);
    data.save();
    return plan;
  }
}
