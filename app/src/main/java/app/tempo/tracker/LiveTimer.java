package app.tempo.tracker;

import static app.tempo.tracker.TempoData.*;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.os.Bundle;
import org.json.JSONObject;

/**
 * The running timer as an ongoing notification with a live chronometer, so it stays visible in the
 * status bar and on the lock screen while Tempo is in the background. On Android 16 and newer
 * (including One UI 8) it asks to be promoted to a Live Update, which shows as a status-bar chip
 * and in Samsung's Now Bar. Pause, resume and stop-and-save work right from the notification.
 */
public final class LiveTimer extends BroadcastReceiver {
  static final String CHANNEL = "live_timer",
      PAUSE = "app.tempo.TIMER_PAUSE",
      RESUME = "app.tempo.TIMER_RESUME",
      SAVE = "app.tempo.TIMER_SAVE";
  static final int ID = 7101, DONE = 7102;

  /** Milliseconds tracked so far, excluding paused time. */
  static long tracked(JSONObject t, long now) {
    long end = t.has("pausedAt") ? t.optLong("pausedAt") : now;
    return Math.max(0, end - t.optLong("start") - t.optLong("away"));
  }

  static void channel(Context c) {
    NotificationManager m = c.getSystemService(NotificationManager.class);
    if (m.getNotificationChannel(CHANNEL) != null) return;
    NotificationChannel ch =
        new NotificationChannel(CHANNEL, "Running timer", NotificationManager.IMPORTANCE_DEFAULT);
    ch.setDescription("Shows your countdown or time tracking while Tempo is in the background");
    ch.setSound(null, null);
    ch.enableVibration(false);
    ch.setShowBadge(false);
    ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    m.createNotificationChannel(ch);
  }

  static void cancel(Context c) {
    c.getSystemService(NotificationManager.class).cancel(ID);
  }

  static PendingIntent broadcast(Context c, String action) {
    return PendingIntent.getBroadcast(
        c, action.hashCode(), new Intent(c, LiveTimer.class).setAction(action),
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static void post(Context c, TempoData data) {
    JSONObject t = data.state == null ? null : data.state.optJSONObject("timer");
    if (t == null) {
      cancel(c);
      return;
    }
    JSONObject item = data.find(t.optString("id"));
    if (item == null) return;
    channel(c);
    c.getSystemService(NotificationManager.class).cancel(DONE);
    long now = System.currentTimeMillis();
    String phase = t.optString("phase"), name = item.optString("name");
    Intent open =
        new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
    Notification.Builder b =
        new Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tempo)
            .setColor(0xff3f9a4e)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setGroup("tempo.live")
            .setSortKey("0")
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE));
    if (phase.equals("ready")) {
      long go = t.optLong("start") + 1000L * t.optInt("readyFor", 5);
      b.setContentTitle("Get ready · " + name)
          .setContentText("track".equals(t.optString("then")) ? "Time tracking starts soon" : "Your set starts soon")
          .setUsesChronometer(true)
          .setChronometerCountDown(true)
          .setWhen(go)
          .setShowWhen(true);
    } else if (phase.equals("track")) {
      boolean paused = t.has("pausedAt");
      long ms = tracked(t, now);
      b.setContentTitle(name)
          .setContentText(
              (paused ? "Paused at " + TimerRing.clock(ms / 1000) : "Tracking time")
                  + " · goal " + item.optInt("goal", 1) + " min");
      if (!paused) b.setUsesChronometer(true).setWhen(now - ms).setShowWhen(true);
      else b.setShowWhen(false);
      b.addAction(
          new Notification.Action.Builder(
                  (android.graphics.drawable.Icon) null, paused ? "Resume" : "Pause", broadcast(c, paused ? RESUME : PAUSE))
              .build());
      b.addAction(new Notification.Action.Builder((android.graphics.drawable.Icon) null, "Stop & save", broadcast(c, SAVE)).build());
    } else if (phase.equals("work") || phase.equals("rest")) {
      boolean rest = phase.equals("rest");
      long end = t.optLong("start") + 1000L * t.optInt(rest ? "rest" : "duration");
      b.setContentTitle(rest ? "Rest · next set " + (t.optInt("set") + 1) : name)
          .setContentText(
              rest ? name : "Set " + t.optInt("set") + " of " + t.optInt("total"))
          .setUsesChronometer(true)
          .setChronometerCountDown(end > now)
          .setWhen(end > now ? end : t.optLong("start"))
          .setShowWhen(true);
    } else {
      b.setContentTitle(name).setContentText("Set done · log your reps").setShowWhen(false);
    }
    // Ask Android 16+ to promote this to a Live Update (status-bar chip, lock screen, Now Bar).
    Bundle extras = new Bundle();
    extras.putBoolean("android.requestPromotedOngoing", true);
    b.addExtras(extras);
    try {
      c.getSystemService(NotificationManager.class).notify(ID, b.build());
    } catch (SecurityException ignored) {
    }
  }

  @Override
  public void onReceive(Context c, Intent intent) {
    TempoData data = new TempoData(c);
    try {
      JSONObject t = data.state == null ? null : data.state.optJSONObject("timer");
      if (t == null || !"track".equals(t.optString("phase"))) {
        cancel(c);
        return;
      }
      long now = System.currentTimeMillis();
      String action = String.valueOf(intent.getAction());
      if (action.equals(PAUSE) && !t.has("pausedAt")) put(t, "pausedAt", now);
      else if (action.equals(RESUME) && t.has("pausedAt")) {
        put(t, "away", t.optLong("away") + now - t.optLong("pausedAt"));
        t.remove("pausedAt");
      } else if (action.equals(SAVE)) {
        JSONObject item = data.find(t.optString("id"));
        int minutes = minutes(tracked(t, now));
        data.state.remove("timer");
        if (item != null && minutes > 0) {
          data.insert(
              obj("id", item.optString("id"), "v", minutes, "day", t.optString("day"), "at", now));
          data.checkGoal(item, t.optString("day"));
          if (minutes >= item.optInt("goal", 1))
            ActivityTools.advance(data, t.optString("planId", null));
        }
        data.save();
        cancel(c);
        if (item != null) done(c, item.optString("name"), minutes);
        return;
      }
      data.save();
      post(c, data);
    } finally {
      data.close();
    }
  }

  /** Tracked time rounded to whole minutes; anything from 30 seconds counts as one. */
  static int minutes(long ms) {
    long sec = ms / 1000;
    return sec < 30 ? 0 : (int) Math.max(1, Math.round(sec / 60.0));
  }

  static void done(Context c, String name, int minutes) {
    channel(c);
    Notification n =
        new Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tempo)
            .setColor(0xff3f9a4e)
            .setContentTitle(minutes > 0 ? name + " · " + minutes + " min saved" : name + " stopped")
            .setContentText(minutes > 0 ? "Nice work. It's in your Insights." : "Under 30 seconds, so nothing was saved.")
            .setAutoCancel(true)
            .setGroup("tempo.done")
            .setTimeoutAfter(60_000)
            .setContentIntent(
                PendingIntent.getActivity(
                    c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
            .build();
    try {
      c.getSystemService(NotificationManager.class).notify(DONE, n);
    } catch (SecurityException ignored) {
    }
  }
}
