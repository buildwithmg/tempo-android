package app.tempo.tracker;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.util.Calendar;

public class Reminders extends BroadcastReceiver {
    static final String CHANNEL = "daily_reminders";
    static SharedPreferences store(Context c) {
        return c.getSharedPreferences("reminders", Context.MODE_PRIVATE);
    }
    static void channel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager manager = c.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Activity reminders", NotificationManager.IMPORTANCE_DEFAULT));
        }
    }
    static boolean enabled(Context c) {
        channel(c);
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        return manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE);
    }
    private static PendingIntent alarm(Context c, String id) {
        Intent intent = new Intent(c, Reminders.class).setAction("app.tempo.REMIND")
            .setData(Uri.fromParts("tempo", id, null));
        return PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c, String id, JSONObject r) throws JSONException {
        Calendar now = Calendar.getInstance();
        java.util.TreeSet<Integer> times = new java.util.TreeSet<>();
        if (r.has("windows")) {
            JSONArray windows = r.getJSONArray("windows");
            for (int i=0; i<windows.length(); i++) {
                JSONObject window = windows.getJSONObject(i);
                int start = window.getInt("start"), end = window.getInt("end"), interval = window.getInt("interval");
                if (start < 0 || end > 1439 || start >= end || interval < 1 || interval > 1440)
                    throw new JSONException("Invalid reminder window");
                for (int minute=start; minute<=end; minute+=interval) times.add(minute);
            }
        } else {
            int hour = r.getInt("hour"), minute = r.getInt("minute");
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) throw new JSONException("Invalid time");
            times.add(hour * 60 + minute);
        }
        if (times.isEmpty()) throw new JSONException("No reminder times");
        Calendar next = ReminderClock.next(now, times);
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), alarm(c,id));
    }
    static void remove(Context c, String id) {
        WaterActions.cancel(c,id);
        store(c).edit().remove(id).commit();
        c.getSystemService(AlarmManager.class).cancel(alarm(c,id));
        c.getSystemService(NotificationManager.class).cancel(id, 1);
    }
    @Override public void onReceive(Context c, Intent intent) {
        String action=intent.getAction();
        if (WaterActions.DRANK.equals(action) || WaterActions.SNOOZE.equals(action)) {
            try { WaterActions.handle(c,intent); } catch(JSONException ignored) {}
            return;
        }
        boolean snoozed=WaterActions.RETURN.equals(action);
        if (!snoozed && !"app.tempo.REMIND".equals(action)) {
            for (String id : store(c).getAll().keySet()) {
                try {schedule(c,id,new JSONObject(store(c).getString(id,"")));WaterActions.restore(c,id);} catch(JSONException ignored) {}
            }
            return;
        }
        String id = snoozed ? intent.getData().getLastPathSegment() : intent.getData().getSchemeSpecificPart();
        if (snoozed && !WaterActions.takeSnooze(c,id)) return;
        String raw = store(c).getString(id,null);
        if (raw == null) return;
        try {
            JSONObject r = new JSONObject(raw);
            if (!snoozed) schedule(c,id,r);
            if (!snoozed && r.has("windows")) {
                Calendar local = Calendar.getInstance();
                int minute = local.get(Calendar.HOUR_OF_DAY)*60 + local.get(Calendar.MINUTE);
                JSONArray windows = r.getJSONArray("windows");
                boolean inside = false;
                for (int i=0; i<windows.length(); i++) {
                    JSONObject window=windows.getJSONObject(i);
                    inside |= minute >= window.getInt("start") && minute <= window.getInt("end");
                }
                if (!inside) return;
            }
            if (!enabled(c) || (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)) return;
            Intent open = new Intent(c, MainActivity.class).setAction("app.tempo.OPEN")
                .setData(Uri.fromParts("tempo",r.getString("target"),null))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap = PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder n = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c,CHANNEL) : new Notification.Builder(c);
            if ("water".equals(r.getString("target"))) WaterActions.attach(c,id,n);
            c.getSystemService(NotificationManager.class).notify(id,1,n.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(r.getString("name")).setContentText("Your Tempo reminder").setContentIntent(tap).setAutoCancel(true).build());
        } catch(JSONException ignored) {}
    }
}
